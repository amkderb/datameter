package com.ace.datameter

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.widget.RemoteViews
import org.json.JSONObject

class MeterWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, build(context))
        }
    }

    companion object {
        fun build(ctx: Context): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_datameter)
            val p = ctx.getSharedPreferences("datameter_snap", Context.MODE_PRIVATE)
            val light = p.getBoolean("light", false)
            if (light) {
                rv.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_light)
                rv.setTextColor(R.id.widget_mode, AndroidColor.parseColor("#8A5E00"))
                rv.setTextColor(R.id.widget_pct, AndroidColor.parseColor("#0B8A5F"))
                rv.setTextColor(R.id.widget_left, AndroidColor.parseColor("#0B1B33"))
                rv.setTextColor(R.id.widget_budget, AndroidColor.parseColor("#3D5570"))
                rv.setTextColor(R.id.widget_todayleft, AndroidColor.parseColor("#0B8A5F"))
            }
            rv.setTextViewText(R.id.widget_left, p.getString("left", "—") + " left")
            rv.setTextViewText(R.id.widget_budget, "Today " + p.getString("today", "—") + " · budget " + p.getString("budget", "—"))
            rv.setTextViewText(R.id.widget_todayleft, "Today " + p.getString("todayLeft", "—") + " left")
            rv.setProgressBar(R.id.widget_budgetbar, 100, p.getInt("budgetBar", 0), false)
            rv.setTextViewText(R.id.widget_pct, p.getString("pct", "—"))
            rv.setTextViewText(R.id.widget_mode, p.getString("mode", "LIVE") + " · synced " + p.getString("at", "—"))
            rv.setProgressBar(R.id.widget_bar, 100, p.getInt("bar", 0), false)
            val i = Intent(ctx, MainActivity::class.java)
            val pi = PendingIntent.getActivity(ctx, 1, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            rv.setOnClickPendingIntent(R.id.widget_root, pi)
            return rv
        }

        fun updateAll(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx)
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, MeterWidget::class.java))
                if (ids != null && ids.isNotEmpty()) {
                    val rv = build(ctx)
                    for (id in ids) mgr.updateAppWidget(id, rv)
                }
            } catch (_: Throwable) {
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("datameter", Context.MODE_PRIVATE)
        val raw = prefs.getString("state", null)
        var live = true
        if (raw != null) {
            try {
                live = JSONObject(raw).optBoolean("liveNotif", true)
            } catch (_: Throwable) {
            }
        }
        val action = intent?.action
        if (live && (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED)) {
            MeterService.start(context)
        }
        MeterWidget.updateAll(context)
        try {
            val a = MeterApp(context)
            Reminders.sync(context, a)
        } catch (_: Throwable) {
        }
    }
}
