package com.example.wattmeter

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val tracker = SessionTracker("ChargerTest")
    private var previousBrightness: Int = -1
    private val tempThresholdC: Float = 42f
    private var alerted80: Boolean = false

    private lateinit var heroCard: LinearLayout
    private lateinit var tvStatusBadge: TextView
    private lateinit var tvWatts: TextView
    private lateinit var tvPeakAvg: TextView
    private lateinit var tvVoltage: TextView
    private lateinit var tvCurrent: TextView
    private lateinit var tvTemp: TextView
    private lateinit var tvLevelMah: TextView
    private lateinit var tvLog: TextView

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            updateFromBatteryIntent(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        heroCard = findViewById(R.id.heroCard)
        tvStatusBadge = findViewById(R.id.tvStatusBadge)
        tvWatts = findViewById(R.id.tvWatts)
        tvPeakAvg = findViewById(R.id.tvPeakAvg)
        tvVoltage = findViewById(R.id.tvVoltage)
        tvCurrent = findViewById(R.id.tvCurrent)
        tvTemp = findViewById(R.id.tvTemp)
        tvLevelMah = findViewById(R.id.tvLevelMah)
        tvLog = findViewById(R.id.tvLog)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }

        findViewById<Button>(R.id.btnBoost).setOnClickListener { applyBoostCharge() }
        findViewById<Button>(R.id.btnRestore).setOnClickListener { restoreBrightness() }
        findViewById<Button>(R.id.btnReset).setOnClickListener {
            tracker.reset()
            alerted80 = false
            tvLog.text = "السجل: تم تصفير الجلسة"
        }
        findViewById<Button>(R.id.btnService).setOnClickListener {
            val svc = Intent(this, MonitorService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc)
            else startService(svc)
            Toast.makeText(this, "تم تشغيل الإشعار المستمر", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnExport).setOnClickListener {
            val file = tracker.exportCsv(this)
            tvLog.text = "تم الحفظ: ${file.name}"
            Toast.makeText(this, "تم تصدير CSV", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnBatterySettings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
        }
    }

    override fun onResume() {
        super.onResume()
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(batteryReceiver)
    }

    private fun applyBoostCharge() {
        if (!Settings.System.canWrite(this)) {
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
            Toast.makeText(this, "فعّل إذن تعديل السطوع ثم اضغط Boost", Toast.LENGTH_LONG).show()
            return
        }
        if (previousBrightness < 0) {
            previousBrightness = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        }
        Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 5)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        tvLog.text = "Boost مفعّل: خفض السطوع"
    }

    private fun restoreBrightness() {
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Settings.System.canWrite(this) && previousBrightness >= 0) {
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, previousBrightness)
            previousBrightness = -1
            tvLog.text = "تمت استعادة السطوع السابق"
        }
    }

    private fun updateFromBatteryIntent(intent: Intent) {
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val voltageV = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) / 1000f
        val tempC = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val pct = if (scale > 0) (level * 100) / scale else level

        val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val currentUa = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val currentMa = kotlin.math.abs(currentUa) / 1000f
        val mah = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) / 1000
        val watts = voltageV * (currentMa / 1000f)

        val sample = ReadingSample(
            timestampMs = System.currentTimeMillis(),
            isCharging = isCharging,
            voltageV = voltageV,
            currentMa = currentMa,
            watts = watts,
            tempC = tempC,
            levelPct = pct,
            chargeCounterMah = mah
        )
        tracker.record(sample)

        val sourceLabel = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Battery"
        }

        heroCard.setBackgroundColor(
            when {
                tempC >= tempThresholdC -> Color.parseColor("#3B1418")
                tempC >= 40f -> Color.parseColor("#332610")
                else -> Color.parseColor("#131B24")
            }
        )

        val statusText = if (isCharging) "شحن ($sourceLabel) • ${tracker.speedLabel()}" else "تفريغ ($sourceLabel)"
        tvStatusBadge.text = statusText
        tvWatts.text = String.format(Locale.US, "%.2f W", watts)
        tvPeakAvg.text = String.format(
            Locale.US,
            "Peak: %.2f W | Avg: %.2f W",
            tracker.peakWatts(isCharging),
            tracker.avgWatts(isCharging)
        )
        tvVoltage.text = String.format(Locale.US, "V: %.2f V", voltageV)
        tvCurrent.text = String.format(Locale.US, "mA: %.0f mA", currentMa)
        tvTemp.text = String.format(Locale.US, "Temp: %.1f°C", tempC)
        tvLevelMah.text = String.format(Locale.US, "Pct: %d%% | %d mAh", pct, mah)

        if (tracker.shouldAlertThermal(tempC, tempThresholdC)) {
            tvLog.text = String.format(Locale.US, "تحذير حرارة: %.1f°C", tempC)
        }
        if (pct >= 80 && isCharging && !alerted80) {
            alerted80 = true
            Toast.makeText(this, "وصلت البطارية إلى 80%", Toast.LENGTH_LONG).show()
        }

        WattWidgetProvider.pushUpdate(this, String.format(Locale.US, "%.2f W", watts), "$statusText • $pct%")
    }
}
