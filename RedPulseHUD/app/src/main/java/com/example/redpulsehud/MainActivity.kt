package com.example.redpulsehud

import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.switchmaterial.SwitchMaterial

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val spShape = findViewById<Spinner>(R.id.spShape)
        val sbSize = findViewById<SeekBar>(R.id.sbSize)
        val sbOffsetY = findViewById<SeekBar>(R.id.sbOffsetY)
        val tvSize = findViewById<TextView>(R.id.tvSize)
        val tvOffset = findViewById<TextView>(R.id.tvOffset)
        val swMiniHud = findViewById<SwitchMaterial>(R.id.swMiniHud)
        val swEdgeDock = findViewById<SwitchMaterial>(R.id.swEdgeDock)
        val swHuntFilter = findViewById<SwitchMaterial>(R.id.swHuntFilter)
        val swBlockNotif = findViewById<SwitchMaterial>(R.id.swBlockNotif)
        val swLockBrightness = findViewById<SwitchMaterial>(R.id.swLockBrightness)

        spShape.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            listOf(
                "Plus (+)",
                "Dot (•)",
                "Circle (○)",
                "T-Shape (⊤)",
                "Brackets ([ ])",
                "Diamond (◇)"
            )
        )

        spShape.setSelection(OverlayPrefs.shape(this))
        sbSize.progress = OverlayPrefs.size(this)
        sbOffsetY.progress = OverlayPrefs.offsetY(this) + 100
        swMiniHud.isChecked = OverlayPrefs.miniHud(this)
        swEdgeDock.isChecked = OverlayPrefs.edgeDock(this)
        swHuntFilter.isChecked = OverlayPrefs.huntFilter(this)
        swBlockNotif.isChecked = OverlayPrefs.blockNotif(this)
        swLockBrightness.isChecked = OverlayPrefs.lockBrightness(this)

        tvSize.text = "Size: ${sbSize.progress}"
        tvOffset.text = "Offset Y: ${sbOffsetY.progress - 100}"

        sbSize.setOnSeekBarChangeListener(simpleSeek { tvSize.text = "Size: $it" })
        sbOffsetY.setOnSeekBarChangeListener(simpleSeek { tvOffset.text = "Offset Y: ${it - 100}" })

        findViewById<Button>(R.id.btnDndPerm).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        }

        findViewById<Button>(R.id.btnStart).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                return@setOnClickListener
            }

            if (swBlockNotif.isChecked) {
                val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                if (!nm.isNotificationPolicyAccessGranted) {
                    Toast.makeText(this, "Grant DND permission to block notifications", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                    return@setOnClickListener
                }
            }

            OverlayPrefs.save(
                this,
                spShape.selectedItemPosition,
                sbSize.progress.coerceAtLeast(14),
                sbOffsetY.progress - 100,
                swMiniHud.isChecked,
                swEdgeDock.isChecked,
                swHuntFilter.isChecked,
                swBlockNotif.isChecked,
                swLockBrightness.isChecked
            )
            startForegroundService(Intent(this, HudOverlayService::class.java))
        }

        findViewById<Button>(R.id.btnStop).setOnClickListener {
            stopService(Intent(this, HudOverlayService::class.java))
        }

        findViewById<Button>(R.id.btnVpnSettings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_VPN_SETTINGS))
        }
    }

    private fun simpleSeek(onChange: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) = onChange(progress)
        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
        override fun onStopTrackingTouch(seekBar: SeekBar?) {}
    }
}
