# NEXUS — Your phone. Your intelligence. Your control.
> **هاتفك. ذكاؤك. تحكمك.**

NEXUS is a native Android personal assistant built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **DataStore**, **WorkManager**, **CameraX**, **ML Kit**, and **ZXing**.  
Default interface language: **Arabic (RTL)** with instant **English (LTR)** switching.

---

## Package & Namespace Note
- **Internal feature packages:** `com.nexus.assistant.*` (`core`, `data`, `domain`, `ui`, `floating`, `clipboard`, `ocr`, `translation`, `assistant`, `automation`, `settings`, `security`, `tools`).
- **Build `namespace`:** `com.example` (kept to preserve compatibility with the Android project template and generated `R` class).
- **Build `applicationId`:** `com.aistudio.nexusassistant.nx7k2m` (unique project ID for clean installs).

---

## Architecture
- **UI Layer:** Jetpack Compose + Material 3 dark-first theme (navy/obsidian with cyan & violet accents) + complete light theme + locally bundled fonts (`Cairo`, `Space Grotesk`, `JetBrains Mono`).
- **State & DI:** Manual `AppContainer` + reactive `Flow` / `collectAsStateWithLifecycle`.
- **Persistence:** Room (`nexus_local.db`) for clipboard, translations, OCR history, notes, reminders, routines, and AI chat threads; DataStore Preferences for settings.
- **Security:** Hardware-backed **Android Keystore AES-256-GCM** (`KeystoreCryptoManager`) for user-supplied AI API keys and locked clipboard entries. `BiometricPrompt` gates locked entries. No secrets are hardcoded in the APK.
- **Background Work:** `WorkManager` (`CleanupWorker`) + `AlarmManager` (`ReminderScheduler` / `ReminderReceiver` / `BootReceiver`).

---

## Feature Status Matrix

| Feature | Status | Notes |
| --- | --- | --- |
| Arabic RTL + English LTR instant switch | Implemented | Default Arabic RTL |
| Dark-first + Light + System themes | Implemented | Locally bundled Cairo / Space Grotesk / JetBrains Mono |
| Onboarding & Permissions Status Center | Implemented | Contextual permission requests only |
| Floating Assistant Bubble (`TYPE_APPLICATION_OVERLAY`) | Implemented | Draggable, edge-snapping, saved position, expandable panel, Pause/Resume/Stop |
| Smart Clipboard Manager | Implemented | Explicit paste/import, `ACTION_SEND` & `PROCESS_TEXT`, classifier, Privacy Mode, Keystore encryption, Biometric unlock |
| OCR Scanner (Gallery, CameraX, Screen Capture) | Implemented (Latin) | Photo Picker, CameraX capture, and single-shot `MediaProjection`. **Limitation:** ML Kit does not publish an official offline Arabic OCR model |
| Translation Engine (ML Kit Offline + Pack Manager) | Implemented | EN↔AR + 12 pairs, auto language ID, Wi-Fi-only toggle, install/delete packs, optional online AI translation |
| AI Assistant & Chat | Implemented | Threads, timestamps, copy/share/regenerate, 8 action chips, BYOK OpenAI-compatible & Gemini REST, transparent offline Local Utility Mode |
| Automation & Routines | Implemented | User-created routines via Intents & WorkManager |
| Notes, Reminders, QR, Text Utils, URL Inspector, Diff | Implemented | 100% offline with Room / ZXing / CameraX / SAF JSON import/export |
| Diagnostics & Privacy Dashboard | Implemented | Device info, RAM, DB size, permissions, downloaded packs, AI status (no secret leaks) |
| GitHub Actions APK Build + Telegram Delivery | Implemented | `.github/workflows/build-apk.yml` |

---

## Permissions Explained
| Permission | Why it is needed |
| --- | --- |
| `INTERNET` / `ACCESS_NETWORK_STATE` | Optional: downloading ML Kit translation packs (~30 MB each) and calling a remote AI provider you configure. |
| `SYSTEM_ALERT_WINDOW` | Optional: drawing the floating assistant bubble over other apps. |
| `FOREGROUND_SERVICE` + `SPECIAL_USE` | Keeping the user-activated floating bubble running with a persistent notification (Android 14+). |
| `FOREGROUND_SERVICE_MEDIA_PROJECTION` | Single-shot user-consented screen capture for OCR. |
| `POST_NOTIFICATIONS` | Persistent floating service notification and scheduled reminders (Android 13+). |
| `CAMERA` | Scanning text (OCR) and QR codes locally. |
| `USE_BIOMETRIC` | Unlocking Keystore-encrypted private clipboard entries. |
| `RECEIVE_BOOT_COMPLETED` / `SCHEDULE_EXACT_ALARM` | Re-scheduling your reminders after reboot. |

We **do not** request `AccessibilityService` or broad storage permissions (`READ_MEDIA_IMAGES`, `READ_EXTERNAL_STORAGE`).

---

## Mobile-Friendly Guide: Upload to GitHub & Get APK on Telegram (No PC Required)

### 1. Create a Telegram Bot & Get Your Chat ID
1. Open Telegram and message **`@BotFather`**.
2. Send `/newbot`, choose a name & username, and copy the **Bot Token** (`TELEGRAM_BOT_TOKEN`).
3. Start a chat with your new bot and send `hello`.
4. Open **`@userinfobot`** (or visit `https://api.telegram.org/bot<TOKEN>/getUpdates` in your phone browser) to copy your numeric **Chat ID** (`TELEGRAM_CHAT_ID`).

### 2. Upload the Project to GitHub from Your Phone
1. Export/download the NEXUS project ZIP from AI Studio to your phone.
2. Create a new repository on [github.com](https://github.com) using your mobile browser.
3. Extract the ZIP in your phone's file manager, then push or upload the files into the repository root (ensure `.github/workflows/build-apk.yml` is preserved!). You can also use **Push to GitHub** directly inside AI Studio.

### 3. Add the Two Required Repository Secrets
1. On GitHub, open your repository → **Settings** → **Secrets and variables** → **Actions**.
2. Tap **New repository secret** and add:
   - Name: `TELEGRAM_BOT_TOKEN` → Value: your BotFather token
   - Name: `TELEGRAM_CHAT_ID` → Value: your numeric chat ID

### 4. Run the Build & Receive Your APK
1. Open the **Actions** tab in your GitHub repository.
2. Tap **Build NEXUS Android APK** → **Run workflow** → **Run workflow**.
3. GitHub will run unit tests, assemble `app-debug.apk`, upload it as an **Artifact** (always downloadable even if Telegram fails), and automatically send the APK straight to your Telegram chat!

---

## Local Build Instructions (Android Studio / CLI)
```bash
chmod +x gradlew
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`
