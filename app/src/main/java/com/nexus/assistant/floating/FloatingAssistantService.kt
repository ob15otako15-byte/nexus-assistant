package com.nexus.assistant.floating

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.NexusApplication
import com.example.R
import com.nexus.assistant.core.ClipboardUtils
import com.nexus.assistant.core.NotificationChannels
import com.nexus.assistant.core.Routes
import com.nexus.assistant.domain.TextUtilities
import com.nexus.assistant.translation.TranslateOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Real TYPE_APPLICATION_OVERLAY floating assistant bubble + expandable panel.
 * Respects Android overlay permission, foreground service type (specialUse on API 34+),
 * pause/resume/stop notification actions, edge snapping, and saved bubble position.
 */
class FloatingAssistantService : Service() {

    private var windowManager: WindowManager? = null
    private var bubbleView: View? = null
    private var panelView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var isPaused = false
    private var isExpanded = false
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensureAll(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopFloating()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                isPaused = true
                removePanel()
                bubbleView?.visibility = View.GONE
                updatePreferenceState(enabled = true, paused = true)
                startForegroundWithNotification()
                return START_STICKY
            }
            ACTION_RESUME -> {
                isPaused = false
                bubbleView?.visibility = View.VISIBLE
                updatePreferenceState(enabled = true, paused = false)
                startForegroundWithNotification()
                return START_STICKY
            }
        }

        if (!Settings.canDrawOverlays(this)) {
            updatePreferenceState(enabled = false, paused = false)
            stopSelf()
            return START_NOT_STICKY
        }

        isPaused = false
        startForegroundWithNotification()
        updatePreferenceState(enabled = true, paused = false)

        if (bubbleView == null) {
            serviceScope.launch {
                val app = applicationContext as NexusApplication
                val prefs = app.container.preferences.settingsFlow.first()
                createBubble(prefs.floatingX, prefs.floatingY, prefs.floatingOpacity)
                if (prefs.floatingExpandedDefault) showPanel()
            }
        } else {
            bubbleView?.visibility = View.VISIBLE
        }
        return START_STICKY
    }

    private fun startForegroundWithNotification() {
        val openIntent = PendingIntent.getActivity(
            this, 10,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pauseResumeIntent = PendingIntent.getService(
            this, 11,
            Intent(this, FloatingAssistantService::class.java).apply {
                action = if (isPaused) ACTION_RESUME else ACTION_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 12,
            Intent(this, FloatingAssistantService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, NotificationChannels.FLOATING_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.fgs_floating_title))
            .setContentText(
                if (isPaused) getString(R.string.fgs_floating_action_pause)
                else getString(R.string.fgs_floating_text)
            )
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(
                0,
                if (isPaused) getString(R.string.fgs_floating_action_resume)
                else getString(R.string.fgs_floating_action_pause),
                pauseResumeIntent
            )
            .addAction(0, getString(R.string.fgs_floating_action_stop), stopIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    @SuppressLint("ClickableViewAccessibility")
    private fun createBubble(savedX: Int, savedY: Int, opacity: Float) {
        val size = dp(56)
        val bubble = TextView(this).apply {
            text = "N"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            alpha = opacity.coerceIn(0.55f, 1.0f)
            elevation = dp(8).toFloat()
            contentDescription = "NEXUS Floating Assistant"
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#00E5FF"), Color.parseColor("#7C4DFF"))
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(2), Color.parseColor("#66FFFFFF"))
            }
        }

        val params = WindowManager.LayoutParams(
            size, size,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY.coerceAtLeast(dp(80))
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                    params.x = startX + dx
                    params.y = (startY + dy).coerceIn(dp(24), resources.displayMetrics.heightPixels - dp(96))
                    runCatching { windowManager?.updateViewLayout(bubble, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        if (panelView == null) showPanel() else removePanel()
                    } else {
                        // Snap smoothly to nearest horizontal screen edge
                        val screenW = resources.displayMetrics.widthPixels
                        params.x = if (params.x + size / 2 < screenW / 2) dp(8) else screenW - size - dp(8)
                        runCatching { windowManager?.updateViewLayout(bubble, params) }
                        val app = applicationContext as NexusApplication
                        serviceScope.launch(Dispatchers.IO) {
                            app.container.preferences.saveFloatingPosition(params.x, params.y)
                        }
                    }
                    true
                }
                else -> false
            }
        }

        bubbleParams = params
        bubbleView = bubble
        runCatching { windowManager?.addView(bubble, params) }
    }

    private fun showPanel() {
        removePanel()
        isExpanded = false
        val app = applicationContext as NexusApplication
        val panelWidth = dp(290)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE0B1120"))
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.parseColor("#6600E5FF"))
            }
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "NEXUS"
            setTextColor(Color.parseColor("#00E5FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener { removePanel() }
        }
        val modeBtn = TextView(this).apply {
            text = "⤢"
            setTextColor(Color.parseColor("#A78BFA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        headerRow.addView(title)
        headerRow.addView(modeBtn)
        headerRow.addView(closeBtn)
        root.addView(headerRow)

        val outputScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(74)
            ).apply {
                topMargin = dp(8)
                bottomMargin = dp(10)
            }
        }
        val outputText = TextView(this).apply {
            text = "جاهز • Ready — اختر إجراءً سريعاً بالأسفل"
            setTextColor(Color.parseColor("#E2E8F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF141E33"))
                cornerRadius = dp(12).toFloat()
            }
        }
        outputScroll.addView(outputText)
        root.addView(outputScroll)

        modeBtn.setOnClickListener {
            isExpanded = !isExpanded
            val lp = outputScroll.layoutParams
            lp.height = if (isExpanded) dp(180) else dp(74)
            outputScroll.layoutParams = lp
        }

        fun makeActionBtn(label: String, accentHex: String, onClick: () -> Unit): Button {
            return Button(this).apply {
                text = label
                isAllCaps = false
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(accentHex))
                    cornerRadius = dp(12).toFloat()
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(38)
                ).apply { bottomMargin = dp(6) }
                setOnClickListener { onClick() }
            }
        }

        root.addView(makeActionBtn("ترجمة الحافظة • Translate Clip", "#1E3A5F") {
            val clip = ClipboardUtils.readCurrentText(this)
            if (clip.isNullOrBlank()) {
                outputText.text = "الحافظة فارغة • Clipboard is empty (Android restricts background reads)."
            } else {
                outputText.text = "جارٍ الترجمة محلياً..."
                serviceScope.launch {
                    val detected = withContext(Dispatchers.IO) { app.container.translationEngine.detectLanguage(clip) }
                    val src = detected ?: "en"
                    val dst = if (src == "ar") "en" else "ar"
                    when (val res = withContext(Dispatchers.IO) { app.container.translationEngine.translateOffline(clip, src, dst) }) {
                        is TranslateOutcome.Success -> outputText.text = "[${res.engine}]\n${res.text}"
                        is TranslateOutcome.ModelMissing -> outputText.text = "نموذج اللغة غير محمّل — افتح الترجمة لتحميله ($src → $dst)."
                        is TranslateOutcome.Failure -> outputText.text = res.message
                    }
                }
            }
        })

        root.addView(makeActionBtn("تلخيص محلي • Local Summary", "#2D235A") {
            val clip = ClipboardUtils.readCurrentText(this)
            if (clip.isNullOrBlank()) {
                outputText.text = "انسخ نصاً أولاً أو افتح NEXUS للصقه."
            } else {
                outputText.text = TextUtilities.extractiveSummarize(clip, 3)
            }
        })

        root.addView(makeActionBtn("فتح الحافظة • Open Clipboard", "#163345") {
            openAppRoute(Routes.CLIPBOARD)
        })

        root.addView(makeActionBtn("فتح OCR • Scan Text", "#163345") {
            openAppRoute(Routes.OCR)
        })

        root.addView(makeActionBtn("المساعد • Open Assistant", "#0E4A5C") {
            openAppRoute(Routes.ASSISTANT)
        })

        val footerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        }
        val stopChip = TextView(this).apply {
            text = getString(R.string.fgs_floating_action_stop)
            setTextColor(Color.parseColor("#FDA4AF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(14), dp(6), dp(14), dp(6))
            setOnClickListener { stopFloating() }
        }
        footerRow.addView(stopChip)
        root.addView(footerRow)

        val params = WindowManager.LayoutParams(
            panelWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }
        panelView = root
        runCatching { windowManager?.addView(root, params) }
    }

    private fun openAppRoute(route: String) {
        removePanel()
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_TARGET_ROUTE, route)
        }
        startActivity(intent)
    }

    private fun removePanel() {
        panelView?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        panelView = null
    }

    private fun stopFloating() {
        removePanel()
        bubbleView?.let { v -> runCatching { windowManager?.removeView(v) } }
        bubbleView = null
        updatePreferenceState(enabled = false, paused = false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun updatePreferenceState(enabled: Boolean, paused: Boolean) {
        val app = applicationContext as NexusApplication
        serviceScope.launch(Dispatchers.IO) {
            app.container.preferences.setFloatingState(enabled, paused)
        }
    }

    override fun onDestroy() {
        removePanel()
        bubbleView?.let { v -> runCatching { windowManager?.removeView(v) } }
        bubbleView = null
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.nexus.assistant.floating.START"
        const val ACTION_PAUSE = "com.nexus.assistant.floating.PAUSE"
        const val ACTION_RESUME = "com.nexus.assistant.floating.RESUME"
        const val ACTION_STOP = "com.nexus.assistant.floating.STOP"
        private const val NOTIF_ID = 4101

        fun start(context: Context) {
            val intent = Intent(context, FloatingAssistantService::class.java).apply { action = ACTION_START }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun pause(context: Context) {
            context.startService(Intent(context, FloatingAssistantService::class.java).apply { action = ACTION_PAUSE })
        }

        fun resume(context: Context) {
            context.startService(Intent(context, FloatingAssistantService::class.java).apply { action = ACTION_RESUME })
        }

        fun stop(context: Context) {
            context.startService(Intent(context, FloatingAssistantService::class.java).apply { action = ACTION_STOP })
        }
    }
}
