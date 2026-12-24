package com.ace.datameter

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import kotlin.math.max

object Reminders {
    private const val REQ_DAILY = 7001
    private const val REQ_WEEKLY = 7002
    const val DAILY_NOTIF_ID = 700
    const val WEEKLY_NOTIF_ID = 701

    fun cleanTime(t: String): String {
        val parts = t.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 8
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return String.format(Locale.US, "%02d:%02d", h.coerceIn(0, 23), m.coerceIn(0, 59))
    }

    fun minutesOf(t: String): Int {
        val parts = cleanTime(t).split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 8
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return h * 60 + m
    }

    private fun dailyPi(ctx: Context): PendingIntent {
        val i = Intent(ctx, DailyReminderReceiver::class.java)
        return PendingIntent.getBroadcast(ctx, REQ_DAILY, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun weeklyPi(ctx: Context): PendingIntent {
        val i = Intent(ctx, WeeklyReportReceiver::class.java)
        return PendingIntent.getBroadcast(ctx, REQ_WEEKLY, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun scheduleDaily(ctx: Context, time: String) {
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val mins = minutesOf(time)
            val next = Calendar.getInstance()
            next.set(Calendar.HOUR_OF_DAY, mins / 60)
            next.set(Calendar.MINUTE, mins % 60)
            next.set(Calendar.SECOND, 0)
            next.set(Calendar.MILLISECOND, 0)
            if (next.timeInMillis <= System.currentTimeMillis()) next.add(Calendar.DAY_OF_MONTH, 1)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, dailyPi(ctx))
        } catch (_: Throwable) {
        }
    }

    fun cancelDaily(ctx: Context) {
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(dailyPi(ctx))
        } catch (_: Throwable) {
        }
    }

    fun scheduleWeekly(ctx: Context) {
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val next = Calendar.getInstance()
            next.set(Calendar.HOUR_OF_DAY, 18)
            next.set(Calendar.MINUTE, 0)
            next.set(Calendar.SECOND, 0)
            next.set(Calendar.MILLISECOND, 0)
            var guard = 0
            while ((next.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY || next.timeInMillis <= System.currentTimeMillis()) && guard < 8) {
                next.add(Calendar.DAY_OF_MONTH, 1)
                guard++
            }
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, weeklyPi(ctx))
        } catch (_: Throwable) {
        }
    }

    fun cancelWeekly(ctx: Context) {
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(weeklyPi(ctx))
        } catch (_: Throwable) {
        }
    }

    fun sync(ctx: Context, app: MeterApp) {
        if (app.dailyReminder) scheduleDaily(ctx, app.dailyTime) else cancelDaily(ctx)
        if (app.weeklyReport) scheduleWeekly(ctx) else cancelWeekly(ctx)
    }

    fun postDailyNow(ctx: Context, app: MeterApp) {
        val now = System.currentTimeMillis()
        val c = app.cycle(now)
        val total = app.totalQuotaMb(now).toDouble()
        val left = max(0.0, total - app.usedMobileMb())
        val budget = left / daysLeftInCycle(c.end, now)
        val todayMb = app.todayMobile / 1048576.0
        val leftToday = max(0.0, budget - todayMb)
        val body = "Today " + fmtMb(todayMb) + " of your " + fmtMb(budget) + " budget used, " + fmtMb(leftToday) + " left today. " + fmtMb(left) + " left this cycle."
        Notifier.alert(ctx, "Data Meter: daily budget", body, DAILY_NOTIF_ID)
    }

    fun postWeeklyNow(ctx: Context, app: MeterApp, topName: String) {
        val now = System.currentTimeMillis()
        var m = 0.0
        var w = 0.0
        for (i in 0 until 7) {
            val k = dayKey(now - i * 86400000L)
            m += dailyMb(app.daily, k, 0)
            w += dailyMb(app.daily, k, 1)
        }
        val body = "Last 7 days: " + fmtMb(m) + " mobile · " + fmtMb(w) + " wi-fi · " + fmtMb((m + w) / 7.0) + " a day. Top app: " + topName + "."
        Notifier.alert(ctx, "Data Meter: weekly report", body, WEEKLY_NOTIF_ID)
    }
}

class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val ctx = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val a = MeterApp(ctx)
                if (a.dailyReminder) {
                    try {
                        a.refreshNow()
                    } catch (_: Throwable) {
                    }
                    Reminders.postDailyNow(ctx, a)
                    Reminders.scheduleDaily(ctx, a.dailyTime)
                }
            } catch (_: Throwable) {
            } finally {
                try {
                    pending.finish()
                } catch (_: Throwable) {
                }
            }
        }
    }
}

class WeeklyReportReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val ctx = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val a = MeterApp(ctx)
                if (a.weeklyReport) {
                    try {
                        a.refreshNow()
                    } catch (_: Throwable) {
                    }
                    val now = System.currentTimeMillis()
                    val start = parseDayStart(dayKey(now - 6L * 86400000L))
                    val list = try {
                        UsageRepo.perApp(ctx, start, now, a.demo)
                    } catch (_: Throwable) {
                        emptyList()
                    }
                    val top = list.maxByOrNull { it.mobile + it.wifi }?.name ?: "-"
                    Reminders.postWeeklyNow(ctx, a, top)
                    Reminders.scheduleWeekly(ctx)
                }
            } catch (_: Throwable) {
            } finally {
                try {
                    pending.finish()
                } catch (_: Throwable) {
                }
            }
        }
    }
}
