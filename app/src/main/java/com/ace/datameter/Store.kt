package com.ace.datameter

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max

class MeterApp(ctx: Context) {
    val appCtx: Context = ctx.applicationContext
    private val prefs: SharedPreferences = appCtx.getSharedPreferences("datameter", Context.MODE_PRIVATE)

    var quotaMb by mutableStateOf(750)
    var renewDay by mutableStateOf(10)
    var liveNotif by mutableStateOf(true)
    var demo by mutableStateOf(false)
    var bundles by mutableStateOf<List<Bundle>>(emptyList())
    var daily by mutableStateOf<Map<String, Pair<Long, Long>>>(emptyMap())
    var alertsFired by mutableStateOf<Set<String>>(emptySet())
    var appLimits by mutableStateOf<Map<String, Int>>(emptyMap())
    var mobileBytes by mutableStateOf(0L)
    var wifiBytes by mutableStateOf(0L)
    var todayMobile by mutableStateOf(0L)
    var todayWifi by mutableStateOf(0L)
    var apps by mutableStateOf<List<AppUse>>(emptyList())
    var refreshedAt by mutableStateOf(0L)
    var refreshing by mutableStateOf(false)
    var lastError by mutableStateOf("")
    var exportMsg by mutableStateOf("")
    var eggsFound by mutableStateOf<Map<String, Long>>(emptyMap())
    var lightTheme by mutableStateOf(false)
    var lowData by mutableStateOf(false)
    var autoLowData by mutableStateOf(false)
    var dailyReminder by mutableStateOf(false)
    var dailyTime by mutableStateOf("08:00")
    var weeklyReport by mutableStateOf(false)
    var rev by mutableStateOf(0)

    init {
        load()
        C.light = lightTheme
    }

    private fun load() {
        val raw = prefs.getString("state", null) ?: return
        try {
            applyJson(JSONObject(raw))
        } catch (_: Throwable) {
        }
    }

    private fun applyJson(o: JSONObject) {
        quotaMb = o.optInt("quotaMb", 750)
        renewDay = o.optInt("renewDay", 10)
        liveNotif = o.optBoolean("liveNotif", true)
        demo = o.optBoolean("demo", false)
        val b = ArrayList<Bundle>()
        val ba = o.optJSONArray("bundles") ?: JSONArray()
        for (i in 0 until ba.length()) {
            val x = ba.getJSONObject(i)
            b.add(Bundle(x.optLong("id"), x.optInt("mb"), x.optInt("cost"), x.optLong("addedAt"), x.optLong("expiresAt"), x.optString("cycleKey")))
        }
        bundles = b
        val d = HashMap<String, Pair<Long, Long>>()
        val da = o.optJSONArray("daily") ?: JSONArray()
        for (i in 0 until da.length()) {
            val x = da.getJSONObject(i)
            d[x.optString("d")] = x.optLong("m") to x.optLong("w")
        }
        daily = d
        val af = HashSet<String>()
        val aa = o.optJSONArray("alerts") ?: JSONArray()
        for (i in 0 until aa.length()) af.add(aa.optString(i))
        alertsFired = af
        val al = HashMap<String, Int>()
        val lo = o.optJSONObject("appLimits")
        if (lo != null) {
            val it = lo.keys()
            while (it.hasNext()) {
                val k = it.next()
                val v = lo.optInt(k, 0)
                if (v > 0) al[k] = v
            }
        }
        appLimits = al
        val eg = HashMap<String, Long>()
        val eo = o.optJSONObject("eggs")
        if (eo != null) {
            val it2 = eo.keys()
            while (it2.hasNext()) {
                val k = it2.next()
                eg[k] = eo.optLong(k, 0L)
            }
        }
        eggsFound = eg
        lightTheme = o.optBoolean("lightTheme", false)
        lowData = o.optBoolean("lowData", false)
        autoLowData = o.optBoolean("autoLowData", false)
        dailyReminder = o.optBoolean("dailyReminder", false)
        dailyTime = Reminders.cleanTime(o.optString("dailyTime", "08:00"))
        weeklyReport = o.optBoolean("weeklyReport", false)
        C.light = lightTheme
    }

