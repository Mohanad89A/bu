package com.example.wattmeter

import android.content.Context
import java.io.File
import java.util.Locale

data class ReadingSample(
    val timestampMs: Long,
    val isCharging: Boolean,
    val voltageV: Float,
    val currentMa: Float,
    val watts: Float,
    val tempC: Float,
    val levelPct: Int,
    val chargeCounterMah: Int
)

class SessionTracker(private val label: String = "Default") {
    private val samples = mutableListOf<ReadingSample>()
    private var startMah: Int? = null
    private var lastAlertTempBucket: Int = -1

    fun reset() {
        samples.clear()
        startMah = null
        lastAlertTempBucket = -1
    }

    fun record(sample: ReadingSample) {
        if (startMah == null && sample.chargeCounterMah > 0) {
            startMah = sample.chargeCounterMah
        }
        samples.add(sample)
    }

    fun peakWatts(chargingOnly: Boolean? = null): Float =
        samples.asSequence()
            .filter { chargingOnly == null || it.isCharging == chargingOnly }
            .maxOfOrNull { it.watts } ?: 0f

    fun avgWatts(chargingOnly: Boolean? = null): Float {
        val list = samples.filter { chargingOnly == null || it.isCharging == chargingOnly }
        if (list.isEmpty()) return 0f
        return list.map { it.watts }.average().toFloat()
    }

    fun speedLabel(): String {
        val w = avgWatts(chargingOnly = true)
        return when {
            w <= 0.5f -> "متوقف"
            w < 10f -> "بطيء"
            w < 25f -> "قياسي"
            w < 60f -> "سريع"
            else -> "فائق"
        }
    }

    fun shouldAlertThermal(tempC: Float, thresholdC: Float = 42f): Boolean {
        if (tempC < thresholdC) return false
        val bucket = (tempC / 2f).toInt()
        if (bucket == lastAlertTempBucket) return false
        lastAlertTempBucket = bucket
        return true
    }

    fun exportCsv(context: Context): File {
        val dir = File(context.getExternalFilesDir(null), "exports").apply { mkdirs() }
        val file = File(dir, "wattmeter_${System.currentTimeMillis()}.csv")
        val sb = StringBuilder()
        sb.appendLine("timestamp_ms,label,charging,voltage_v,current_ma,watts,temp_c,level_pct,mah")
        for (s in samples) {
            sb.appendLine(
                String.format(
                    Locale.US,
                    "%d,%s,%b,%.2f,%.1f,%.2f,%.1f,%d,%d",
                    s.timestampMs, label, s.isCharging, s.voltageV, s.currentMa,
                    s.watts, s.tempC, s.levelPct, s.chargeCounterMah
                )
            )
        }
        file.writeText(sb.toString())
        return file
    }
}
