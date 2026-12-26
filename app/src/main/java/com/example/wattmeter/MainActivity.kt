package com.example.wattmeter

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var tvPower: TextView
    private lateinit var tvDetails: TextView
    private lateinit var tvSession: TextView

    private var peakWatts = 0.0
    private var sampleSumWatts = 0.0
    private var sampleCount = 0

    private val pollRunnable = object : Runnable {
        override fun run() {
            updateTelemetry()
            handler.postDelayed(this, 1500L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvPower = findViewById(R.id.tvPower)
        tvDetails = findViewById(R.id.tvDetails)
        tvSession = findViewById(R.id.tvSession)
    }

    override fun onResume() {
        super.onResume()
        handler.post(pollRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(pollRunnable)
    }

    private fun updateTelemetry() {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val levelPercent = if (scale > 0 && level >= 0) (level * 100) / scale else -1

        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val tempC = (intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val health = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0

        val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val currentUa = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val chargeCounterUah = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)

        val volts = voltageMv / 1000.0
        val currentMa = abs(currentUa) / 1000.0
        val watts = volts * (abs(currentUa) / 1_000_000.0)

        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING
        if (isCharging && watts > 0.05) {
            if (watts > peakWatts) peakWatts = watts
            sampleSumWatts += watts
            sampleCount++
        }
        val avgWatts = if (sampleCount > 0) sampleSumWatts / sampleCount else 0.0

        val modeLabel = when {
            isCharging -> "يشحن (${pluggedName(plugged)})"
            status == BatteryManager.BATTERY_STATUS_FULL -> "مكتمل"
            else -> "تفريغ"
        }

        tvPower.text = String.format("%.2f W", watts)
        tvDetails.text = buildString {
            appendLine("الحالة: $modeLabel")
            appendLine("النسبة: $levelPercent%  |  الحرارة: ${String.format("%.1f", tempC)}°C")
            appendLine("الفولت: ${String.format("%.2f", volts)} V  |  التيار: ${String.format("%.0f", currentMa)} mA")
            appendLine("صحة البطارية: ${healthName(health)}")
            if (chargeCounterUah > 0) {
                append("السعة المقاسة الحالية: ${chargeCounterUah / 1000} mAh")
            }
        }
        tvSession.text = "ذروة الشحن: ${String.format("%.2f", peakWatts)} W  |  المتوسط: ${String.format("%.2f", avgWatts)} W"
    }

    private fun pluggedName(plugged: Int): String = when (plugged) {
        BatteryManager.BATTERY_PLUGGED_AC -> "شاحن حائط AC"
        BatteryManager.BATTERY_PLUGGED_USB -> "USB"
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> "لاسلكي"
        else -> "غير متصل"
    }

    private fun healthName(health: Int): String = when (health) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "جيدة"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "حرارة زائدة"
        BatteryManager.BATTERY_HEALTH_COLD -> "برودة زائدة"
        BatteryManager.BATTERY_HEALTH_DEAD -> "تالفة"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "فولت زائد"
        else -> "غير معروفة"
    }
}
