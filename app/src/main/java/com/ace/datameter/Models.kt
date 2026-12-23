package com.ace.datameter

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

data class AppUse(val uid: Int, val pkg: String, val name: String, val mobile: Long, val wifi: Long) {
    fun bytes(mode: Int): Long = when (mode) {
        0 -> mobile
        1 -> wifi
        else -> mobile + wifi
    }
}

data class Bundle(val id: Long, val mb: Int, val cost: Int, val addedAt: Long, val expiresAt: Long, val cycleKey: String)

data class Cycle(val start: Long, val end: Long, val key: String)

fun dayKey(ms: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ms))

fun fmtMb(mb: Double): String {
    if (mb <= 0.0) return "0 MB"
    return if (mb >= 1024.0) String.format(Locale.US, "%.2f GB", mb / 1024.0) else String.format(Locale.US, "%.0f MB", mb)
}

fun fmtBytes(b: Long): String = fmtMb(b / 1048576.0)

fun fmtDateShort(ms: Long): String = SimpleDateFormat("d MMM", Locale.US).format(Date(ms))

fun cycleFor(now: Long, renewDay: Int): Cycle {
    val d = renewDay.coerceIn(1, 28)
    val cal = Calendar.getInstance()
    cal.timeInMillis = now
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    val start = Calendar.getInstance()
    start.set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), d, 0, 0, 0)
    start.set(Calendar.MILLISECOND, 0)
    if (cal.timeInMillis < start.timeInMillis) start.add(Calendar.MONTH, -1)
    val end = start.clone() as Calendar
    end.add(Calendar.MONTH, 1)
    return Cycle(start.timeInMillis, end.timeInMillis, dayKey(start.timeInMillis))
}

fun prevCycle(c: Cycle, renewDay: Int): Cycle = cycleFor(c.start - 3600000L, renewDay)

fun daysLeftInCycle(end: Long, now: Long): Int {
    val ms = end - now
    if (ms <= 0) return 1
    return ceil(ms / 86400000.0).toInt().coerceAtLeast(1)
}

fun cycleLabel(c: Cycle): String = fmtDateShort(c.start) + " → " + fmtDateShort(c.end - 60000L)

fun dayKeysBetween(start: Long, end: Long): List<String> {
    val out = ArrayList<String>()
    val cal = Calendar.getInstance()
    cal.timeInMillis = start
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    var guard = 0
    while (cal.timeInMillis < end && guard < 400) {
        out.add(dayKey(cal.timeInMillis))
        cal.add(Calendar.DAY_OF_MONTH, 1)
        guard++
    }
    return out
}

fun parseDayStart(key: String): Long {
    return try {
        val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(key) ?: Date()
        d.time
    } catch (_: Throwable) {
        System.currentTimeMillis()
    }
}

fun cycleBytes(daily: Map<String, Pair<Long, Long>>, c: Cycle): Pair<Long, Long> {
    var m = 0L
    var w = 0L
    val a = dayKey(c.start)
    val b = dayKey(c.end)
    for ((k, v) in daily) {
        if (k >= a && k < b) {
            m += v.first
            w += v.second
        }
    }
    return m to w
}

fun modeName(mode: Int): String = when (mode) {
    0 -> "MOBILE"
    1 -> "WI-FI"
    else -> "BOTH"
}
