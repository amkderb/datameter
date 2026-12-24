package com.ace.datameter

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object DemoData {
    private data class W(val name: String, val pkg: String, val uid: Int, val wm: Double, val ww: Double)

    private val apps = listOf(
        W("YouTube", "com.google.android.youtube", 10101, 0.42, 0.30),
        W("Chrome", "com.android.chrome", 10102, 0.18, 0.22),
        W("WhatsApp", "com.whatsapp", 10103, 0.12, 0.10),
        W("Instagram", "com.instagram.android", 10104, 0.10, 0.12),
        W("TikTok", "com.zhiliaoapp.musically", 10105, 0.08, 0.16),
        W("Telegram", "org.telegram.messenger", 10106, 0.04, 0.04),
        W("Play Store", "com.android.vending", 10107, 0.03, 0.03),
        W("Maps", "com.google.android.apps.maps", 10108, 0.01, 0.01),
        W("Android System", "android", 1000, 0.02, 0.02)
    )

    fun dayMobileMb(key: String): Double {
        val h = key.hashCode() and 0x7fffffff
        val base = 16.0 + (h % 19)
        return base + if (isWeekend(key)) 6.0 else 0.0
    }

    fun dayWifiMb(key: String): Double {
        val h = (key.hashCode() * 31) and 0x7fffffff
        return 80.0 + (h % 140)
    }

    private fun isWeekend(key: String): Boolean {
        return try {
            val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(key) ?: return false
            val cal = Calendar.getInstance()
            cal.time = d
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            dow == Calendar.FRIDAY || dow == Calendar.SATURDAY
        } catch (_: Throwable) {
            false
        }
    }

    fun dayBytes(key: String): Pair<Long, Long> =
        (dayMobileMb(key) * 1048576.0).toLong() to (dayWifiMb(key) * 1048576.0).toLong()

    fun rangeBytes(start: Long, end: Long, now: Long): Pair<Long, Long> {
        var m = 0L
        var w = 0L
        for (k in dayKeysBetween(start, minOf(end, now + 60000L))) {
            val p = dayBytes(k)
            m += p.first
            w += p.second
        }
        return m to w
    }

    fun hourlyToday(): List<Pair<Long, Long>> {
        val today = dayKey(System.currentTimeMillis())
        val tot = dayBytes(today)
        val weights = doubleArrayOf(0.4, 0.2, 0.1, 0.1, 0.1, 0.2, 0.5, 0.8, 1.0, 1.2, 1.4, 1.5, 1.8, 1.6, 1.7, 2.0, 2.2, 2.6, 3.0, 3.4, 3.2, 2.8, 2.0, 1.2)
        val sum = weights.sum()
        val hourNow = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val out = ArrayList<Pair<Long, Long>>()
        for (h in 0 until 24) {
            if (h > hourNow) {
                out.add(0L to 0L)
                continue
            }
            out.add((tot.first * weights[h] / sum).toLong() to (tot.second * weights[h] / sum).toLong())
        }
        return out
    }

    fun appsFor(mobile: Long, wifi: Long): List<AppUse> = apps.map {
        AppUse(it.uid, it.pkg, it.name, (mobile * it.wm).toLong(), (wifi * it.ww).toLong())
    }
}
