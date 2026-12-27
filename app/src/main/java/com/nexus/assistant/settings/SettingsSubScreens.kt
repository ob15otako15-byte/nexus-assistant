package com.nexus.assistant.settings

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.nexus.assistant.assistant.AiResult
import com.nexus.assistant.core.AppContainer
import com.nexus.assistant.core.AppLanguage
import com.nexus.assistant.core.FormatUtils
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.data.AiProviderType
import com.nexus.assistant.data.NexusDatabase
import com.nexus.assistant.data.UserSettings
import com.nexus.assistant.security.DeviceAuthManager
import com.nexus.assistant.ui.theme.GlassCard
import com.nexus.assistant.ui.theme.JetBrainsMonoFontFamily
import com.nexus.assistant.ui.theme.LocalNexusAccents
import com.nexus.assistant.ui.theme.NexusGradientButton
import com.nexus.assistant.ui.theme.StatusPill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsSubTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("settings_sub_back")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
fun PermissionsScreen(onBack: () -> Unit) {
    val s = LocalAppStrings.current
    val isAr = s.language == AppLanguage.ARABIC
    val context = LocalContext.current
    val accents = LocalNexusAccents.current
    var refreshTick by remember { mutableStateOf(0) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshTick++ }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshTick++ }

    val canOverlay = remember(refreshTick) { Settings.canDrawOverlays(context) }
    val hasCamera = remember(refreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }
    val hasNotif = remember(refreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }
    val hasBiometric = remember { DeviceAuthManager.isAvailable(context) }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(s.settingsPermissions, onBack)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PermissionCard(
                    title = if (isAr) "الظهور فوق التطبيقات (Overlay)" else "Display over other apps (Overlay)",
                    desc = if (isAr) "مطلوبة فقط لتشغيل فقاعة المساعد العائم القابلة للسحب." else "Used solely to display the draggable floating assistant bubble.",
                    granted = canOverlay,
                    actionLabel = s.open,
                    onAction = {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                )
            }
            item {
                PermissionCard(
                    title = if (isAr) "الإشعارات (Notifications)" else "Notifications",
                    desc = if (isAr) "مطلوبة لإشعار الخدمة العائمة والتذكيرات المجدولة." else "Required for the foreground floating service notification and reminders.",
                    granted = hasNotif,
                    actionLabel = s.enable,
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }
            item {
                PermissionCard(
                    title = if (isAr) "الكاميرا (Camera)" else "Camera",
                    desc = if (isAr) "تُستخدم فقط عند مسح النصوص OCR أو رموز QR. تبقى الصور محلية." else "Used only when scanning text (OCR) or QR codes on-device.",
                    granted = hasCamera,
                    actionLabel = s.enable,
                    onAction = { cameraLauncher.launch(Manifest.permission.CAMERA) }
                )
            }
            item {
                PermissionCard(
                    title = if (isAr) "قفل الجهاز / البصمة" else "Biometrics / Device Lock",
                    desc = if (isAr) "لحماية عناصر الحافظة الخاصة المشفرة محلياً عبر Android Keystore." else "Protects locked clipboard entries encrypted with Android Keystore.",
                    granted = hasBiometric,
                    actionLabel = s.open,
                    onAction = {
                        context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                )
            }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (isAr) "الصلاحيات الحساسة غير المطلوبة" else "Restricted Permissions We Avoid",
                        style = MaterialTheme.typography.titleSmall,
                        color = accents.emerald
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (isAr) "• لا نستخدم Accessibility Service.\n• لا نطلب صلاحية قراءة كل الصور (نستخدم Android Photo Picker).\n• لا نقرأ الحافظة بالخلفية بشكل مخفي."
                        else "• No Accessibility Service abuse.\n• No broad storage permissions (uses Android Photo Picker).\n• No hidden background clipboard scraping.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                OutlinedButton(
                    onClick = { refreshTick++ },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isAr) "تحديث الحالة" else "Refresh Status")
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    desc: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val s = LocalAppStrings.current
    val accents = LocalNexusAccents.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            StatusPill(
                text = if (granted) s.granted else s.needed,
                dotColor = if (granted) accents.emerald else accents.amber,
                containerColor = if (granted) accents.emeraldContainer else accents.amberContainer
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!granted) {
            Spacer(Modifier.height(10.dp))
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
fun PrivacyScreen(
    container: AppContainer,
    settings: UserSettings,
    onBack: () -> Unit
) {
    val s = LocalAppStrings.current
    val isAr = s.language == AppLanguage.ARABIC
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accents = LocalNexusAccents.current
    var showWipeConfirm by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val json = container.repository.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, if (isAr) "تم تصدير النسخة الاحتياطية" else "Backup exported", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val count = runCatching { container.repository.importBackupJson(text) }.getOrDefault(-1)
                withContext(Dispatchers.Main) {
                    val msg = if (count >= 0) {
                        if (isAr) "تم استيراد $count عنصر" else "Imported $count items"
                    } else {
                        if (isAr) "ملف JSON غير صالح" else "Invalid JSON backup file"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(s.settingsPrivacy, onBack)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (isAr) "ما يبقى على جهازك vs ما يُرسل للإنترنت" else "On-Device vs Online Disclosure",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (isAr) "✅ محلي بالكامل: الحافظة، الملاحظات، التذكيرات، سجل OCR، الترجمة (بعد تنزيل الحزم)، رموز QR، أدوات النص.\n\n🔐 مشفّر عبر Android Keystore: مفتاح AI وعناصر الحافظة المقفلة.\n\n🌐 يتطلب إنترنت فقط عند اختيارك: تنزيل حزم ML Kit، أو إرسال رسالة لمزود AI الذي أعددته بنفسك."
                        else "✅ On-device only: Clipboard, Notes, Reminders, OCR records, Offline Translation (after pack download), QR codes, Text utilities.\n\n🔐 Encrypted via Android Keystore: Your AI API key & locked clipboard entries.\n\n🌐 Online only when you opt in: Downloading ML Kit language packs, or sending prompts to the remote AI provider you configure.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isAr) "وضع الخصوصية للحافظة" else "Clipboard Privacy Mode", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (isAr) "منع حفظ كلمات المرور ورموز OTP ومفاتيح API تلقائياً" else "Automatically block passwords, OTPs, cards, and API keys",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.privacyMode,
                            onCheckedChange = { scope.launch { container.preferences.setPrivacyMode(it) } }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (isAr) "التنظيف التلقائي للعناصر غير المثبتة:" else "Auto-cleanup unpinned items:",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(7, 30, 90, 0).forEach { days ->
                            FilterChip(
                                selected = settings.autoCleanupDays == days,
                                onClick = { scope.launch { container.preferences.setAutoCleanupDays(days) } },
                                label = {
                                    Text(if (days == 0) (if (isAr) "أبداً" else "Off") else "${days}d")
                                }
                            )
                        }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { exportLauncher.launch("nexus_backup_${System.currentTimeMillis()}.json") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "تصدير JSON" else "Export JSON")
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "استيراد" else "Import")
                    }
                }
            }
            item {
                Button(
                    onClick = { showWipeConfirm = true },
                    colors = ButtonDefaults.buttonColors(containerColor = accents.rose),
                    modifier = Modifier.fillMaxWidth().testTag("privacy_wipe_all_btn")
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isAr) "مسح جميع البيانات المحلية" else "Erase All Local Data")
                }
            }
        }
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            title = { Text(if (isAr) "تأكيد المسح النهائي" else "Confirm Permanent Wipe") },
            text = { Text(if (isAr) "سيتم حذف جميع الملاحظات والحافظة والمحادثات والترجمات والتذكيرات." else "All notes, clipboard items, chats, translations, and reminders will be deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    showWipeConfirm = false
                    scope.launch {
                        container.repository.clearAllLocalData()
                        Toast.makeText(context, if (isAr) "تم مسح البيانات" else "Local data cleared", Toast.LENGTH_SHORT).show()
                    }
                }) { Text(s.confirm, color = accents.rose) }
            },
            dismissButton = { TextButton(onClick = { showWipeConfirm = false }) { Text(s.cancel) } }
        )
    }
}

