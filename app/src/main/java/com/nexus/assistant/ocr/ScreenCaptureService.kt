package com.nexus.assistant.ocr

import android.app.Activity
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.NexusApplication
import com.example.R
import com.nexus.assistant.core.NotificationChannels
import com.nexus.assistant.core.Routes
import com.nexus.assistant.floating.FloatingAssistantService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Single-shot MediaProjection foreground service for user-initiated screen OCR.
 * Stops immediately after capturing one frame.
 * When launched with EXTRA_RETURN_TO_OVERLAY=true from the floating bubble, delivers
 * the extracted text right back to FloatingAssistantService WITHOUT leaving the current app!
 */
class ScreenCaptureService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val handler = Handler(Looper.getMainLooper())
    private var captured = false
    private var returnToOverlay = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        NotificationChannels.ensureAll(this)
        returnToOverlay = intent?.getBooleanExtra(EXTRA_RETURN_TO_OVERLAY, false) ?: false

        val notification = NotificationCompat.Builder(this, NotificationChannels.CAPTURE_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.fgs_capture_title))
            .setContentText(getString(R.string.fgs_capture_text))
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIF_ID, notification)
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != Activity.RESULT_OK || resultData == null) {
            if (returnToOverlay) FloatingAssistantService.restoreAfterCancel(applicationContext)
            cleanupAndStop()
            return START_NOT_STICKY
        }

        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = mgr.getMediaProjection(resultCode, resultData)
        if (projection == null) {
            if (returnToOverlay) FloatingAssistantService.restoreAfterCancel(applicationContext)
            cleanupAndStop()
            return START_NOT_STICKY
        }
        mediaProjection = projection
        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                if (!captured && returnToOverlay) {
                    FloatingAssistantService.showScreenTextResult(applicationContext, "", blockedOrEmpty = true)
                }
                cleanupAndStop()
            }
        }, handler)

        // Small delay lets consent dialog dismiss cleanly before grabbing the frame
        handler.postDelayed({ captureSingleFrame(projection) }, 550L)
        return START_NOT_STICKY
    }

    private fun captureSingleFrame(projection: MediaProjection) {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            metrics.widthPixels = bounds.width()
            metrics.heightPixels = bounds.height()
            metrics.densityDpi = resources.displayMetrics.densityDpi
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
        }

        // Capture at sharp resolution (up to 1080p width) for crisp OCR accuracy
        val scale = if (metrics.widthPixels > 1080) 1080f / metrics.widthPixels else 1f
        val w = (metrics.widthPixels * scale).toInt().coerceAtLeast(480)
        val h = (metrics.heightPixels * scale).toInt().coerceAtLeast(800)
        val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        imageReader = reader

        virtualDisplay = projection.createVirtualDisplay(
            "nexus_ocr_capture",
            w, h, metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null, handler
        )

        reader.setOnImageAvailableListener({ ir ->
            if (captured) return@setOnImageAvailableListener
            val image = ir.acquireLatestImage() ?: return@setOnImageAvailableListener
            captured = true
            try {
                val plane = image.planes[0]
                val buffer = plane.buffer
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val rowPadding = rowStride - pixelStride * w
                val rawBitmap = Bitmap.createBitmap(
                    w + rowPadding / pixelStride,
                    h,
                    Bitmap.Config.ARGB_8888
                )
                rawBitmap.copyPixelsFromBuffer(buffer)
                val cropped = Bitmap.createBitmap(rawBitmap, 0, 0, w, h)
                rawBitmap.recycle()

                serviceScope.launch {
                    val result = OcrEngine.extractFromBitmap(cropped)
                    cropped.recycle()
                    val text = result.getOrDefault("").trim()
                    val app = applicationContext as NexusApplication
                    if (text.isNotBlank()) {
                        app.container.repository.saveOcr(text, "SCREEN", OcrEngine.ENGINE_LABEL)
                    }

                    if (returnToOverlay) {
                        // Deliver straight to the floating bubble panel — user stays in current app!
                        FloatingAssistantService.showScreenTextResult(
                            applicationContext,
                            text,
                            blockedOrEmpty = text.isBlank()
                        )
                    } else {
                        app.container.deliverOcrResult(text)
                        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(MainActivity.EXTRA_TARGET_ROUTE, Routes.OCR)
                        }
                        startActivity(openIntent)
                    }
                    cleanupAndStop()
                }
            } finally {
                image.close()
            }
        }, handler)

        // Safety timeout so service never lingers if system blocks a secure window
        handler.postDelayed({
            if (!captured) {
                if (returnToOverlay) {
                    FloatingAssistantService.showScreenTextResult(applicationContext, "", blockedOrEmpty = true)
                }
                cleanupAndStop()
            }
        }, 5000L)
    }

    private fun cleanupAndStop() {
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.close() }
        imageReader = null
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val EXTRA_RETURN_TO_OVERLAY = "return_to_overlay"
        private const val NOTIF_ID = 4102
    }
}
