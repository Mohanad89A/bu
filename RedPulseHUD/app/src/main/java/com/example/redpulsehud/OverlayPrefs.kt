package com.example.redpulsehud

import android.content.Context

object OverlayPrefs {
    private const val PREF = "redpulse_prefs"
    const val SHAPE_COUNT = 6

    fun save(
        ctx: Context,
        shape: Int,
        size: Int,
        offsetY: Int,
        miniHud: Boolean,
        edgeDock: Boolean,
        huntFilter: Boolean,
        blockNotif: Boolean,
        lockBrightness: Boolean
    ) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putInt("shape", shape.coerceIn(0, SHAPE_COUNT - 1))
            .putInt("size", size)
            .putInt("offsetY", offsetY)
            .putBoolean("miniHud", miniHud)
            .putBoolean("edgeDock", edgeDock)
            .putBoolean("huntFilter", huntFilter)
            .putBoolean("blockNotif", blockNotif)
            .putBoolean("lockBrightness", lockBrightness)
            .apply()
    }

    fun setShape(ctx: Context, shape: Int) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putInt("shape", ((shape % SHAPE_COUNT) + SHAPE_COUNT) % SHAPE_COUNT)
            .apply()
    }

    fun shape(ctx: Context) = prefs(ctx).getInt("shape", 0).coerceIn(0, SHAPE_COUNT - 1)
    fun size(ctx: Context) = prefs(ctx).getInt("size", 36).coerceAtLeast(14)
    fun offsetY(ctx: Context) = prefs(ctx).getInt("offsetY", 0)
    fun miniHud(ctx: Context) = prefs(ctx).getBoolean("miniHud", true)
    fun edgeDock(ctx: Context) = prefs(ctx).getBoolean("edgeDock", true)
    fun huntFilter(ctx: Context) = prefs(ctx).getBoolean("huntFilter", false)
    fun blockNotif(ctx: Context) = prefs(ctx).getBoolean("blockNotif", true)
    fun lockBrightness(ctx: Context) = prefs(ctx).getBoolean("lockBrightness", false)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
}
