#!/usr/bin/env python3
"""
Uploads a built NEXUS APK to Google Drive (folder: "NEXUS APK Builds") using
OAuth 2.0 resumable upload (preserving all previous builds), optionally grants
anyone-with-link read access for one-tap Android phone download, and sends the
download link to Telegram.

Uses Python standard library only (zero external dependencies).
Secrets are read exclusively from environment variables and never printed.
"""

import datetime
import hashlib
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request
import uuid

CHUNK_SIZE = 8 * 1024 * 1024  # 8 MB chunks (must be multiple of 256 KB)
TELEGRAM_MAX_BYTES = 49 * 1024 * 1024
DEFAULT_FOLDER_NAME = "NEXUS APK Builds"


def sha256_file(path: str) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def refresh_access_token(client_id: str, client_secret: str, refresh_token: str) -> str:
    data = urllib.parse.urlencode({
        "client_id": client_id,
        "client_secret": client_secret,
        "refresh_token": refresh_token,
        "grant_type": "refresh_token",
    }).encode("utf-8")
    req = urllib.request.Request(
        "https://oauth2.googleapis.com/token",
        data=data,
        headers={"Content-Type": "application/x-www-form-urlencoded"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            payload = json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        body = e.read().decode("utf-8", errors="ignore")
        raise RuntimeError(f"Google OAuth token refresh failed (HTTP {e.code}): {body[:200]}") from None

    token = payload.get("access_token")
    if not token:
        raise RuntimeError("Google OAuth token response did not contain access_token.")
    return token


def find_or_create_folder(access_token: str, folder_name: str) -> str:
    escaped = folder_name.replace("'", "\\'")
    query = f"name = '{escaped}' and mimeType = 'application/vnd.google-apps.folder' and trashed = false"
    params = urllib.parse.urlencode({
        "q": query,
        "fields": "files(id, name)",
        "pageSize": "5",
    })
    req = urllib.request.Request(
        f"https://www.googleapis.com/drive/v3/files?{params}",
        headers={"Authorization": f"Bearer {access_token}"},
        method="GET",
    )
    with urllib.request.urlopen(req, timeout=30) as resp:
        files = json.loads(resp.read().decode("utf-8")).get("files", [])
    if files:
        return files[0]["id"]

    # Create folder if not found
    meta = json.dumps({
        "name": folder_name,
        "mimeType": "application/vnd.google-apps.folder",
    }).encode("utf-8")
    create_req = urllib.request.Request(
        "https://www.googleapis.com/drive/v3/files?fields=id",
        data=meta,
        headers={
            "Authorization": f"Bearer {access_token}",
            "Content-Type": "application/json; charset=UTF-8",
        },
        method="POST",
    )
    with urllib.request.urlopen(create_req, timeout=30) as resp:
        return json.loads(resp.read().decode("utf-8"))["id"]


def resumable_upload_apk(
    access_token: str,
    apk_path: str,
    remote_name: str,
    folder_id: str,
) -> dict:
    file_size = os.path.getsize(apk_path)
    metadata = json.dumps({
        "name": remote_name,
        "parents": [folder_id],
        "mimeType": "application/vnd.android.package-archive",
    }).encode("utf-8")

    init_req = urllib.request.Request(
        "https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable&fields=id,name,webViewLink,webContentLink",
        data=metadata,
        headers={
            "Authorization": f"Bearer {access_token}",
            "Content-Type": "application/json; charset=UTF-8",
            "X-Upload-Content-Type": "application/vnd.android.package-archive",
            "X-Upload-Content-Length": str(file_size),
        },
        method="POST",
    )
    try:
        with urllib.request.urlopen(init_req, timeout=30) as resp:
            upload_url = resp.headers.get("Location")
    except urllib.error.HTTPError as e:
        body = e.read().decode("utf-8", errors="ignore")
        raise RuntimeError(f"Drive resumable init failed (HTTP {e.code}): {body[:240]}") from None

    if not upload_url:
        raise RuntimeError("Google Drive did not return a resumable upload Location header.")

    with open(apk_path, "rb") as f:
        offset = 0
        while offset < file_size:
            chunk = f.read(CHUNK_SIZE)
            if not chunk:
                break
            end = offset + len(chunk) - 1
            put_req = urllib.request.Request(
                upload_url,
                data=chunk,
                headers={
                    "Content-Length": str(len(chunk)),
                    "Content-Range": f"bytes {offset}-{end}/{file_size}",
                    "Content-Type": "application/vnd.android.package-archive",
                },
                method="PUT",
            )
            try:
                with urllib.request.urlopen(put_req, timeout=180) as resp:
                    if resp.status in (200, 201):
                        return json.loads(resp.read().decode("utf-8"))
            except urllib.error.HTTPError as e:
                if e.code == 308:
                    offset += len(chunk)
                    continue
                body = e.read().decode("utf-8", errors="ignore")
                raise RuntimeError(f"Drive chunk upload failed (HTTP {e.code}): {body[:240]}") from None
            offset += len(chunk)

    raise RuntimeError("Google Drive upload ended without final metadata response.")


def make_link_readable(access_token: str, file_id: str) -> None:
    body = json.dumps({"role": "reader", "type": "anyone"}).encode("utf-8")
    req = urllib.request.Request(
        f"https://www.googleapis.com/drive/v3/files/{urllib.parse.quote(file_id)}/permissions",
        data=body,
        headers={
            "Authorization": f"Bearer {access_token}",
            "Content-Type": "application/json; charset=UTF-8",
        },
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            resp.read()
    except urllib.error.HTTPError as e:
        print(f"::warning::Could not set public read link permission (HTTP {e.code}); file stays private in your Drive.")


def send_telegram_message(bot_token: str, chat_id: str, html_text: str) -> None:
    data = urllib.parse.urlencode({
        "chat_id": chat_id,
        "text": html_text,
        "parse_mode": "HTML",
        "disable_web_page_preview": "false",
    }).encode("utf-8")
    req = urllib.request.Request(
        f"https://api.telegram.org/bot{bot_token}/sendMessage",
        data=data,
        headers={"Content-Type": "application/x-www-form-urlencoded"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            result = json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        raise RuntimeError(f"Telegram sendMessage failed (HTTP {e.code})") from None
    if not result.get("ok"):
        raise RuntimeError(f"Telegram sendMessage error: {result.get('description', 'Unknown error')}")


def send_telegram_document(bot_token: str, chat_id: str, file_path: str, caption: str) -> None:
    boundary = f"----NexusBoundary{uuid.uuid4().hex}"
    parts = []
    for name, value in [("chat_id", chat_id), ("caption", caption)]:
        parts.append(
            f"--{boundary}\r\n"
            f'Content-Disposition: form-data; name="{name}"\r\n\r\n'
            f"{value}\r\n".encode("utf-8")
        )
    filename = os.path.basename(file_path)
    parts.append(
        f"--{boundary}\r\n"
        f'Content-Disposition: form-data; name="document"; filename="{filename}"\r\n'
        f"Content-Type: application/vnd.android.package-archive\r\n\r\n".encode("utf-8")
    )
    with open(file_path, "rb") as f:
        file_bytes = f.read()
    parts.append(file_bytes)
    parts.append(f"\r\n--{boundary}--\r\n".encode("utf-8"))
    body = b"".join(parts)

    req = urllib.request.Request(
        f"https://api.telegram.org/bot{bot_token}/sendDocument",
        data=body,
        headers={
            "Content-Type": f"multipart/form-data; boundary={boundary}",
            "Content-Length": str(len(body)),
        },
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=180) as resp:
            result = json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        raise RuntimeError(f"Telegram sendDocument failed (HTTP {e.code})") from None
    if not result.get("ok"):
        raise RuntimeError(f"Telegram sendDocument error: {result.get('description', 'Unknown error')}")


def main() -> int:
    apk_path = os.environ.get("APK_PATH", "").strip()
    build_number = os.environ.get("BUILD_NUMBER", "0").strip()
    app_version = os.environ.get("APP_VERSION", "1.0.0").strip()
    bot_token = os.environ.get("TELEGRAM_BOT_TOKEN", "").strip()
    chat_id = os.environ.get("TELEGRAM_CHAT_ID", "").strip()

    gdrive_client_id = os.environ.get("GDRIVE_CLIENT_ID", "").strip()
    gdrive_client_secret = os.environ.get("GDRIVE_CLIENT_SECRET", "").strip()
    gdrive_refresh_token = os.environ.get("GDRIVE_REFRESH_TOKEN", "").strip()
    gdrive_folder_id = os.environ.get("GDRIVE_FOLDER_ID", "").strip()
    gdrive_folder_name = os.environ.get("GDRIVE_FOLDER_NAME", DEFAULT_FOLDER_NAME).strip() or DEFAULT_FOLDER_NAME
    make_public = os.environ.get("GDRIVE_MAKE_PUBLIC", "true").strip().lower() != "false"

    if not apk_path or not os.path.isfile(apk_path):
        print(f"::error::APK file not found at {apk_path}")
        return 1

    size_bytes = os.path.getsize(apk_path)
    size_mb = size_bytes / (1024 * 1024)
    timestamp = datetime.datetime.now(datetime.timezone.utc).strftime("%Y%m%d-%H%M")
    remote_name = f"NEXUS-v{app_version}-build-{build_number}-{timestamp}-arm64.apk"
    checksum = sha256_file(apk_path)
    short_sha = checksum[:12]

    has_gdrive = all([gdrive_client_id, gdrive_client_secret, gdrive_refresh_token])
    has_telegram = all([bot_token, chat_id])

    if has_gdrive:
        print(f"Uploading {remote_name} ({size_mb:.2f} MB) to Google Drive...")
        access_token = refresh_access_token(gdrive_client_id, gdrive_client_secret, gdrive_refresh_token)
        folder_id = gdrive_folder_id or find_or_create_folder(access_token, gdrive_folder_name)
        print(f"Target Drive folder ID: {folder_id}")

        uploaded = resumable_upload_apk(access_token, apk_path, remote_name, folder_id)
        file_id = uploaded.get("id", "")
        if not file_id:
            raise RuntimeError("Upload succeeded but Google Drive returned no file ID.")

        if make_public:
            make_link_readable(access_token, file_id)

        view_link = uploaded.get("webViewLink") or f"https://drive.google.com/file/d/{file_id}/view?usp=sharing"
        direct_link = uploaded.get("webContentLink") or f"https://drive.google.com/uc?export=download&id={file_id}"
        folder_link = f"https://drive.google.com/drive/folders/{folder_id}"

        print(f"Google Drive upload complete: {remote_name}")
        print(f"File link: {view_link}")

        if has_telegram:
            msg = (
                f"🚀 <b>تم بناء NEXUS بنجاح!</b>\n\n"
                f"📦 الإصدار: <code>v{app_version}</code> (Build #{build_number})\n"
                f"📁 الملف: <code>{remote_name}</code>\n"
                f"📏 الحجم: <b>{size_mb:.2f} MB</b> (arm64-v8a)\n"
                f"🔐 SHA-256: <code>{short_sha}…</code>\n\n"
                f"⬇️ <a href=\"{view_link}\">فتح وتحميل من Google Drive</a>\n"
                f"⚡ <a href=\"{direct_link}\">رابط تحميل مباشر</a>\n"
                f"📂 <a href=\"{folder_link}\">مجلد {gdrive_folder_name}</a>\n\n"
                f"<i>النسخ السابقة محفوظة تلقائياً داخل المجلد.</i>"
            )
            send_telegram_message(bot_token, chat_id, msg)
            print("Telegram notification with Google Drive link sent successfully.")
        else:
            print("::warning::TELEGRAM_BOT_TOKEN or TELEGRAM_CHAT_ID not set; skipping Telegram notification.")
        return 0

    # Fallback when Google Drive secrets are not configured yet
    print("::warning::Google Drive secrets (GDRIVE_CLIENT_ID, GDRIVE_CLIENT_SECRET, GDRIVE_REFRESH_TOKEN) are not configured yet.")
    if has_telegram:
        if size_bytes <= TELEGRAM_MAX_BYTES:
            caption = (
                f"NEXUS Android APK - Build #{build_number} (v{app_version} • arm64-v8a • {size_mb:.2f} MB)\n"
                f"SHA-256: {short_sha}…\n"
                f"(ملاحظة: أضف أسرار Google Drive حتى تُحفظ النسخ في NEXUS APK Builds)"
            )
            send_telegram_document(bot_token, chat_id, apk_path, caption)
            print("Fallback: APK sent directly to Telegram because size is under 50 MB.")
        else:
            msg = (
                f"✅ تم بناء NEXUS Build #{build_number} بنجاح ({size_mb:.2f} MB).\n"
                f"أضف أسرار Google Drive في GitHub Secrets لرفع النسخ تلقائياً وإرسال الرابط هنا.\n"
                f"حالياً يمكنك تحميل الـ APK من GitHub Actions → Artifacts."
            )
            send_telegram_message(bot_token, chat_id, msg)
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Exception as exc:
        print(f"::error::{exc}")
        sys.exit(1)
