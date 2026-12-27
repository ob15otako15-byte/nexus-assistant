# NEXUS — هاتفك. ذكاؤك. تحكمك.
> **Your phone. Your intelligence. Your control.**

تطبيق أندرويد أصلي بـ **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **DataStore**, **WorkManager**, **CameraX**, **ML Kit**, **ZXing** — اللغة الافتراضية **العربية (RTL)** مع تبديل فوري إلى **الإنجليزية (LTR)**.

---

## تحسين الحجم (152 MB → ~42 MB بدون حذف أي ميزة!)
- ضغط المكتبات الأصلية عبر `packaging.jniLibs.useLegacyPackaging = true`.
- فلترة الموارد اللغوية للنظام (`androidResources.localeFilters = ["ar", "en"]`) دون التأثير على حزم الترجمة الإضافية داخل ML Kit.
- بناء نسخة مخصصة للأجهزة الحديثة (`-PtargetAbi=arm64-v8a`) في GitHub Actions مع بقاء كل الميزات (الترجمة المحلية، OCR، مسح QR، المساعد العائم، الحافظة الذكية، التشفير، الأتمتة) **100% كاملة**.
- تعليق مكتبات Firebase غير المستخدمة لتخفيف الحجم وتسريع البناء.

---

## ربط GitHub Actions مع Google Drive و Telegram (من الهاتف فقط)

عند كل بناء (`Push` أو `Run workflow`) يقوم GitHub Actions تلقائياً بـ:
1. تشغيل الاختبارات وبناء ملف **APK** خفيف (`arm64-v8a` ~42 MB).
2. حفظ النسخة كـ **Artifact** في GitHub Actions.
3. رفع ملف APK باسم فريد مؤرّخ (مثل `NEXUS-v1.0.0-build-3-20261227-1405-arm64.apk`) إلى مجلد **`NEXUS APK Builds`** في **Google Drive** الخاص بك — **مع إبقاء جميع النسخ السابقة بدون حذف**.
4. إرسال رسالة منسقة لبوت **Telegram** القديم تحتوي على رقم البناء، الحجم، SHA-256، **رابط تحميل Google Drive قابل للفتح من هاتف Android**، ورابط المجلد.

### لماذا OAuth Refresh Token وليس Service Account؟
حسابات Gmail الشخصية لا تعطي Service Account أي مساحة تخزين في Google Drive (فيظهر خطأ `403 storageQuotaExceeded`). استخدام **OAuth 2.0 Refresh Token** لحسابك يرفع الملفات مباشرة داخل مساحتك الخاصة بأمان تام.

### الأسرار المطلوبة في GitHub Secrets
اذهب في مستودع `nexus-assistant` إلى:
**Settings → Secrets and variables → Actions → New repository secret**

1. `TELEGRAM_BOT_TOKEN` — توكن بوت التليگرام (موجود لديك بالفعل).
2. `TELEGRAM_CHAT_ID` — رقم المحادثة (موجود لديك بالفعل).
3. `GDRIVE_CLIENT_ID` — من Google Cloud Console.
4. `GDRIVE_CLIENT_SECRET` — من Google Cloud Console.
5. `GDRIVE_REFRESH_TOKEN` — من Google OAuth 2.0 Playground.
6. `GDRIVE_FOLDER_ID` *(اختياري)* — رقم مجلد **`NEXUS APK Builds`** (الجزء الأخير من رابط المجلد بعد `/folders/`). لو تركته فارغاً، السكربت يبحث عن المجلد بالاسم أو ينشئه تلقائياً!

> **ملاحظة:** لو ما أضفت أسرار Google Drive بعد، يشتغل البناء بشكل طبيعي ويرسل الـ APK مباشرة إلى Telegram (لأن حجمه صار أقل من 50 MB).

---

## خطوات استخراج أسرار Google Drive من الهاتف (مرة واحدة فقط)

1. افتح متصفح Chrome على هاتفك وادخل [console.cloud.google.com](https://console.cloud.google.com) بحساب Google الثاني (اللي بيه مساحة).
2. أنشئ مشروعاً جديداً (مثلاً `NEXUS-CI`) ثم فعّل **Google Drive API** من **APIs & Services → Library**.
3. من **Google Auth platform / OAuth consent screen**: اختر **External**، اكتب اسم التطبيق `NEXUS`، وأضف إيميلك في **Test users**.
4. من **Credentials → Create Credentials → OAuth client ID**:
   - Application type: **Web application**
   - Authorized redirect URIs: أضف الرابط:
     `https://developers.google.com/oauthplayground`
   - انسخ **Client ID** (`GDRIVE_CLIENT_ID`) و **Client Secret** (`GDRIVE_CLIENT_SECRET`).
5. افتح [developers.google.com/oauthplayground](https://developers.google.com/oauthplayground):
   - اضغط أيقونة الترس ⚙️ فوق ← فعّل **Use your own OAuth credentials** ← الصق `Client ID` و `Client Secret`.
   - بالقائمة على اليسار اختر `Drive API v3` ← فعّل:
     `https://www.googleapis.com/auth/drive.file`
   - اضغط **Authorize APIs** وسجّل الدخول بحسابك (لو ظهرت شاشة "لم يتم التحقق" اضغط **Advanced → Go to NEXUS**).
   - اضغط **Exchange authorization code for tokens** وانسخ **`Refresh token`** (`GDRIVE_REFRESH_TOKEN`).
6. *(اختياري)* افتح مجلد **NEXUS APK Builds** في Google Drive ← انسخ رابطه ← الكود اللي بعد `/folders/` هو `GDRIVE_FOLDER_ID`.
7. أضف الأسرار في GitHub ← ارجع لتبويب **Actions** ← **Run workflow**.

---

## البنية والملاحظات التقنية
- **المجلدات الداخلية:** `com.nexus.assistant.*` (`core`, `data`, `domain`, `ui`, `floating`, `clipboard`, `ocr`, `translation`, `assistant`, `automation`, `settings`, `security`, `tools`).
- **`namespace`:** `com.example` (للتوافق مع قالب المشروع).
- **`applicationId`:** `com.aistudio.nexusassistant.nx7k2m`.
- **قيود شفافة:** OCR المحلي عبر ML Kit يدعم اللاتينية/الإنجليزية (لا يوجد نموذج عربي رسمي في ML Kit بعد). الحافظة تُدار بالاستيراد الصريح و`ACTION_SEND` احتراماً لخصوصية أندرويد.

## أوامر البناء المحلي
```bash
chmod +x gradlew
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug -PtargetAbi=arm64-v8a
```