    fun stateJson(): JSONObject {
        val o = JSONObject()
        o.put("quotaMb", quotaMb)
        o.put("renewDay", renewDay)
        o.put("liveNotif", liveNotif)
        o.put("demo", demo)
        val ba = JSONArray()
        for (b in bundles) ba.put(JSONObject().put("id", b.id).put("mb", b.mb).put("cost", b.cost).put("addedAt", b.addedAt).put("expiresAt", b.expiresAt).put("cycleKey", b.cycleKey))
        o.put("bundles", ba)
        val da = JSONArray()
        for ((k, v) in daily) da.put(JSONObject().put("d", k).put("m", v.first).put("w", v.second))
        o.put("daily", da)
        val aa = JSONArray()
        for (a in alertsFired) aa.put(a)
        o.put("alerts", aa)
        val lo = JSONObject()
        for ((k, v) in appLimits) lo.put(k, v)
        o.put("appLimits", lo)
        val eo = JSONObject()
        for ((k, v) in eggsFound) eo.put(k, v)
        o.put("eggs", eo)
        o.put("lightTheme", lightTheme)
        o.put("lowData", lowData)
        o.put("autoLowData", autoLowData)
        o.put("dailyReminder", dailyReminder)
        o.put("dailyTime", dailyTime)
        o.put("weeklyReport", weeklyReport)
        return o
    }

    fun save() {
        prefs.edit().putString("state", stateJson().toString()).apply()
    }

    fun bump() {
        save()
        rev += 1
    }

