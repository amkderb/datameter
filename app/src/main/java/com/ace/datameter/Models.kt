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

fun fmtDay(ms: Long): String = SimpleDateFormat("EEE d MMM", Locale.US).format(Date(ms))

fun fmtTime(ms: Long): String = SimpleDateFormat("HH:mm", Locale.US).format(Date(ms))

fun fmtDateTimeShort(ms: Long): String = SimpleDateFormat("d MMM HH:mm", Locale.US).format(Date(ms))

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

data class Forecast(
    val paceMbPerDay: Double,
    val projectedCycleMb: Double,
    val runOutAt: Long?,
    val daysToRunOut: Double,
    val early: Boolean
)

fun cycleDays(c: Cycle): Double = ((c.end - c.start).coerceAtLeast(86400000L)) / 86400000.0

fun forecast(usedMb: Double, totalMb: Double, c: Cycle, now: Long): Forecast {
    val cycDays = cycleDays(c)
    val elapsed = ((now - c.start) / 86400000.0).coerceIn(1.0, cycDays)
    val pace = if (usedMb > 0.0) usedMb / elapsed else 0.0
    val projected = pace * cycDays
    val left = totalMb - usedMb
    var runOut: Long? = null
    var dtr = 0.0
    var early = false
    if (pace > 0.001 && left > 0.0) {
        dtr = left / pace
        val t = now + (dtr * 86400000.0).toLong()
        if (t < c.end) {
            runOut = t
            early = t < c.end - 86400000L
        }
    }
    return Forecast(pace, projected, runOut, dtr, early)
}

fun daysBefore(end: Long, t: Long): Int = ceil((end - t) / 86400000.0).toInt().coerceAtLeast(0)

fun dailyMb(daily: Map<String, Pair<Long, Long>>, key: String, mode: Int): Double {
    val v = daily[key] ?: return 0.0
    val b = when (mode) {
        0 -> v.first
        1 -> v.second
        else -> v.first + v.second
    }
    return b / 1048576.0
}

fun cycleRank(usedMb: Double, quotaMb: Double, c: Cycle, now: Long): String {
    val total = quotaMb.coerceAtLeast(1.0)
    val span = (c.end - c.start).coerceAtLeast(86400000L).toDouble()
    val elapsed = ((now - c.start).toDouble() / span).coerceIn(0.02, 1.0)
    val ratio = (usedMb / total) / elapsed
    return when {
        ratio <= 0.75 -> "S"
        ratio <= 0.95 -> "A"
        ratio <= 1.10 -> "B"
        ratio <= 1.35 -> "C"
        else -> "D"
    }
}

fun rankLabel(rank: String): String = when (rank) {
    "S" -> "S · shadow pace, barely using data"
    "A" -> "A · steady, under the safe pace"
    "B" -> "B · on the edge of the budget"
    "C" -> "C · running hot, slow down"
    else -> "D · burning past the plan"
}
