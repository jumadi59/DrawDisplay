package com.lib.drawdisplay.virtual

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.app.NotificationCompat
import com.lib.drawdisplay.core.DrawDisplayManager
import kotlin.math.abs

class VirtualScreenOverlayService : Service() {

    private val windowManager by lazy {
        getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }
    private var layoutParams: WindowManager.LayoutParams? = null


    private var overlayView: VirtualScreenView? = null

    private var startX = 0
    private var startY = 0
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var isDragging = false

    private var viewWidth: Float? = null
    private var viewHeight: Float? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            startForeground(
                NOTIFICATION_ID,
                buildNotification(),
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, buildNotification())
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        viewWidth = intent?.getIntExtra("width", 0)?.toFloat()
        viewHeight = intent?.getIntExtra("height", 0)?.toFloat()
        when (intent?.action) {
            ACTION_START -> showOverlay()
            ACTION_STOP -> stopOverlay()
            else -> showOverlay()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        stopOverlay()
        super.onDestroy()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showOverlay() {
        if (overlayView != null) return

        val metrics = DisplayMetrics().also { windowManager.defaultDisplay.getMetrics(it) }

        //val view = FrameLayout(baseContext)
        val view = VirtualScreenView(this)

        DrawDisplayManager.displayHelper = view

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val flags =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN


        viewWidth = if (viewWidth == 0f) 220f else viewWidth
        viewHeight = if (viewHeight == 0f ) 120f else viewHeight


        val w = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, viewWidth?:220f, metrics).toInt()
        val h = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, viewHeight?:120f, metrics).toInt()
        val params = WindowManager.LayoutParams(
            w, h,
            type,
            flags,
            PixelFormat.TRANSLUCENT
        )

        params.gravity = Gravity.TOP or Gravity.START
        params.x = 40
        params.y = 200

        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    isDragging = false
                    startX = params.x
                    startY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartX).toInt()
                    val dy = (event.rawY - touchStartY).toInt()

                    // threshold biar click tidak ketukar drag
                    if (!isDragging && (abs(dx) > 8 || abs(dy) > 8)) isDragging = true

                    params.x = startX + dx
                    params.y = startY + dy
                    windowManager.updateViewLayout(view, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    // kalau tidak drag, anggap klik
                    if (!isDragging) {
                        // contoh: buka activity
//                        val i = Intent(this, /*YourActivity*/ Class.forName("com.yourapp.MainActivity"))
//                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
//                        startActivity(i)
                    }
                    true
                }
                else -> false
            }
        }

        overlayView = view
        layoutParams = params
        windowManager.addView(view, params)
    }

    private fun stopOverlay() {
        DrawDisplayManager.displayHelper = null
        overlayView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        overlayView = null
        layoutParams = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    private fun buildNotification(): Notification {
        val channelId = ensureNotificationChannel()
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle(NOTIFICATION_TITLE)
            .setContentText(NOTIFICATION_TEXT)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()
    }

    private fun ensureNotificationChannel(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return NOTIFICATION_CHANNEL_ID
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            NOTIFICATION_CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)
        return NOTIFICATION_CHANNEL_ID
    }

    private fun overlayType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    companion object {
        const val ACTION_START = "com.lib.drawdisplay.virtual.action.START_OVERLAY"
        const val ACTION_STOP = "com.lib.drawdisplay.virtual.action.STOP_OVERLAY"

        private const val NOTIFICATION_CHANNEL_ID = "drawdisplay_virtual_screen"
        private const val NOTIFICATION_CHANNEL_NAME = "Virtual Screen"
        private const val NOTIFICATION_TITLE = "Virtual Screen"
        private const val NOTIFICATION_TEXT = "Overlay aktif"
        private const val NOTIFICATION_ID = 4011

        fun start(context: Context, widthDp: Int? = null, heightDp: Int? = null) {
            val intent = Intent(context, VirtualScreenOverlayService::class.java).apply {
                action = ACTION_START
            }
            if (widthDp != null && heightDp != null) {
                if (widthDp <= 0 || heightDp <= 0) return

                intent.putExtra("width", widthDp)
                intent.putExtra("height", heightDp)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            DrawDisplayManager.displayHelper = null
            val intent = Intent(context, VirtualScreenOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
