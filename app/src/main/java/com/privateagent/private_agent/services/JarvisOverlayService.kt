package com.privateagent.private_agent.services

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.toColorInt
import com.privateagent.private_agent.MainActivity
import com.privateagent.private_agent.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

data class OverlayInsight(
    val title: String,
    val body: String,
    val timestampMs: Long = System.currentTimeMillis()
)

class JarvisOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var rootContainer: LinearLayout? = null
    private var menuPanel: LinearLayout? = null
    private var insightCard: LinearLayout? = null
    private var insightTitleView: TextView? = null
    private var insightBodyView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var bubbleVisible = false
    private var menuExpanded = false
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopAndCleanup()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_BUBBLE -> {
                startForegroundCompat()
                if (bubbleVisible) {
                    removeBubbleOverlay()
                } else {
                    attachBubbleOverlayIfPermitted()
                }
                updateNotification()
                return START_STICKY
            }
            ACTION_HIDE_BUBBLE -> {
                startForegroundCompat()
                removeBubbleOverlay()
                updateNotification()
                return START_STICKY
            }
            ACTION_SHOW_INSIGHT -> {
                _isRunning.value = true
                startForegroundCompat()
                attachBubbleOverlayIfPermitted()
                val title = intent.getStringExtra(EXTRA_INSIGHT_TITLE).orEmpty().ifBlank { "JARVIS VISION" }
                val body = intent.getStringExtra(EXTRA_INSIGHT_BODY).orEmpty()
                if (body.isNotBlank()) {
                    showInsightInternal(title, body)
                }
                updateNotification()
                return START_STICKY
            }
            ACTION_SEE_SCREEN -> {
                _isRunning.value = true
                startForegroundCompat()
                attachBubbleOverlayIfPermitted()
                triggerSeeScreenCleanly()
                updateNotification()
                return START_STICKY
            }
            else -> {
                _isRunning.value = true
                startForegroundCompat()
                val showBubble = intent?.getBooleanExtra(EXTRA_SHOW_BUBBLE, true) ?: true
                if (showBubble) {
                    attachBubbleOverlayIfPermitted()
                }
                updateNotification()
                return START_STICKY
            }
        }
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.overlay_notification_channel),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps JARVIS ready in the background with quick pop-up and screen vision controls."
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openPending = PendingIntent.getActivity(
            this,
            100,
            summonIntent(this, openVoice = false),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val seeScreenPending = PendingIntent.getService(
            this,
            104,
            Intent(this, JarvisOverlayService::class.java).apply { action = ACTION_SEE_SCREEN },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cameraPending = PendingIntent.getActivity(
            this,
            105,
            cameraVisionIntent(this),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPending = PendingIntent.getService(
            this,
            103,
            Intent(this, JarvisOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = when {
            bubbleVisible -> "Floating pop-up active • Tap to speak, see screen, or camera"
            Settings.canDrawOverlays(this) -> "Running in background • Bubble hidden"
            else -> "Running in background • Enable Display Over Apps for pop-up"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_arc_reactor_badge)
            .setContentTitle("JARVIS Standing By")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(0, "See Screen", seeScreenPending)
            .addAction(0, "Camera", cameraPending)
            .addAction(0, "Stop", stopPending)
            .build()
    }

    private fun updateNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching { nm.notify(NOTIFICATION_ID, buildNotification()) }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachBubbleOverlayIfPermitted() {
        if (bubbleVisible || windowManager == null) return
        if (!Settings.canDrawOverlays(this)) {
            _isOverlayVisible.value = false
            return
        }

        val dm = resources.displayMetrics
        val density = dm.density
        val bubblePx = (56 * density).toInt()
        val ringPadPx = (4 * density).toInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        // Floating Arc Reactor Bubble
        val bubbleFrame = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor("#E6060D1A".toColorInt())
                setStroke((2 * density).toInt(), "#CC00E5FF".toColorInt())
            }
            elevation = 12 * density
            setPadding(ringPadPx, ringPadPx, ringPadPx, ringPadPx)
        }

        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_arc_reactor_badge)
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = "JARVIS Floating Pop-Up"
            clipToOutline = true
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL }
        }
        bubbleFrame.addView(
            logo,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        // Expandable Liquid Glass Quick-Action Pop-Up Card
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 18 * density
                setColor("#EE081120".toColorInt())
                setStroke((1.2f * density).toInt(), "#9900E5FF".toColorInt())
            }
            elevation = 14 * density
            val hPad = (12 * density).toInt()
            val vPad = (10 * density).toInt()
            setPadding(hPad, vPad, hPad, vPad)

            addView(TextView(this@JarvisOverlayService).apply {
                text = "J.A.R.V.I.S. COPILOT"
                setTextColor("#00E5FF".toColorInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.14f
            })

            val row1 = LinearLayout(this@JarvisOverlayService).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, (8 * density).toInt(), 0, 0)
            }
            row1.addView(makePopupActionButton("Speak", "#00E5FF", "#04101A") {
                collapseMenu()
                startActivity(summonIntent(this@JarvisOverlayService, openVoice = true))
            })
            row1.addView(makeSpacer(6, density))
            row1.addView(makePopupActionButton("See Screen", "#0E4A5C", "#E0F7FA") {
                collapseMenu()
                triggerSeeScreenCleanly()
            })
            row1.addView(makeSpacer(6, density))
            row1.addView(makePopupActionButton("Camera", "#2E1A47", "#E9D5FF") {
                collapseMenu()
                startActivity(cameraVisionIntent(this@JarvisOverlayService))
            })
            addView(row1)

            val row2 = LinearLayout(this@JarvisOverlayService).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, (6 * density).toInt(), 0, 0)
            }
            row2.addView(makePopupActionButton("Open App", "#1E293B", "#F1F5F9") {
                collapseMenu()
                startActivity(summonIntent(this@JarvisOverlayService, openVoice = false))
            })
            row2.addView(makeSpacer(6, density))
            row2.addView(makePopupActionButton("Hide", "#2B1117", "#FDA4AF") {
                removeBubbleOverlay()
                updateNotification()
            })
            addView(row2)
        }

        // Live Vision / Screen Insight Pop-Up Card
        val maxCardWidth = (dm.widthPixels * 0.84f).toInt().coerceAtLeast((240 * density).toInt())
        val titleTv = TextView(this).apply {
            text = "JARVIS VISION"
            setTextColor("#00E5FF".toColorInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.12f
        }
        val bodyTv = TextView(this).apply {
            text = ""
            setTextColor("#F1F5F9".toColorInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setLineSpacing(2f * density, 1.05f)
        }
        val scrollWrap = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (6 * density).toInt()
            }
            addView(bodyTv)
        }
        // Cap scroll height so pop-up never hogs the whole screen
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 18 * density
                setColor("#F207101E".toColorInt())
                setStroke((1.3f * density).toInt(), "#AA00E5FF".toColorInt())
            }
            elevation = 16 * density
            val pad = (12 * density).toInt()
            setPadding(pad, pad, pad, pad)

            val header = LinearLayout(this@JarvisOverlayService).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            header.addView(
                titleTv,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
            header.addView(makePopupActionButton("×", "#1E293B", "#F1F5F9") {
                hideInsightCard()
            })
            addView(header)

            addView(
                scrollWrap,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (190 * density).toInt().coerceAtMost((dm.heightPixels * 0.28f).toInt())
                )
            )

            val footer = LinearLayout(this@JarvisOverlayService).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, (8 * density).toInt(), 0, 0)
            }
            footer.addView(makePopupActionButton("Speak", "#00E5FF", "#04101A") {
                val txt = insightBodyView?.text?.toString().orEmpty()
                if (txt.isNotBlank()) onSpeakPopupRequested?.invoke(txt)
            })
            footer.addView(makeSpacer(6, density))
            footer.addView(makePopupActionButton("Copy", "#1E293B", "#E2E8F0") {
                val txt = insightBodyView?.text?.toString().orEmpty()
                if (txt.isNotBlank()) {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("JARVIS Insight", txt))
                    Toast.makeText(this@JarvisOverlayService, "Copied", Toast.LENGTH_SHORT).show()
                }
            })
            footer.addView(makeSpacer(6, density))
            footer.addView(makePopupActionButton("Rescan", "#0E4A5C", "#E0F7FA") {
                triggerSeeScreenCleanly()
            })
            addView(footer)
        }

        topRow.addView(bubbleFrame, LinearLayout.LayoutParams(bubblePx, bubblePx))
        topRow.addView(makeSpacer(8, density))
        topRow.addView(
            panel,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        container.addView(topRow)
        container.addView(makeSpacer(8, density))
        container.addView(
            card,
            LinearLayout.LayoutParams(maxCardWidth, LinearLayout.LayoutParams.WRAP_CONTENT)
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (14 * density).toInt()
            y = (dm.heightPixels * 0.24f).toInt()
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        var lastTapMs = 0L

        bubbleFrame.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) moved = true
                    if (moved) {
                        params.x = (initialX + dx).coerceIn(0, (dm.widthPixels - bubblePx).coerceAtLeast(0))
                        params.y = (initialY + dy).coerceIn((40 * density).toInt(), (dm.heightPixels - bubblePx * 2).coerceAtLeast(40))
                        runCatching { windowManager?.updateViewLayout(container, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapMs < 320L) {
                            lastTapMs = 0L
                            collapseMenu()
                            startActivity(summonIntent(this@JarvisOverlayService, openVoice = true))
                        } else {
                            lastTapMs = now
                            toggleMenu()
                        }
                    } else if (!menuExpanded && card.visibility != View.VISIBLE) {
                        val midpoint = dm.widthPixels / 2
                        params.x = if (params.x + bubblePx / 2 < midpoint) {
                            (12 * density).toInt()
                        } else {
                            (dm.widthPixels - bubblePx - (12 * density).toInt()).coerceAtLeast(0)
                        }
                        runCatching { windowManager?.updateViewLayout(container, params) }
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager?.addView(container, params)
            rootContainer = container
            menuPanel = panel
            insightCard = card
            insightTitleView = titleTv
            insightBodyView = bodyTv
            layoutParams = params
            bubbleVisible = true
            _isOverlayVisible.value = true
            _latestInsight.value?.let { showInsightInternal(it.title, it.body) }
        }.onFailure {
            bubbleVisible = false
            _isOverlayVisible.value = false
        }
    }

    private fun triggerSeeScreenCleanly() {
        val container = rootContainer
        val callback = onSeeScreenRequested
        if (callback == null) {
            showInsightInternal("SCREEN VISION", "Open JARVIS once to connect AI vision, then tap See Screen again.")
            return
        }
        val beforeTs = _latestInsight.value?.timestampMs ?: 0L
        // Temporarily hide overlay so Accessibility screenshot reads the app underneath
        container?.visibility = View.INVISIBLE
        mainHandler.postDelayed({
            callback.invoke()
            mainHandler.postDelayed({
                container?.visibility = View.VISIBLE
                val afterTs = _latestInsight.value?.timestampMs ?: 0L
                if (afterTs <= beforeTs) {
                    showInsightInternal("SCREEN VISION", "Analyzing screen… / Inaangalia skrini…")
                }
            }, 350L)
        }, 160L)
    }

    private fun showInsightInternal(title: String, body: String) {
        val card = insightCard ?: return
        val params = layoutParams ?: return
        val container = rootContainer ?: return
        val dm = resources.displayMetrics
        insightTitleView?.text = title
        insightBodyView?.text = body
        card.visibility = View.VISIBLE
        if (params.x > dm.widthPixels * 0.2f) {
            params.x = (12 * dm.density).toInt()
        }
        runCatching { windowManager?.updateViewLayout(container, params) }
    }

    private fun hideInsightCard() {
        insightCard?.visibility = View.GONE
        val container = rootContainer ?: return
        val params = layoutParams ?: return
        runCatching { windowManager?.updateViewLayout(container, params) }
    }

    private fun toggleMenu() {
        val panel = menuPanel ?: return
        val params = layoutParams ?: return
        val container = rootContainer ?: return
        menuExpanded = !menuExpanded
        panel.visibility = if (menuExpanded) View.VISIBLE else View.GONE
        if (menuExpanded) {
            val dm = resources.displayMetrics
            if (params.x > dm.widthPixels / 2) {
                params.x = (12 * dm.density).toInt()
            }
        }
        runCatching { windowManager?.updateViewLayout(container, params) }
    }

    private fun collapseMenu() {
        if (!menuExpanded) return
        menuExpanded = false
        menuPanel?.visibility = View.GONE
        val container = rootContainer ?: return
        val params = layoutParams ?: return
        runCatching { windowManager?.updateViewLayout(container, params) }
    }

    private fun makePopupActionButton(
        label: String,
        bgHex: String,
        textHex: String,
        onClick: () -> Unit
    ): TextView {
        val density = resources.displayMetrics.density
        return TextView(this).apply {
            text = label
            setTextColor(textHex.toColorInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minHeight = (36 * density).toInt()
            setPadding((11 * density).toInt(), (7 * density).toInt(), (11 * density).toInt(), (7 * density).toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 11 * density
                setColor(bgHex.toColorInt())
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeSpacer(dp: Int, density: Float): View = View(this).apply {
        val px = (dp * density).toInt()
        layoutParams = LinearLayout.LayoutParams(px, px)
    }

    private fun removeBubbleOverlay() {
        val view = rootContainer
        rootContainer = null
        menuPanel = null
        insightCard = null
        insightTitleView = null
        insightBodyView = null
        layoutParams = null
        bubbleVisible = false
        menuExpanded = false
        _isOverlayVisible.value = false
        if (view != null) {
            runCatching { windowManager?.removeView(view) }
        }
    }

    private fun stopAndCleanup() {
        removeBubbleOverlay()
        _isRunning.value = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        removeBubbleOverlay()
        _isRunning.value = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "jarvis_background_core"
        private const val NOTIFICATION_ID = 7001
        private const val ACTION_STOP = "com.privateagent.private_agent.action.STOP_OVERLAY"
        private const val ACTION_TOGGLE_BUBBLE = "com.privateagent.private_agent.action.TOGGLE_BUBBLE"
        private const val ACTION_HIDE_BUBBLE = "com.privateagent.private_agent.action.HIDE_BUBBLE"
        private const val ACTION_SHOW_INSIGHT = "com.privateagent.private_agent.action.SHOW_INSIGHT"
        private const val ACTION_SEE_SCREEN = "com.privateagent.private_agent.action.SEE_SCREEN"
        private const val EXTRA_SHOW_BUBBLE = "extra_show_bubble"
        private const val EXTRA_INSIGHT_TITLE = "extra_insight_title"
        private const val EXTRA_INSIGHT_BODY = "extra_insight_body"
        const val EXTRA_SUMMON_VOICE = "com.privateagent.private_agent.EXTRA_SUMMON_VOICE"
        const val EXTRA_OPEN_CAMERA_VISION = "com.privateagent.private_agent.EXTRA_OPEN_CAMERA_VISION"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _isOverlayVisible = MutableStateFlow(false)
        val isOverlayVisible: StateFlow<Boolean> = _isOverlayVisible.asStateFlow()

        private val _latestInsight = MutableStateFlow<OverlayInsight?>(null)
        val latestInsight: StateFlow<OverlayInsight?> = _latestInsight.asStateFlow()

        var onSeeScreenRequested: (() -> Unit)? = null
        var onSpeakPopupRequested: ((String) -> Unit)? = null

        fun start(context: Context, showBubble: Boolean = true) {
            val intent = Intent(context, JarvisOverlayService::class.java).apply {
                putExtra(EXTRA_SHOW_BUBBLE, showBubble)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun showInsightPopup(context: Context, title: String, body: String) {
            _latestInsight.value = OverlayInsight(title = title, body = body)
            val intent = Intent(context, JarvisOverlayService::class.java).apply {
                action = ACTION_SHOW_INSIGHT
                putExtra(EXTRA_INSIGHT_TITLE, title)
                putExtra(EXTRA_INSIGHT_BODY, body)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, JarvisOverlayService::class.java))
            _isRunning.value = false
            _isOverlayVisible.value = false
        }

        fun summonIntent(context: Context, openVoice: Boolean): Intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                putExtra(EXTRA_SUMMON_VOICE, openVoice)
            }

        fun cameraVisionIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                putExtra(EXTRA_OPEN_CAMERA_VISION, true)
            }
    }
}
