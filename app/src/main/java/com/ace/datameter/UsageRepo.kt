package com.ace.datameter

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Process
import android.telephony.TelephonyManager
import java.util.Calendar

object UsageRepo {
    fun hasAccess(ctx: Context): Boolean {
        return try {
            val appOps = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
            if (mode == AppOpsManager.MODE_DEFAULT) {
                ctx.checkCallingOrSelfPermission("android.permission.PACKAGE_USAGE_STATS") == PackageManager.PERMISSION_GRANTED
            } else {
                mode == AppOpsManager.MODE_ALLOWED
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun readBuckets(stats: NetworkStats?): Map<Int, Long> {
        val out = HashMap<Int, Long>()
        if (stats == null) return out
        try {
            val b = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                try {
                    stats.getNextBucket(b)
                    val uid = b.uid
                    if (uid >= 0) out[uid] = (out[uid] ?: 0L) + b.rxBytes + b.txBytes
                } catch (_: Throwable) {
                    break
                }
            }
        } catch (_: Throwable) {
        }
        return out
    }

    private fun queryRaw(ctx: Context, type: Int, start: Long, end: Long): Map<Int, Long> {
        if (end <= start) return HashMap()
        val nsm = ctx.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager ?: return HashMap()
        val ids = ArrayList<String?>()
        ids.add(null)
        if (type == ConnectivityManager.TYPE_MOBILE) {
            try {
                val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                val sub = tm?.subscriberId
                if (!sub.isNullOrBlank()) ids.add(sub)
            } catch (_: Throwable) {
            }
        }
        for (id in ids) {
            try {
                val stats = nsm.querySummary(type, id, start, end)
                val res = readBuckets(stats)
                if (res.isNotEmpty()) return res
            } catch (_: Throwable) {
            }
        }
        return HashMap()
    }

    private fun labelFor(ctx: Context, uid: Int, pkg: String): String {
        val pm = ctx.packageManager
        val noUid = if (pkg.startsWith("android.uid.")) pkg.removePrefix("android.uid.") else pkg
        val base = noUid.substringBefore(':')
        when (base) {
            "networkstack" -> return "Network Stack"
            "shared" -> return "Google Play Services"
            "android" -> return "Android System"
            "com.android.phone" -> return "Phone Services"
        }
        for (cand in listOf(noUid, base)) {
            if (cand.isNotEmpty() && !cand.contains(':')) {
                try {
                    val ai = pm.getApplicationInfo(cand, 0)
                    val lbl = pm.getApplicationLabel(ai).toString()
                    if (lbl.isNotBlank()) return lbl
                } catch (_: Throwable) {
                }
            }
        }
        if (base.isNotEmpty()) return base.substringAfterLast('.').ifBlank { base }
        return when (uid) {
            0 -> "Kernel"
            1000 -> "Android System"
            1001 -> "Phone Services"
            1013 -> "Media Server"
            1073 -> "Network Stack"
            else -> "System $uid"
        }
    }

    fun perApp(ctx: Context, start: Long, end: Long, demo: Boolean): List<AppUse> {
        if (demo) {
            val now = System.currentTimeMillis()
            val r = DemoData.rangeBytes(start, end, now)
            return DemoData.appsFor(r.first, r.second)
        }
        val mob = queryRaw(ctx, ConnectivityManager.TYPE_MOBILE, start, end)
        val wifi = queryRaw(ctx, ConnectivityManager.TYPE_WIFI, start, end)
        val uids = HashSet<Int>()
        uids.addAll(mob.keys)
        uids.addAll(wifi.keys)
        val pm = ctx.packageManager
        val out = ArrayList<AppUse>()
        for (uid in uids) {
            val pkg = try { pm.getNameForUid(uid) ?: "" } catch (_: Throwable) { "" }
            val m = mob[uid] ?: 0L
            val w = wifi[uid] ?: 0L
            if (m + w > 0) out.add(AppUse(uid, pkg, labelFor(ctx, uid, pkg), m, w))
        }
        return out
    }

    fun perAppDaily(ctx: Context, uid: Int, shareM: Double, shareW: Double, start: Long, end: Long, demo: Boolean): List<Pair<Long, Long>> {
        val out = ArrayList<Pair<Long, Long>>()
        val keys = dayKeysBetween(start, end)
        if (demo) {
            for (k in keys) {
                val p = DemoData.dayBytes(k)
                out.add((p.first * shareM).toLong() to (p.second * shareW).toLong())
            }
            return out
        }
        val now = System.currentTimeMillis()
        for (k in keys) {
            val ds = parseDayStart(k)
            val de = minOf(ds + 86400000L, now)
            if (ds >= now) {
                out.add(0L to 0L)
                continue
            }
            val m = queryRaw(ctx, ConnectivityManager.TYPE_MOBILE, ds, de)[uid] ?: 0L
            val w = queryRaw(ctx, ConnectivityManager.TYPE_WIFI, ds, de)[uid] ?: 0L
            out.add(m to w)
        }
        return out
    }

    fun hourlyToday(ctx: Context, demo: Boolean): List<Pair<Long, Long>> {
        if (demo) return DemoData.hourlyToday()
        val out = ArrayList<Pair<Long, Long>>()
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val dayStart = cal.timeInMillis
        val now = System.currentTimeMillis()
        for (h in 0 until 24) {
            val s = dayStart + h * 3600000L
            val e = minOf(s + 3600000L, now)
            if (s >= now) {
                out.add(0L to 0L)
                continue
            }
            val m = queryRaw(ctx, ConnectivityManager.TYPE_MOBILE, s, e).values.sum()
            val w = queryRaw(ctx, ConnectivityManager.TYPE_WIFI, s, e).values.sum()
            out.add(m to w)
        }
        return out
    }

    fun dayTotals(ctx: Context, key: String, demo: Boolean): Pair<Long, Long> {
        val start = parseDayStart(key)
        val end = start + 86400000L
        val now = System.currentTimeMillis()
        if (start > now) return 0L to 0L
        if (demo) return DemoData.dayBytes(key)
        val e = minOf(end, now)
        val m = queryRaw(ctx, ConnectivityManager.TYPE_MOBILE, start, e).values.sum()
        val w = queryRaw(ctx, ConnectivityManager.TYPE_WIFI, start, e).values.sum()
        return m to w
    }
}
