package com.privateagent.private_agent.services

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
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
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.privateagent.private_agent.MainActivity
import com.privateagent.private_agent.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

class JarvisOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var rootContainer: LinearLayout? = null
    private var menuPanel: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var bubbleVisible = false
    private var menuExpanded = false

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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps JARVIS ready in the background with quick pop-up controls."
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openPending = PendingIntent.getActivity(
            this,
            100,
            summonIntent(this, openVoice = false),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val voicePending = PendingIntent.getActivity(
            this,
            101,
            summonIntent(this, openVoice = true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val toggleBubblePending = PendingIntent.getService(
            this,
            102,
            Intent(this, JarvisOverlayService::class.java).apply { action = ACTION_TOGGLE_BUBBLE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPending = PendingIntent.getService(
            this,
            103,
            Intent(this, JarvisOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = when {
            bubbleVisible -> "Floating bubble active • Tap to summon JARVIS"
            Settings.canDrawOverlays(this) -> "Running in background • Bubble hidden"
            else -> "Running in background • Enable Display Over Apps for bubble"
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
            .addAction(0, "Speak", voicePending)
            .addAction(0, if (bubbleVisible) "Hide Bubble" else "Show Bubble", toggleBubblePending)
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
        val bubblePx = (58 * density).toInt()
        val ringPadPx = (4 * density).toInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        // Floating Arc Reactor Bubble
        val bubbleFrame = FrameLayout(this).apply {
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E6060D1A"))
                setStroke((2 * density).toInt(), Color.parseColor("#CC00E5FF"))
            }
            background = bg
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
                setColor(Color.parseColor("#EB0A1222"))
                setStroke((1.2f * density).toInt(), Color.parseColor("#8800E5FF"))
            }
            elevation = 14 * density
            val hPad = (12 * density).toInt()
            val vPad = (10 * density).toInt()
            setPadding(hPad, vPad, hPad, vPad)

            addView(TextView(this@JarvisOverlayService).apply {
                text = "J.A.R.V.I.S."
                setTextColor(Color.parseColor("#00E5FF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.14f
            })

            val btnRow = LinearLayout(this@JarvisOverlayService).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, (8 * density).toInt(), 0, 0)
            }

            btnRow.addView(makePopupActionButton("Speak", "#00E5FF", "#04101A") {
                collapseMenu()
                startActivity(summonIntent(this@JarvisOverlayService, openVoice = true))
            })
            btnRow.addView(makeSpacer(6, density))
            btnRow.addView(makePopupActionButton("Open", "#1E293B", "#F1F5F9") {
                collapseMenu()
                startActivity(summonIntent(this@JarvisOverlayService, openVoice = false))
            })
            btnRow.addView(makeSpacer(6, density))
            btnRow.addView(makePopupActionButton("Hide", "#2B1117", "#FDA4AF") {
                removeBubbleOverlay()
                updateNotification()
            })

            addView(btnRow)
        }

        container.addView(bubbleFrame, LinearLayout.LayoutParams(bubblePx, bubblePx))
        container.addView(makeSpacer(8, density))
        container.addView(
            panel,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (14 * density).toInt()
            y = (dm.heightPixels * 0.28f).toInt()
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
                    } else {
                        // Snap bubble to nearest screen edge when released
                        val midpoint = dm.widthPixels / 2
                        if (!menuExpanded) {
                            params.x = if (params.x + bubblePx / 2 < midpoint) {
                                (12 * density).toInt()
                            } else {
                                (dm.widthPixels - bubblePx - (12 * density).toInt()).coerceAtLeast(0)
                            }
                            runCatching { windowManager?.updateViewLayout(container, params) }
                        }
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
            layoutParams = params
            bubbleVisible = true
            _isOverlayVisible.value = true
        }.onFailure {
            bubbleVisible = false
            _isOverlayVisible.value = false
        }
    }

    private fun toggleMenu() {
        val panel = menuPanel ?: return
        val params = layoutParams ?: return
        val container = rootContainer ?: return
        menuExpanded = !menuExpanded
        panel.visibility = if (menuExpanded) View.VISIBLE else View.GONE
        if (menuExpanded) {
            // Pull left slightly if near right edge so expanded card stays onscreen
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
            setTextColor(Color.parseColor(textHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minHeight = (38 * density).toInt()
            setPadding((12 * density).toInt(), (8 * density).toInt(), (12 * density).toInt(), (8 * density).toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 12 * density
                setColor(Color.parseColor(bgHex))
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
        private const val EXTRA_SHOW_BUBBLE = "extra_show_bubble"
        const val EXTRA_SUMMON_VOICE = "com.privateagent.private_agent.EXTRA_SUMMON_VOICE"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _isOverlayVisible = MutableStateFlow(false)
        val isOverlayVisible: StateFlow<Boolean> = _isOverlayVisible.asStateFlow()

        fun start(context: Context, showBubble: Boolean = true) {
            val intent = Intent(context, JarvisOverlayService::class.java).apply {
                putExtra(EXTRA_SHOW_BUBBLE, showBubble)
            }
            ContextCompat.startForegroundService(context, intent)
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
    }
}
