package com.nexus.assistant.tools

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.nexus.assistant.core.AppLanguage
import com.nexus.assistant.core.ClipboardUtils
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.core.ShareUtils
import com.nexus.assistant.settings.SettingsSubTopBar
import com.nexus.assistant.ui.theme.GlassCard
import com.nexus.assistant.ui.theme.NexusGradientButton
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

@Composable
fun QrToolScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val s = LocalAppStrings.current
    val isAr = s.language == AppLanguage.ARABIC
    val context = LocalContext.current

    var tab by remember { mutableStateOf(0) } // 0 generate, 1 scan
    var qrInput by remember { mutableStateOf("https://nexus.local") }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var scannedValue by remember { mutableStateOf("") }
    var hasCamera by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasCamera = it
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(s.toolQr, onBack)
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = tab == 0,
                onClick = { tab = 0 },
                leadingIcon = { Icon(Icons.Rounded.QrCode2, contentDescription = null) },
                label = { Text(if (isAr) "توليد QR" else "Generate QR") },
                modifier = Modifier.testTag("qr_tab_generate")
            )
            FilterChip(
                selected = tab == 1,
                onClick = {
                    tab = 1
                    if (!hasCamera) camPermLauncher.launch(Manifest.permission.CAMERA)
                },
                leadingIcon = { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null) },
                label = { Text(if (isAr) "مسح بالكاميرا" else "Scan Camera") },
                modifier = Modifier.testTag("qr_tab_scan")
            )
        }

        if (tab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item {
                    OutlinedTextField(
                        value = qrInput,
                        onValueChange = { qrInput = it },
                        label = { Text(if (isAr) "النص أو الرابط" else "Text or URL") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("qr_text_input")
                    )
                }
                item {
                    NexusGradientButton(
                        text = if (isAr) "توليد رمز QR" else "Generate QR Code",
                        icon = Icons.Rounded.QrCode2,
                        modifier = Modifier.fillMaxWidth().testTag("qr_generate_btn"),
                        onClick = {
                            if (qrInput.isNotBlank()) {
                                qrBitmap = generateQrBitmap(qrInput.trim(), 640)
                            }
                        }
                    )
                }
                qrBitmap?.let { bmp ->
                    item {
                        GlassCard {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(230.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White)
                                        .padding(10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Generated QR Code",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = { shareQrBitmap(context, bmp) }) {
                                        Icon(Icons.Rounded.Share, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(s.share)
                                    }
                                    OutlinedButton(onClick = { ClipboardUtils.copyText(context, qrInput, toastMsg = s.copied) }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(s.copy)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!hasCamera) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(if (isAr) "يلزم إذن الكاميرا لمسح رموز QR محلياً." else "Camera permission is required to scan QR codes offline.")
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { camPermLauncher.launch(Manifest.permission.CAMERA) }) {
                            Text(s.enable)
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(290.dp)
                            .clip(RoundedCornerShape(22.dp))
                    ) {
                        QrCameraPreview(onDetected = { value ->
                            if (value.isNotBlank() && value != scannedValue) scannedValue = value
                        })
                    }
                }
                if (scannedValue.isNotBlank()) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(if (isAr) "النتيجة:" else "Detected:", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(scannedValue, style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { ClipboardUtils.copyText(context, scannedValue, toastMsg = s.copied) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(s.copy)
                            }
                            if (scannedValue.startsWith("http://") || scannedValue.startsWith("https://")) {
                                OutlinedButton(onClick = { ShareUtils.openUrl(context, scannedValue) }) {
                                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(s.open)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun generateQrBitmap(content: String, size: Int): Bitmap? {
    return runCatching {
        val hints = mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.MARGIN to 1)
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (x in 0 until size) {
            for (y in 0 until size) {
                bmp.setPixel(x, y, if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
            }
        }
        bmp
    }.getOrNull()
}

private fun shareQrBitmap(context: android.content.Context, bitmap: Bitmap) {
    runCatching {
        val dir = File(context.cacheDir, "qr").apply { mkdirs() }
        val file = File(dir, "nexus_qr.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "NEXUS QR"))
    }.onFailure {
        Toast.makeText(context, it.localizedMessage ?: "Share failed", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun QrCameraPreview(onDetected: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember { BarcodeScanning.getClient() }

    DisposableEffect(Unit) {
        onDispose {
            executor.shutdown()
            scanner.close()
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener({
                val cameraProvider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(executor) { imageProxy ->
                    @androidx.camera.core.ExperimentalGetImage
                    val mediaImage = imageProxy.image
                    if (mediaImage != null) {
                        val img = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                        scanner.process(img)
                            .addOnSuccessListener { barcodes ->
                                val raw = barcodes.firstOrNull()?.rawValue
                                if (!raw.isNullOrBlank()) onDetected(raw)
                            }
                            .addOnCompleteListener { imageProxy.close() }
                    } else {
                        imageProxy.close()
                    }
                }
                runCatching {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )
}