    fun importBackup(raw: String): Boolean {
        return try {
            applyJson(JSONObject(raw.trim()))
            save()
            try {
                Reminders.sync(appCtx, this)
            } catch (_: Throwable) {
            }
            rev += 1
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun updateAutoLowData(v: Boolean) {
        autoLowData = v
        bump()
    }

    fun updateDailyReminder(v: Boolean) {
        dailyReminder = v
        bump()
        Reminders.sync(appCtx, this)
    }

    fun updateDailyTime(t: String) {
        dailyTime = Reminders.cleanTime(t)
        bump()
        Reminders.sync(appCtx, this)
    }

    fun updateWeeklyReport(v: Boolean) {
        weeklyReport = v
        bump()
        Reminders.sync(appCtx, this)
    }

    fun cycle(now: Long = System.currentTimeMillis()): Cycle = cycleFor(now, renewDay)

    fun activeBundles(now: Long = System.currentTimeMillis()): List<Bundle> {
        val c = cycle(now)
        return bundles.filter { it.cycleKey == c.key && (it.expiresAt == 0L || it.expiresAt > now) }
    }

    fun bundleMb(now: Long = System.currentTimeMillis()): Int = activeBundles(now).sumOf { it.mb }

    fun bundleLeftMb(now: Long = System.currentTimeMillis()): Int {
        val total = bundleMb(now)
        if (total <= 0) return 0
        val over = (usedMobileMb() - quotaMb).coerceAtLeast(0.0)
        return (total - over).coerceAtLeast(0.0).toInt()
    }

    fun totalQuotaMb(now: Long = System.currentTimeMillis()): Int = quotaMb + bundleMb(now)

    fun usedMobileMb(): Double = mobileBytes / 1048576.0
    fun usedWifiMb(): Double = wifiBytes / 1048576.0

    fun pctUsed(now: Long = System.currentTimeMillis()): Float {
        val t = totalQuotaMb(now)
        if (t <= 0) return 0f
        return (usedMobileMb() / t).toFloat()
    }

    fun addBundle(mb: Int, cost: Int, hours: Int = 0) {
        val now = System.currentTimeMillis()
        val c = cycle(now)
        val exp = if (hours > 0) now + hours * 3600000L else c.end
        bundles = bundles + Bundle(now + bundles.size, mb, cost, now, exp, c.key)
        bump()
    }

    fun removeBundle(id: Long) {
        bundles = bundles.filter { it.id != id }
        bump()
    }

    fun setAppLimit(pkg: String, mb: Int) {
        if (pkg.isEmpty() || mb <= 0) return
        appLimits = appLimits + (pkg to mb.coerceIn(1, 1000000))
        bump()
    }

    fun removeAppLimit(pkg: String) {
        appLimits = appLimits - pkg
        bump()
    }

    fun toggleDemo(v: Boolean) {
        demo = v
        if (v) seedDemoHistory()
        save()
        rev += 1
    }

    private fun seedDemoHistory() {
        val now = System.currentTimeMillis()
        val dm = HashMap(daily)
        for (i in 0 until 190) {
            val k = dayKey(now - i * 86400000L)
            if (!dm.containsKey(k)) dm[k] = DemoData.dayBytes(k)
        }
        daily = dm
    }

    fun savePlan(quota: Int, renew: Int) {
        quotaMb = quota.coerceIn(1, 1000000)
        renewDay = renew.coerceIn(1, 31)
        bump()
    }

    fun toggleLight(v: Boolean) {
        lightTheme = v
        C.light = v
        bump()
        val now = System.currentTimeMillis()
        pushSnapshot(now, cycle(now))
        MeterWidget.updateAll(appCtx)
    }

    fun toggleLowData(v: Boolean) {
        lowData = v
        bump()
    }

    fun toggleLiveNotif(v: Boolean) {
        liveNotif = v
        bump()
        if (v) {
            MeterService.start(appCtx)
        } else {
            MeterService.stop(appCtx)
            Notifier.cancelLive(appCtx)
        }
    }

    private data class Snap(
        val mobile: Long,
        val wifi: Long,
        val todayM: Long,
        val todayW: Long,
        val apps: List<AppUse>,
        val daily: Map<String, Pair<Long, Long>>,
        val error: String
    )

    private fun compute(now: Long, c: Cycle): Snap {
        val dm = HashMap(daily)
        val today = dayKey(now)
        val keys = dayKeysBetween(c.start, now)
        val access = demo || UsageRepo.hasAccess(appCtx)
        if (!access) return Snap(0L, 0L, 0L, 0L, emptyList(), dm, "Usage access is off")
        val appsList = UsageRepo.perApp(appCtx, c.start, now, demo)
        val m = appsList.sumOf { it.mobile }
        val w = appsList.sumOf { it.wifi }
        val todayPair = UsageRepo.dayTotals(appCtx, today, demo)
        dm[today] = todayPair
        for (k in keys) {
            if (k != today && !dm.containsKey(k)) {
                val p = UsageRepo.dayTotals(appCtx, k, demo)
                if (p.first > 0 || p.second > 0) dm[k] = p
            }
        }
        val cutoff = dayKey(now - 200L * 86400000L)
        val pruned = dm.filter { it.key >= cutoff }
        return Snap(m, w, todayPair.first, todayPair.second, appsList, pruned, "")
    }

    suspend fun refreshNow() {
        if (refreshing) return
        refreshing = true
        try {
            val now = System.currentTimeMillis()
            val c = cycle(now)
            val s = withContext(Dispatchers.IO) { compute(now, c) }
            mobileBytes = s.mobile
            wifiBytes = s.wifi
            todayMobile = s.todayM
            todayWifi = s.todayW
            apps = s.apps
            daily = s.daily
            refreshedAt = now
            lastError = s.error
            if (s.error.isEmpty()) checkAlerts(now, c)
            pushSnapshot(now, c)
            save()
            rev += 1
            Notifier.push(appCtx, this)
            MeterWidget.updateAll(appCtx)
        } catch (e: Throwable) {
            lastError = e.message ?: "Could not read usage"
        } finally {
            refreshing = false
        }
    }

    private fun checkAlerts(now: Long, c: Cycle) {
        val total = totalQuotaMb(now).toDouble()
        if (total <= 0) return
        val used = usedMobileMb()
        val pct = used / total * 100.0
        val fired = HashSet(alertsFired.filter { it.startsWith(c.key) })
        var changed = fired.size != alertsFired.size
        for (t in listOf(50, 80, 90)) {
            val key = c.key + "_" + t
            if (pct >= t && !fired.contains(key)) {
                fired.add(key)
                changed = true
                Notifier.alert(appCtx, "Data Meter: $t% used", fmtMb(used) + " of " + fmtMb(total) + " used. " + fmtMb(max(0.0, total - used)) + " left this cycle.", 100 + t)
            }
        }
        if (pct >= 100 && !fired.contains(c.key + "_100")) {
            fired.add(c.key + "_100")
            changed = true
            Notifier.alert(appCtx, "Data Meter: quota finished", "You used all " + fmtMb(total) + " of this cycle's data. Add a bundle or switch to Wi-Fi.", 200)
        }
        if (pct >= 90.0 && autoLowData && !lowData) {
            val autoKey = c.key + "_auto90"
            if (!fired.contains(autoKey)) {
                fired.add(autoKey)
                changed = true
                lowData = true
                Notifier.alert(appCtx, "Data Meter: low-data mode on", "You passed 90% of your data. Low-data mode turned on automatically to keep mobile data for messages only.", 250)
            }
        }
        val left = max(0.0, total - used)
        val budget = left / daysLeftInCycle(c.end, now)
        val todayMb = todayMobile / 1048576.0
        val paceKey = c.key + "p" + dayKey(now)
        if (budget >= 0 && todayMb > max(5.0, budget * 1.25) && !fired.contains(paceKey)) {
            fired.add(paceKey)
            changed = true
            Notifier.alert(appCtx, "Burning data fast", "Today: " + fmtMb(todayMb) + " vs your " + fmtMb(budget) + " daily budget. Slow down or add a bundle.", 300)
        }
        if (used < total) {
            val f = forecast(used, total, c, now)
            val ro = f.runOutAt
            val roKey = c.key + "_runout"
            if (ro != null && f.early && !fired.contains(roKey)) {
                fired.add(roKey)
                changed = true
                Notifier.alert(appCtx, "Data Meter: running out early", "At this pace you'll finish your " + fmtMb(total) + " around " + fmtDay(ro) + ", " + daysBefore(c.end, ro) + " days before renewal. Keep under " + fmtMb(budget) + " a day to make it last.", 400)
            }
        }
        for (b in activeBundles(now)) {
            if (b.expiresAt > 0L) {
                val rem = b.expiresAt - now
                val bKey = c.key + "_bexp_" + b.id
                if (rem in 1..(6L * 3600000L) && !fired.contains(bKey)) {
                    fired.add(bKey)
                    changed = true
                    val leftTxt = if (rem >= 3600000L) (rem / 3600000L).toString() + "h" else (rem / 60000L).coerceAtLeast(1L).toString() + " min"
                    Notifier.alert(appCtx, "Data Meter: bundle ending soon", b.mb.toString() + " MB bundle ends in " + leftTxt + ". It drops off your quota when it expires.", 600 + (b.id % 50).toInt())
                }
            }
        }
        val bundleLefts = bundleLeftList(used, quotaMb.toDouble(), activeBundles(now))
        for (pair in bundleLefts) {
            val b = pair.first
            val bLeft = pair.second
            if (used > quotaMb.toDouble() && bLeft <= b.mb * 0.5) {
                val halfKey = c.key + "_bhalf_" + b.id
                val nearKey = c.key + "_bnear_" + b.id
                val doneKey = c.key + "_bdone_" + b.id
                if (bLeft <= 0.5 && !fired.contains(doneKey)) {
                    fired.add(doneKey)
                    changed = true
                    Notifier.alert(appCtx, "Data Meter: bundle used up", b.mb.toString() + " MB bundle is fully used. Add another or switch to Wi-Fi.", 760 + (b.id % 20).toInt())
                } else if (bLeft <= b.mb * 0.2 && !fired.contains(nearKey) && !fired.contains(doneKey)) {
                    fired.add(nearKey)
                    changed = true
                    val pctLeft = ((bLeft * 100.0) / b.mb.coerceAtLeast(1)).toInt()
                    Notifier.alert(appCtx, "Data Meter: bundle almost gone", b.mb.toString() + " MB bundle has " + fmtMb(bLeft) + " left (" + pctLeft + "%). Add another or switch to Wi-Fi.", 740 + (b.id % 20).toInt())
                } else if (bLeft > 0.5 && !fired.contains(halfKey) && !fired.contains(nearKey) && !fired.contains(doneKey)) {
                    fired.add(halfKey)
                    changed = true
                    Notifier.alert(appCtx, "Data Meter: bundle half used", b.mb.toString() + " MB bundle has " + fmtMb(bLeft) + " left, under half.", 720 + (b.id % 20).toInt())
                }
            }
        }
        for ((pkg, lim) in appLimits) {
            val au = apps.firstOrNull { it.pkg == pkg } ?: continue
            val appMb = au.mobile / 1048576.0
            val aKey = c.key + "_app_" + pkg
            if (lim > 0 && appMb >= lim && !fired.contains(aKey)) {
                fired.add(aKey)
                changed = true
                Notifier.alert(appCtx, "Data Meter: " + au.name + " hit " + lim + " MB", au.name + " used " + fmtMb(appMb) + " of mobile data this cycle, past the " + lim + " MB limit you set for it.", 500 + (pkg.hashCode() and 0xff))
            }
        }
        if (changed) alertsFired = fired
    }

    private fun pushSnapshot(now: Long, c: Cycle) {
        val total = totalQuotaMb(now).toDouble()
        val used = usedMobileMb()
        val left = max(0.0, total - used)
        val pct = if (total > 0) (used / total * 100.0).toInt() else 0
        val budget = left / daysLeftInCycle(c.end, now)
        val todayMbNow = todayMobile / 1048576.0
        val todayLeft = max(0.0, budget - todayMbNow)
        val budgetBar = if (budget > 0.0) ((todayMbNow / budget) * 100.0).toInt().coerceIn(0, 100) else 0
        appCtx.getSharedPreferences("datameter_snap", Context.MODE_PRIVATE).edit()
            .putString("left", fmtMb(left))
            .putString("budget", fmtMb(budget))
            .putString("today", fmtMb(todayMbNow))
            .putString("todayLeft", fmtMb(todayLeft))
            .putInt("budgetBar", budgetBar)
            .putString("pct", "$pct%")
            .putInt("bar", pct.coerceIn(0, 100))
            .putString("cycle", cycleLabel(c))
            .putString("mode", if (demo) "DEMO" else "LIVE")
            .putString("at", fmtTime(now))
            .putBoolean("light", lightTheme)
            .apply()
        MeterTile.refresh(appCtx)
    }
}
