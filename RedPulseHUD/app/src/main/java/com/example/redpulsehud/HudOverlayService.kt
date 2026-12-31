package com.example.redpulsehud

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.*
import android.os.*
import android.view.*
import android.widget.TextView
import androidx.core.app.NotificationCompat
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.concurrent.thread

class HudOverlayService : Service() {

    private lateinit var wm: WindowManager
    private var crosshairView: View? = null
    private var miniHudView: TextView? = null
    private var edgeDockView: TextView? = null
    private var huntFilterView: View? = null
    private var crosshairVisible = true
    private val handler = Handler(Looper.getMainLooper())

    private val telemetryRunnable = object : Runnable {
        override fun run() {
            updateTelemetry()
            handler.postDelayed(this, 3000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startForeground(101, buildNotification())
        attachOverlays()
        if (OverlayPrefs.miniHud(this)) handler.post(telemetryRunnable)
    }

    private fun buildNotification(): Notification {
        val channelId = "redpulse_hud_channel"
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(channelId, "RedPulse HUD", NotificationManager.IMPORTANCE_LOW)
        )
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("RedPulse HUD Active")
            .setContentText("Overlay running")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .build()
    }

    private fun attachOverlays() {
        val baseFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

        if (OverlayPrefs.huntFilter(this)) {
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                baseFlags,
                PixelFormat.TRANSLUCENT
            )
            huntFilterView = View(this).apply { setBackgroundColor(Color.argb(18, 255, 220, 120)) }
            wm.addView(huntFilterView, lp)
        }

        val size = OverlayPrefs.size(this)
        val crossLp = WindowManager.LayoutParams(
            size * 2,
            size * 2,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            baseFlags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            y = OverlayPrefs.offsetY(this@HudOverlayService)
        }
        crosshairView = CrosshairView(this, OverlayPrefs.shape(this), size)
        wm.addView(crosshairView, crossLp)

        if (OverlayPrefs.miniHud(this)) {
            val hudLp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                baseFlags,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = 24
                y = 24
            }
            miniHudView = TextView(this).apply {
                setBackgroundResource(R.drawable.bg_pill)
                setTextColor(Color.WHITE)
                textSize = 11f
                setPadding(18, 8, 18, 8)
                text = "BAT --°C | PING --ms"
            }
            wm.addView(miniHudView, hudLp)
        }

        if (OverlayPrefs.edgeDock(this)) {
            val dockLp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.END
                x = 0
            }
            edgeDockView = TextView(this).apply {
                setBackgroundResource(R.drawable.bg_pill)
                setTextColor(Color.parseColor("#5CE1E6"))
                textSize = 12f
                setPadding(14, 24, 14, 24)
                text = "HUD"
                setOnClickListener {
                    crosshairVisible = !crosshairVisible
                    crosshairView?.visibility = if (crosshairVisible) View.VISIBLE else View.GONE
                }
            }
            wm.addView(edgeDockView, dockLp)
        }
    }

    private fun updateTelemetry() {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val temp = (intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
        val pct = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1

        thread {
            val ping = measureTcpPing("1.1.1.1", 53, 800)
            handler.post {
                miniHudView?.text = "BAT ${pct}% ${temp}°C | PING ${ping}ms"
            }
        }
    }

    private fun measureTcpPing(host: String, port: Int, timeoutMs: Int): Long {
        val start = SystemClock.elapsedRealtime()
        return try {
            Socket().use { s ->
                s.connect(InetSocketAddress(host, port), timeoutMs)
            }
            SystemClock.elapsedRealtime() - start
        } catch (_: Exception) {
            -1L
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        listOfNotNull(crosshairView, miniHudView, edgeDockView, huntFilterView).forEach {
            runCatching { wm.removeView(it) }
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private class CrosshairView(ctx: Context, private val shape: Int, private val size: Int) : View(ctx) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00FF88")
            strokeWidth = 3.5f
            style = Paint.Style.STROKE
        }

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val r = size * 0.65f
            when (shape) {
                1 -> {
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, 5f, paint)
                }
                2 -> {
                    canvas.drawCircle(cx, cy, r, paint)
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, 2.5f, paint)
                }
                else -> {
                    canvas.drawLine(cx - r, cy, cx - 5f, cy, paint)
                    canvas.drawLine(cx + 5f, cy, cx + r, cy, paint)
                    canvas.drawLine(cx, cy - r, cx, cy - 5f, paint)
                    canvas.drawLine(cx, cy + 5f, cx, cy + r, paint)
                }
            }
        }
    }
}