@Composable
fun AiConfigScreen(
    container: AppContainer,
    settings: UserSettings,
    onBack: () -> Unit
) {
    val s = LocalAppStrings.current
    val isAr = s.language == AppLanguage.ARABIC
    val accents = LocalNexusAccents.current
    val scope = rememberCoroutineScope()

    var provider by remember(settings.aiProviderType) { mutableStateOf(settings.aiProviderType) }
    var baseUrl by remember(settings.aiBaseUrl) { mutableStateOf(settings.aiBaseUrl) }
    var model by remember(settings.aiModel) { mutableStateOf(settings.aiModel) }
    var apiKeyInput by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(s.settingsAiProvider, onBack)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (isAr) "مفتاحك الخاص — لا توجد مفاتيح مدمجة" else "Bring Your Own Key — Zero Hardcoded Secrets",
                        style = MaterialTheme.typography.titleSmall,
                        color = accents.cyan
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (isAr) "يُشفّر مفتاح API باستخدام Android Keystore AES-256-GCM ولا يظهر في السجلات أبداً. عند عدم إعداده، يعمل التطبيق بالكامل عبر الأدوات المحلية."
                        else "Your API key is encrypted with Android Keystore AES-256-GCM and never logged. Without a key, NEXUS runs in transparent Local Utility Mode.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = provider == AiProviderType.NONE,
                        onClick = { provider = AiProviderType.NONE },
                        label = { Text(if (isAr) "معطّل (محلي)" else "None") }
                    )
                    FilterChip(
                        selected = provider == AiProviderType.OPENAI_COMPATIBLE,
                        onClick = {
                            provider = AiProviderType.OPENAI_COMPATIBLE
                            if (baseUrl.isBlank()) baseUrl = "https://api.openai.com/v1/chat/completions"
                            if (model.startsWith("gemini")) model = "gpt-4o-mini"
                        },
                        label = { Text("OpenAI-API") }
                    )
                    FilterChip(
                        selected = provider == AiProviderType.GEMINI_REST,
                        onClick = {
                            provider = AiProviderType.GEMINI_REST
                            if (!model.startsWith("gemini")) model = "gemini-2.0-flash"
                        },
                        label = { Text("Gemini REST") }
                    )
                }
            }

            if (provider == AiProviderType.OPENAI_COMPATIBLE) {
                item {
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("Endpoint URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            if (provider != AiProviderType.NONE) {
                item {
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text(if (isAr) "اسم النموذج (Model)" else "Model ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = {
                            Text(
                                if (settings.hasAiApiKey) (if (isAr) "مفتاح محفوظ (أدخل جديداً للاستبدال)" else "Key saved (enter to replace)")
                                else "API Key"
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("ai_api_key_input")
                    )
                }
            }

            item {
                NexusGradientButton(
                    text = s.save,
                    icon = Icons.Rounded.AutoAwesome,
                    modifier = Modifier.fillMaxWidth().testTag("ai_save_btn"),
                    onClick = {
                        scope.launch {
                            container.preferences.saveAiConfig(
                                provider = provider,
                                baseUrl = baseUrl,
                                model = model,
                                apiKeyPlain = if (apiKeyInput.isNotBlank()) apiKeyInput else null
                            )
                            apiKeyInput = ""
                            statusMsg = if (isAr) "تم حفظ الإعدادات بشكل مشفر." else "Configuration saved securely."
                        }
                    }
                )
            }

            if (provider != AiProviderType.NONE) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                testing = true
                                statusMsg = null
                                scope.launch {
                                    val res = container.aiServiceManager.testConnection(isAr)
                                    testing = false
                                    statusMsg = when (res) {
                                        is AiResult.Success -> if (isAr) "✅ الاتصال ناجح (${res.engineLabel})" else "✅ Connected (${res.engineLabel})"
                                        is AiResult.Failure -> "❌ ${res.message}"
                                    }
                                }
                            },
                            enabled = !testing,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (testing) CircularProgressIndicator(modifier = Modifier.height(16.dp).width(16.dp), strokeWidth = 2.dp)
                            else Text(if (isAr) "اختبار الاتصال" else "Test Connection")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    container.preferences.clearAiCredentials()
                                    provider = AiProviderType.NONE
                                    apiKeyInput = ""
                                    statusMsg = if (isAr) "تم حذف المفتاح." else "Credentials removed."
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isAr) "حذف المفتاح" else "Remove Key", color = accents.rose)
                        }
                    }
                }
            }

            if (statusMsg != null) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(statusMsg!!, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun DiagnosticsScreen(
    container: AppContainer,
    settings: UserSettings,
    onBack: () -> Unit
) {
    val s = LocalAppStrings.current
    val isAr = s.language == AppLanguage.ARABIC
    val context = LocalContext.current
    var packs by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(Unit) {
        packs = container.translationEngine.getDownloadedLanguageCodes()
    }

    val dbSize = remember {
        context.getDatabasePath(NexusDatabase.DB_NAME).takeIf { it.exists() }?.length() ?: 0L
    }
    val memInfo = remember {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
    }
    val canOverlay = Settings.canDrawOverlays(context)
    val hasCamera = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else true

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(s.settingsDiagnostics, onBack)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    DiagRow("App", "NEXUS v1.0.0 (Build 1)")
                    DiagRow("Android", "API ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})")
                    DiagRow("Device", "${Build.MANUFACTURER} ${Build.MODEL}")
                    DiagRow("RAM Total", FormatUtils.formatBytes(memInfo.totalMem))
                    DiagRow("RAM Available", FormatUtils.formatBytes(memInfo.availMem))
                    DiagRow("Room DB Size", FormatUtils.formatBytes(dbSize))
                }
            }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    DiagRow("Overlay Permission", if (canOverlay) "GRANTED" else "NOT GRANTED")
                    DiagRow("Camera Permission", if (hasCamera) "GRANTED" else "NOT GRANTED")
                    DiagRow("Notifications", if (hasNotif) "GRANTED" else "NOT GRANTED")
                    DiagRow("Biometrics Ready", if (DeviceAuthManager.isAvailable(context)) "YES" else "NO")
                }
            }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    DiagRow("Offline Packs", if (packs.isEmpty()) (if (isAr) "لا يوجد" else "None") else packs.joinToString(", "))
                    DiagRow("AI Provider", settings.aiProviderType.name)
                    DiagRow("AI Key Stored", if (settings.hasAiApiKey) "YES (Encrypted)" else "NO")
                    DiagRow("AI Last Status", settings.lastAiStatus)
                }
            }
        }
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val s = LocalAppStrings.current
    val isAr = s.language == AppLanguage.ARABIC
    val accents = LocalNexusAccents.current
    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(s.settingsAbout, onBack)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("NEXUS v1.0.0", style = MaterialTheme.typography.headlineMedium, color = accents.cyan)
                    Spacer(Modifier.height(4.dp))
                    Text(s.tagline, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (isAr) "تطبيق أندرويد أصلي بـ Kotlin و Jetpack Compose و Room و WorkManager و ML Kit و CameraX و ZXing. صُمم للأداء السلس على الأجهزة المتوسطة (6 GB RAM) مع دعم كامل للغة العربية (RTL) والإنجليزية (LTR)."
                        else "Native Android app built with Kotlin, Jetpack Compose, Room, WorkManager, ML Kit, CameraX, and ZXing. Tuned for smooth performance on mid-range phones (6 GB RAM) with full Arabic RTL and English LTR support.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(if (isAr) "حدود معروفة وشفافة" else "Honest Platform Limitations", style = MaterialTheme.typography.titleSmall, color = accents.amber)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (isAr) "• OCR المحلي (ML Kit) يدعم الحروف اللاتينية/الإنجليزية حالياً. لا يوفر Google ML Kit نموذجاً رسمياً للغة العربية دون إنترنت.\n• يقيّد أندرويد قراءة الحافظة بالخلفية؛ لذا نعتمد الاستيراد الصريح وزر المشاركة (Share).\n• تتطلب الترجمة دون إنترنت تنزيل حزم اللغة (~30 MB لكل لغة) مرة واحدة."
                        else "• On-device ML Kit OCR currently supports Latin/English script only. Google ML Kit does not publish an official offline Arabic OCR model.\n• Android restricts background clipboard reading; NEXUS uses explicit paste/import and Share/Process Text intents.\n• Offline translation requires downloading each language pack (~30 MB) once.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
