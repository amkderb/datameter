package com.ace.datameter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object Notifier {
    const val LIVE_ID = 1
    const val CH_LIVE = "meter_live"
    const val CH_ALERTS = "meter_alerts"

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CH_LIVE) == null) {
            val ch = NotificationChannel(CH_LIVE, "Live data meter", NotificationManager.IMPORTANCE_LOW)
            ch.description = "Ongoing notification showing data left and today's budget"
            ch.setShowBadge(false)
            nm.createNotificationChannel(ch)
        }
        if (nm.getNotificationChannel(CH_ALERTS) == null) {
            val ch = NotificationChannel(CH_ALERTS, "Data alerts", NotificationManager.IMPORTANCE_DEFAULT)
            ch.description = "Warnings at 50%, 80%, 90% and near the limit"
            nm.createNotificationChannel(ch)
        }
    }

    private fun openIntent(ctx: Context): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun live(ctx: Context, app: MeterApp): Notification {
        ensureChannels(ctx)
        val now = System.currentTimeMillis()
        val c = app.cycle(now)
        val total = app.totalQuotaMb(now)
        val used = app.usedMobileMb()
        val left = maxOf(0.0, total - used)
        val pct = if (total > 0) (used / total * 100.0).toInt() else 0
        val budget = left / daysLeftInCycle(c.end, now)
        val sub = if (app.demo) "DEMO · " else ""
        return Notification.Builder(ctx, CH_LIVE)
            .setSmallIcon(R.drawable.ic_stat_data)
            .setContentTitle("Data Meter · " + (100 - pct).coerceAtLeast(0) + "% left")
            .setContentText(sub + fmtMb(left) + " left · Today " + fmtMb(budget))
            .setProgress(100, pct.coerceIn(0, 100), false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent(ctx))
            .build()
    }

    fun alert(ctx: Context, title: String, text: String, id: Int) {
        try {
            ensureChannels(ctx)
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val n = Notification.Builder(ctx, CH_ALERTS)
                .setSmallIcon(R.drawable.ic_stat_data)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(openIntent(ctx))
                .build()
            nm.notify(id, n)
        } catch (_: Throwable) {
        }
    }

    fun push(ctx: Context, app: MeterApp) {
        try {
            ensureChannels(ctx)
            if (app.liveNotif) {
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(LIVE_ID, live(ctx, app))
            }
        } catch (_: Throwable) {
        }
    }

    fun cancelLive(ctx: Context) {
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(LIVE_ID)
        } catch (_: Throwable) {
        }
    }
}
