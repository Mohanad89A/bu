package com.example.redpulsehud

import android.content.Context

object OverlayPrefs {
    private const val PREF = "redpulse_prefs"

    fun save(ctx: Context, shape: Int, size: Int, offsetY: Int, miniHud: Boolean, edgeDock: Boolean, huntFilter: Boolean, lockBrightness: Boolean) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putInt("shape", shape)
            .putInt("size", size)
            .putInt("offsetY", offsetY)
            .putBoolean("miniHud", miniHud)
            .putBoolean("edgeDock", edgeDock)
            .putBoolean("huntFilter", huntFilter)
            .putBoolean("lockBrightness", lockBrightness)
            .apply()
    }

    fun shape(ctx: Context) = prefs(ctx).getInt("shape", 0)
    fun size(ctx: Context) = prefs(ctx).getInt("size", 36).coerceAtLeast(14)
    fun offsetY(ctx: Context) = prefs(ctx).getInt("offsetY", 0)
    fun miniHud(ctx: Context) = prefs(ctx).getBoolean("miniHud", true)
    fun edgeDock(ctx: Context) = prefs(ctx).getBoolean("edgeDock", true)
    fun huntFilter(ctx: Context) = prefs(ctx).getBoolean("huntFilter", false)
    fun lockBrightness(ctx: Context) = prefs(ctx).getBoolean("lockBrightness", false)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
}
