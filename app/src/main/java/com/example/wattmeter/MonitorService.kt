package com.example.wattmeter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat

class MonitorService : Service() {
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channelId = "wattmeter_live"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(channelId, "WattMeter Live", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
        val notif: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("WattMeter نشط")
            .setContentText("جاري مراقبة البطارية في الخلفية")
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setOngoing(true)
            .build()
        startForeground(7, notif)
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

class WattWidgetProvider : android.appwidget.AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            val views = RemoteViews(context.packageName, R.layout.widget_watt)
            manager.updateAppWidget(id, views)
        }
    }

    companion object {
        fun pushUpdate(context: Context, wattsText: String, metaText: String) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, WattWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_watt)
                views.setTextViewText(R.id.tvWidgetWatts, wattsText)
                views.setTextViewText(R.id.tvWidgetMeta, metaText)
                manager.updateAppWidget(id, views)
            }
        }
    }
}
