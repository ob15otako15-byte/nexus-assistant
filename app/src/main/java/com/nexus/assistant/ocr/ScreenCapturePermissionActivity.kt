package com.nexus.assistant.ocr

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.nexus.assistant.floating.FloatingAssistantService

/**
 * Transparent helper activity that requests explicit Android MediaProjection consent
 * before starting ScreenCaptureService. Never captures silently.
 * When returnToOverlay is true, the user stays right inside their current app
 * and extracted text is delivered directly into the floating bubble panel.
 */
class ScreenCapturePermissionActivity : ComponentActivity() {

    private var returnToOverlay = false

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, result.data)
                putExtra(ScreenCaptureService.EXTRA_RETURN_TO_OVERLAY, returnToOverlay)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
        } else if (returnToOverlay) {
            // Restore bubble if user cancelled the system consent dialog
            FloatingAssistantService.restoreAfterCancel(this)
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        returnToOverlay = intent?.getBooleanExtra(EXTRA_RETURN_TO_OVERLAY, false) ?: false
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (mgr == null) {
            if (returnToOverlay) FloatingAssistantService.restoreAfterCancel(this)
            finish()
            return
        }
        captureLauncher.launch(mgr.createScreenCaptureIntent())
    }

    companion object {
        const val EXTRA_RETURN_TO_OVERLAY = "extra_return_to_overlay"

        fun launch(context: Context, returnToOverlay: Boolean = false) {
            val intent = Intent(context, ScreenCapturePermissionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                putExtra(EXTRA_RETURN_TO_OVERLAY, returnToOverlay)
            }
            context.startActivity(intent)
        }
    }
}
