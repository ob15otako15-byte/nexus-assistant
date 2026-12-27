package com.nexus.assistant.ocr

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.nexus.assistant.core.AppContainer
import com.nexus.assistant.core.AppLanguage
import com.nexus.assistant.core.ClipboardUtils
import com.nexus.assistant.core.FormatUtils
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.core.Routes
import com.nexus.assistant.core.ShareUtils
import com.nexus.assistant.settings.SettingsSubTopBar
import com.nexus.assistant.ui.theme.GlassCard
import com.nexus.assistant.ui.theme.LocalNexusAccents
import com.nexus.assistant.ui.theme.NexusGradientButton
import com.nexus.assistant.ui.theme.StatusPill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun OcrScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalAppStrings.current
    val isAr = s.language == AppLanguage.ARABIC
    val accents = LocalNexusAccents.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val history by container.repository.ocrRecords.collectAsStateWithLifecycle(emptyList())

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var extractedText by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showCamera by remember { mutableStateOf(false) }
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    LaunchedEffect(Unit) {
        val handoff = container.consumeOcrHandoff()
        if (handoff != null) {
            extractedText = handoff
            if (handoff.isBlank()) {
                Toast.makeText(
                    context,
                    if (isAr) "لم يُعثر على نص لاتيني في لقطة الشاشة" else "No readable Latin text found on screen",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            showCamera = false
            busy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) { OcrEngine.extractFromUri(context, uri) }
                busy = false
                res.onSuccess { text ->
                    extractedText = text
                    if (text.isNotBlank()) {
                        container.repository.saveOcr(text, "GALLERY", OcrEngine.ENGINE_LABEL)
                    } else {
                        Toast.makeText(
                            context,
                            if (isAr) "لم يُكتشف نص واضح في الصورة" else "No text detected in image",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "OCR failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val camPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPerm = granted
        if (granted) showCamera = true
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(s.toolOcr, onBack)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Honest language limitation banner
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(s.offlineBadge, accents.emerald, accents.emeraldContainer)
                        StatusPill("ML Kit Latin", accents.cyan, accents.glowCyan)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (isAr) "ملاحظة شفافة: محرك OCR المحلي (ML Kit) يتعرّف بدقة عالية على الإنجليزية والحروف اللاتينية محلياً دون إنترنت. لا يتوفر حالياً نموذج عربي رسمي في ML Kit."
                        else "Honest note: On-device ML Kit OCR accurately extracts English/Latin text offline. Google ML Kit does not currently ship an official Arabic OCR model.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Action Buttons (Photo Picker, Camera, MediaProjection Screen Capture)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).testTag("ocr_gallery_btn")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (isAr) "صورة" else "Gallery", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            if (hasCameraPerm) showCamera = !showCamera
                            else camPermLauncher.launch(Manifest.permission.CAMERA)
                        },
                        modifier = Modifier.weight(1f).testTag("ocr_camera_btn")
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (isAr) "كاميرا" else "Camera", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { ScreenCapturePermissionActivity.launch(context) },
                        modifier = Modifier.weight(1f).testTag("ocr_screen_btn")
                    ) {
                        Icon(Icons.Rounded.Screenshot, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (isAr) "الشاشة" else "Screen", maxLines = 1)
                    }
                }
            }

            if (showCamera && hasCameraPerm) {
                item {
                    OcrCameraCaptureBox(
                        onCaptured = { file ->
                            showCamera = false
                            busy = true
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    val bmp = BitmapFactory.decodeFile(file.absolutePath)
                                    val out = if (bmp != null) OcrEngine.extractFromBitmap(bmp) else Result.failure(Exception("Decode failed"))
                                    bmp?.recycle()
                                    file.delete()
                                    out
                                }
                                busy = false
                                res.onSuccess { text ->
                                    extractedText = text
                                    if (text.isNotBlank()) container.repository.saveOcr(text, "CAMERA", OcrEngine.ENGINE_LABEL)
                                }.onFailure {
                                    Toast.makeText(context, it.localizedMessage ?: "Capture failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onCancel = { showCamera = false },
                        isAr = isAr
                    )
                }
            }

            if (selectedUri != null && !showCamera) {
                item {
                    AsyncImage(
                        model = selectedUri,
                        contentDescription = "Selected OCR image",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                }
            }

            if (busy) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.width(12.dp))
                        Text(if (isAr) "جارٍ استخراج النص محلياً..." else "Extracting text locally...")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = extractedText,
                    onValueChange = { extractedText = it },
                    label = { Text(if (isAr) "النص المستخرج (قابل للتعديل)" else "Extracted Text (editable)") },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("ocr_result_field")
                )
            }

            if (extractedText.isNotBlank()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NexusGradientButton(
                            text = s.sendToTranslate,
                            icon = Icons.Rounded.Translate,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                container.sendToTranslate(extractedText)
                                onNavigate(Routes.TRANSLATE)
                            }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(onClick = { ClipboardUtils.copyText(context, extractedText, toastMsg = s.copied) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = s.copy)
                        }
                        IconButton(onClick = {
                            container.sendToAssistant(extractedText)
                            onNavigate(Routes.ASSISTANT)
                        }) { Icon(Icons.Rounded.AutoAwesome, contentDescription = s.sendToAssistant) }
                        IconButton(onClick = {
                            container.sendToNote(extractedText)
                            onNavigate(Routes.NOTES)
                        }) { Icon(Icons.Rounded.EditNote, contentDescription = s.sendToNotes) }
                        IconButton(onClick = { ShareUtils.shareText(context, extractedText) }) {
                            Icon(Icons.Rounded.Share, contentDescription = s.share)
                        }
                    }
                }
            }

            if (history.isNotEmpty()) {
                item {
                    Text(
                        if (isAr) "عمليات الاستخراج السابقة" else "Recent Extractions",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(history.take(8), key = { it.id }) { rec ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { extractedText = rec.extractedText }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(rec.source, accents.violet, accents.glowViolet)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    FormatUtils.formatTimestamp(rec.createdAt, s.language),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                IconButton(onClick = { scope.launch { container.repository.deleteOcr(rec) } }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = s.delete, tint = accents.rose)
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(rec.extractedText, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun OcrCameraCaptureBox(
    onCaptured: (File) -> Unit,
    onCancel: () -> Unit,
    isAr: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val imageCapture = remember { ImageCapture.Builder().build() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(20.dp))
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val pv = PreviewView(ctx)
                    val future = ProcessCameraProvider.getInstance(ctx)
                    future.addListener({
                        val provider = future.get()
                        val preview = Preview.Builder().build().also { it.surfaceProvider = pv.surfaceProvider }
                        runCatching {
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    pv
                }
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                modifier = Modifier.weight(1f),
                onClick = {
                    val file = File(context.cacheDir, "ocr_cam_${System.currentTimeMillis()}.jpg")
                    val opts = ImageCapture.OutputFileOptions.Builder(file).build()
                    imageCapture.takePicture(
                        opts,
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                onCaptured(file)
                            }
                            override fun onError(exception: ImageCaptureException) {
                                Toast.makeText(context, exception.localizedMessage ?: "Camera error", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (isAr) "التقاط واستخراج" else "Capture & Scan")
            }
            OutlinedButton(onClick = onCancel) {
                Text(if (isAr) "إلغاء" else "Cancel")
            }
        }
    }
}
