package com.ace.datameter

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun AppLimitDialog(app: MeterApp, name: String, pkg: String, current: Int?, onClose: () -> Unit) {
    var text by remember { mutableStateOf((current ?: 100).toString()) }
    val scope = rememberCoroutineScope()
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxWidth().padding(18.dp).background(C.Card, RoundedCornerShape(18.dp)).border(1.dp, C.Gold, RoundedCornerShape(18.dp)).padding(16.dp)) {
            Text("ALERT FOR " + name.uppercase(), color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 16.sp, letterSpacing = 1.sp)
            Spacer(Modifier.height(6.dp))
            Text("Tell me when this app passes this many MB of mobile data in the cycle. One alert per cycle.", color = C.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            FieldLabel("LIMIT (MB)")
            PField(text, { text = it.filter { ch -> ch.isDigit() } }, "100", numeric = true)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PButton("SET", C.Emerald, C.Ink, Modifier.weight(1f)) {
                    val v = text.toIntOrNull()
                    if (v != null && v > 0 && pkg.isNotEmpty()) {
                        app.setAppLimit(pkg, v)
                        Eggs.fire(app, "limit_set")
                    }
                    onClose()
                    scope.launch { app.refreshNow() }
                }
                if (app.appLimits.containsKey(pkg)) {
                    PGhostButton("REMOVE", C.Danger, Modifier.weight(1f)) {
                        app.removeAppLimit(pkg)
                        Eggs.fire(app, "limit_remove")
                        onClose()
                        scope.launch { app.refreshNow() }
                    }
                }
                PGhostButton("CANCEL", C.Muted, Modifier.weight(1f)) { onClose() }
            }
        }
    }
}

@Composable
fun AppsScreen(app: MeterApp, mode: Int, onMode: (Int) -> Unit) {
    val rev = app.rev
    val scope = rememberCoroutineScope()
    val sorted = app.apps.sortedByDescending { it.bytes(mode) }
    val sum = sorted.sumOf { it.bytes(mode) }.coerceAtLeast(1L)
    var target by remember { mutableStateOf<AppUse?>(null) }
    var detail by remember { mutableStateOf<AppUse?>(null) }
    var weekApps by remember { mutableStateOf<List<AppUse>?>(null) }

    LaunchedEffect(app.demo, app.refreshedAt) {
        val now = System.currentTimeMillis()
        val start = parseDayStart(dayKey(now - 6L * 86400000L))
        weekApps = withContext(Dispatchers.IO) { UsageRepo.perApp(app.appCtx, start, now, app.demo) }
    }

    val open = detail
    if (open != null) {
        AppDetailScreen(app, open) { detail = null }
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("APPS", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = 1.5.sp)
        Text(when (mode) { 0 -> "Where your mobile data goes this cycle"; 1 -> "Where your wi-fi data goes this cycle"; else -> "Where all your data goes this cycle" }, color = C.Muted, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        SegTabs(mode, onMode)
        Spacer(Modifier.height(10.dp))
        if (sorted.isEmpty()) {
            DCard {
                Text("No usage recorded yet", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text("Once Android reports usage it shows here. Want a preview? Load sample numbers.", color = C.Muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                PButton("USE DEMO DATA", C.Gold, C.Ink, Modifier.fillMaxWidth()) {
                    app.toggleDemo(true)
                    scope.launch { app.refreshNow() }
                }
            }
        } else {
            val top = sorted.first()
            DCard(accent = C.Gold) {
                Text("BIGGEST: " + top.name.uppercase(), color = C.Gold, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(2.dp))
                Text(fmtMb(top.bytes(mode) / 1048576.0) + " · " + ((top.bytes(mode) * 100.0 / sum).roundToInt()) + (when (mode) { 0 -> "% of mobile"; 1 -> "% of wi-fi"; else -> "% of all data" }), color = C.Text, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Text("Tap any app for its detail screen with a per-day chart and last cycle's total.", color = C.Muted, fontSize = 11.sp)
            }
            val quotaPlan = app.quotaMb.toDouble()
            val cand = sorted.filter {
                app.appLimits[it.pkg] == null && quotaPlan > 0 && (it.mobile / 1048576.0) >= quotaPlan * 0.5
            }.maxByOrNull { it.mobile }
            if (cand != null) {
                val candMb = cand.mobile / 1048576.0
                val sharePct = ((candMb / quotaPlan) * 100.0).roundToInt()
                val suggested = ceil(candMb / 50.0).toInt().coerceAtLeast(1) * 50
                Spacer(Modifier.height(10.dp))
                DCard(accent = C.Orange) {
                    SectionTitle("LIMIT SUGGESTED", sharePct.toString() + "% of plan")
                    Text(cand.name + " used " + fmtMb(candMb) + " this cycle, " + sharePct + "% of your " + app.quotaMb + " MB plan. Cap its mobile data at " + suggested + " MB and get one alert when it passes.", color = C.Text, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    PButton("SET LIMIT · " + suggested + " MB", C.Emerald, C.Ink, Modifier.fillMaxWidth()) {
                        app.setAppLimit(cand.pkg, suggested)
                        Eggs.fire(app, "limit_suggest")
                        scope.launch { app.refreshNow() }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            DCard {
                SectionTitle("ALL APPS THIS CYCLE", if (sorted.isEmpty()) "" else modeName(mode))
                for (i in sorted.indices) {
                    val a = sorted[i]
                    val lim = app.appLimits[a.pkg]
                    val appMb = a.mobile / 1048576.0
                    val overLim = lim != null && appMb >= lim.toDouble()
                    val sub = if (lim != null) "alert at " + lim + " MB · " + (if (overLim) "over it" else fmtMb(appMb) + " so far") else a.pkg
                    BarRow(a.name, fmtMb(a.bytes(mode) / 1048576.0), a.bytes(mode).toFloat() / sum.toFloat(), C.AppColors[i % C.AppColors.size], sub, onClick = {
                        detail = a
                        Eggs.fire(app, "app_detail")
                    })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Text(
                            if (lim == null) "SET ALERT LIMIT" else "EDIT LIMIT · " + lim + " MB",
                            color = if (overLim) C.Danger else C.Gold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                                target = a
                            }.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Tap SET ALERT LIMIT on an app to get a notification when it passes that much mobile data in a cycle.", color = C.Muted, fontSize = 11.sp)
            }
            Spacer(Modifier.height(10.dp))
            DCard(modifier = Modifier.clickable { Eggs.fire(app, "week7_apps") }, accent = C.Cyan) {
                SectionTitle("LAST 7 DAYS", if (weekApps == null) "reading..." else "mobile + wi-fi")
                val wa = weekApps
                if (wa == null) {
                    Text("Reading the last 7 days...", color = C.Muted, fontSize = 12.sp)
                } else {
                    val sortedWeek = wa.sortedByDescending { it.mobile + it.wifi }.take(5)
                    val sumWeek = wa.sumOf { it.mobile + it.wifi }
                    if (sortedWeek.isEmpty() || sumWeek <= 0L) {
                        Text("No usage recorded in the last 7 days.", color = C.Muted, fontSize = 12.sp)
                    } else {
                        for (i in sortedWeek.indices) {
                            val a = sortedWeek[i]
                            val total = a.mobile + a.wifi
                            BarRow(a.name, fmtMb(total / 1048576.0), total.toFloat() / sumWeek.toFloat(), C.AppColors[i % C.AppColors.size], "mobile " + fmtMb(a.mobile / 1048576.0) + " · wi-fi " + fmtMb(a.wifi / 1048576.0))
                        }
                        Text("Top 5 apps over the last 7 days (mobile + wi-fi).", color = C.Muted, fontSize = 11.sp)
                    }
                }
            }
        }
    }

    val t = target
    if (t != null) {
        AppLimitDialog(app, t.name, t.pkg, app.appLimits[t.pkg]) { target = null }
    }
}

@Composable
fun AppDetailScreen(app: MeterApp, target: AppUse, onBack: () -> Unit) {
    val rev = app.rev
    val now = System.currentTimeMillis()
    val c = app.cycle(now)
    var chartMode by remember { mutableStateOf(0) }
    var range30 by remember(target.pkg) { mutableStateOf(false) }
    val keys = if (range30) dayKeysBetween(parseDayStart(dayKey(now - 29L * 86400000L)), now) else dayKeysBetween(c.start, now)
    var daily by remember(target.pkg) { mutableStateOf<List<Pair<Long, Long>>?>(null) }
    var lastCycle by remember(target.pkg) { mutableStateOf<Pair<Long, Long>?>(null) }
    var showLimit by remember { mutableStateOf(false) }
    val totM = app.apps.sumOf { it.mobile }.coerceAtLeast(1L)
    val totW = app.apps.sumOf { it.wifi }.coerceAtLeast(1L)

    LaunchedEffect(target.pkg, app.demo, range30) {
        val shareM = target.mobile.toDouble() / totM
        val shareW = target.wifi.toDouble() / totW
        val chartStart = if (range30) parseDayStart(dayKey(now - 29L * 86400000L)) else c.start
        val d = withContext(Dispatchers.IO) {
            UsageRepo.perAppDaily(app.appCtx, target.uid, shareM, shareW, chartStart, now, app.demo)
        }
        val lc = withContext(Dispatchers.IO) {
            val pc = prevCycle(c, app.renewDay)
            val list = UsageRepo.perApp(app.appCtx, pc.start, pc.end, app.demo)
            val hit = list.firstOrNull { it.pkg == target.pkg } ?: list.firstOrNull { it.uid == target.uid && target.pkg.isEmpty() }
            if (hit == null) 0L to 0L else hit.mobile to hit.wifi
        }
        daily = d
        lastCycle = lc
    }

    val dayVals = ArrayList<Float>()
    val dd = daily
    for (i in keys.indices) {
        val p = dd?.getOrNull(i)
        val b = if (p == null) 0L else when (chartMode) {
            0 -> p.first
            1 -> p.second
            else -> p.first + p.second
        }
        dayVals.add(b / 1048576.0f)
    }
    val peak = dayVals.maxOrNull() ?: 0f
    val avg = if (dayVals.isEmpty()) 0.0 else dayVals.sum().toDouble() / dayVals.size
    val lim = app.appLimits[target.pkg]
    val lc = lastCycle

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            PGhostButton("← BACK", C.Mint) { onBack() }
        }
        Spacer(Modifier.height(10.dp))
        Text("APP DETAIL", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = 1.5.sp)
        Text(target.name, color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(target.pkg, color = C.Dim, fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))

        DCard(accent = C.Gold) {
            SectionTitle("THIS CYCLE", cycleLabel(c))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox("MOBILE", fmtMb(target.mobile / 1048576.0), "this cycle", C.Mint, Modifier.weight(1f))
                StatBox("WI-FI", fmtMb(target.wifi / 1048576.0), "this cycle", C.Cyan, Modifier.weight(1f))
                StatBox("TOTAL", fmtMb((target.mobile + target.wifi) / 1048576.0), "mobile + wi-fi", C.Gold, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (lc == null) "LAST CYCLE: reading..."
                else "LAST CYCLE: " + fmtMb(lc.first / 1048576.0) + " mobile · " + fmtMb(lc.second / 1048576.0) + " wi-fi",
                color = C.Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(10.dp))

        DCard {
            SectionTitle((if (range30) "LAST 30 DAYS" else "THIS CYCLE") + " · DAILY " + modeName(chartMode) + " MB", "avg " + fmtMb(avg))
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                PChip("MOBILE", chartMode == 0) { chartMode = 0 }
                PChip("WI-FI", chartMode == 1) { chartMode = 1 }
                PChip("BOTH", chartMode == 2) { chartMode = 2 }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                PChip("THIS CYCLE", !range30) { range30 = false }
                PChip("30 DAYS", range30) { range30 = true; Eggs.fire(app, "app30") }
            }
            if (daily == null) {
                Text("Reading this app's days...", color = C.Muted, fontSize = 12.sp)
            } else {
                DailyChart(dayVals, true, when (chartMode) { 1 -> C.Cyan; 2 -> C.Gold; else -> C.Emerald }, Modifier.fillMaxWidth(), avgLine = avg.toFloat())
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(fmtDateShort(parseDayStart(keys.firstOrNull() ?: dayKey(now))), color = C.Dim, fontSize = 10.sp)
                    Text("peak " + fmtMb(peak.toDouble()), color = C.Muted, fontSize = 10.sp)
                    Text("today", color = C.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Text("Dashed line = daily average.", color = C.Muted, fontSize = 10.sp)
            }
        }
        Spacer(Modifier.height(10.dp))

        DCard(accent = C.Cyan) {
            SectionTitle("ALERT LIMIT")
            Text(
                if (lim == null) "No alert set for this app yet." else "Alert at " + lim + " MB of mobile data this cycle.",
                color = C.Text, fontSize = 13.sp
            )
            Spacer(Modifier.height(8.dp))
            PButton(if (lim == null) "SET ALERT LIMIT" else "EDIT LIMIT", C.Emerald, C.Ink, Modifier.fillMaxWidth()) { showLimit = true }
        }
    }

    if (showLimit) {
        AppLimitDialog(app, target.name, target.pkg, app.appLimits[target.pkg]) { showLimit = false }
    }
}

@Composable
fun HistoryScreen(app: MeterApp) {
    val rev = app.rev
    val ctx = LocalContext.current
    val now = System.currentTimeMillis()
    val c = app.cycle(now)
    var chartMode by remember { mutableStateOf(0) }
    var range30 by remember { mutableStateOf(false) }
    var weekApps by remember { mutableStateOf<List<AppUse>?>(null) }
    var hourly by remember { mutableStateOf<List<Pair<Long, Long>>?>(null) }
    val keys = dayKeysBetween(c.start, now)
    val chartKeys = if (range30) dayKeysBetween(parseDayStart(dayKey(now - 29L * 86400000L)), now) else keys
    val values = chartKeys.map { dailyMb(app.daily, it, chartMode).toFloat() }
    val maxDay = values.maxOrNull() ?: 0f
    val avgDay = if (values.isEmpty()) 0f else values.sum() / values.size
    val last7 = keys.takeLast(7).map { dailyMb(app.daily, it, chartMode) }
    val avg7 = if (last7.isEmpty()) 0.0 else last7.sum() / last7.size
    val cycles = ArrayList<Cycle>()
    var cc = c
    cycles.add(cc)
    repeat(5) {
        cc = prevCycle(cc, app.renewDay)
        cycles.add(cc)
    }
    cycles.reverse()
    val cyclePairs = cycles.map { cycleBytes(app.daily, it) }
    val maxCycle = (cyclePairs.maxOfOrNull { (it.first + it.second) / 1048576.0 } ?: 0.0).coerceAtLeast(1.0)
    val quota = app.quotaMb.toDouble()

    // week comparison
    val last7Keys = keys.takeLast(7)
    val prev7Keys = keys.dropLast(7).takeLast(7)
    val thisWeekMb = last7Keys.sumOf { dailyMb(app.daily, it, 0) }
    val thisWeekWifi = last7Keys.sumOf { dailyMb(app.daily, it, 1) }
    val lastWeekMb = prev7Keys.sumOf { dailyMb(app.daily, it, 0) }
    val topWeek = weekApps?.maxByOrNull { it.mobile + it.wifi }

    // cycle report
    val usedM = app.usedMobileMb()
    val rank = cycleRank(usedM, quota, c, now)
    val bestKey = keys.maxByOrNull { dailyMb(app.daily, it, 0) }
    val bestMb = if (bestKey != null) dailyMb(app.daily, bestKey, 0) else 0.0
    val busiest = app.apps.maxByOrNull { it.mobile + it.wifi }
    val fc = forecast(usedM, app.totalQuotaMb(now).toDouble(), c, now)
    val elapsedDays = ((now - c.start) / 86400000.0).coerceAtLeast(1.0)
    val avgThisCycle = usedM / elapsedDays

    LaunchedEffect(rev, app.demo) {
        hourly = withContext(Dispatchers.IO) { UsageRepo.hourlyToday(app.appCtx, app.demo) }
    }
    LaunchedEffect(rev, app.demo) {
        val now7 = System.currentTimeMillis()
        val start7 = parseDayStart(dayKey(now7 - 6L * 86400000L))
        weekApps = withContext(Dispatchers.IO) { UsageRepo.perApp(app.appCtx, start7, now7, app.demo) }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("HISTORY", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = 1.5.sp)
        Text("Daily bars, week compare, hours and the last 6 cycles", color = C.Muted, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        DCard {
            SectionTitle((if (range30) "LAST 30 DAYS" else "THIS CYCLE") + " · DAILY " + modeName(chartMode) + " MB", "avg " + fmtMb(avgDay.toDouble()))
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                PChip("MOBILE", chartMode == 0) { chartMode = 0 }
                PChip("WI-FI", chartMode == 1) { chartMode = 1 }
                PChip("BOTH", chartMode == 2) { chartMode = 2 }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                PChip("THIS CYCLE", !range30) { range30 = false }
                PChip("30 DAYS", range30) { range30 = true; Eggs.fire(app, "range30") }
            }
            DailyChart(values, true, when (chartMode) { 1 -> C.Cyan; 2 -> C.Gold; else -> C.Emerald }, Modifier.fillMaxWidth(), avgLine = avgDay)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(fmtDateShort(parseDayStart(chartKeys.firstOrNull() ?: dayKey(now))), color = C.Dim, fontSize = 10.sp)
                Text("peak " + fmtMb(maxDay.toDouble()), color = C.Muted, fontSize = 10.sp)
                Text("today", color = C.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Text("Last 7 days: " + fmtMb(avg7) + " a day average. Dashed line = daily average.", color = C.Muted, fontSize = 11.sp)
        }
        Spacer(Modifier.height(10.dp))

        DCard(modifier = Modifier.clickable { Eggs.fire(app, "week_tap") }, accent = C.Cyan) {
            SectionTitle("THIS WEEK vs LAST WEEK", "mobile, last 7 days")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox("THIS WEEK", fmtMb(thisWeekMb), "last 7 days", C.Mint, Modifier.weight(1f))
                StatBox("LAST WEEK", fmtMb(lastWeekMb), "the 7 before", C.Muted, Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            val diffTxt = if (lastWeekMb <= 0.01) {
                if (thisWeekMb <= 0.01) "No mobile usage in the last two weeks." else "No last week to compare yet."
            } else {
                val pctDiff = ((thisWeekMb - lastWeekMb) / lastWeekMb * 100.0).roundToInt()
                when {
                    pctDiff > 2 -> "▲ " + pctDiff + "% more mobile data than last week."
                    pctDiff < -2 -> "▼ " + (-pctDiff) + "% less mobile data than last week, good."
                    else -> "About the same as last week."
                }
            }
            Text(diffTxt, color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))

        DCard(accent = C.Cyan) {
            SectionTitle("WEEKLY REPORT", "last 7 days")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox("MOBILE", fmtMb(thisWeekMb), "7 days", C.Mint, Modifier.weight(1f))
                StatBox("WI-FI", fmtMb(thisWeekWifi), "7 days", C.Cyan, Modifier.weight(1f))
                StatBox("A DAY", fmtMb((thisWeekMb + thisWeekWifi) / 7.0), "all networks", C.Gold, Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            val twk = topWeek
            Text(
                when {
                    weekApps == null -> "Reading the week's apps..."
                    twk == null -> "TOP APP: none yet"
                    else -> "TOP APP: " + twk.name + " · " + fmtMb((twk.mobile + twk.wifi) / 1048576.0)
                },
                color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            PButton("SEND WEEKLY REPORT", C.Emerald, C.Ink, Modifier.fillMaxWidth()) {
                Reminders.postWeeklyNow(ctx, app, twk?.name ?: "-")
                Eggs.fire(app, "weekly_send")
            }
        }
        Spacer(Modifier.height(10.dp))

        DCard(modifier = Modifier.clickable { Eggs.fire(app, "hours_tap") }, accent = C.Cyan) {
            val hv = hourly
            val peakHour = if (hv == null) -1 else hv.indices.maxByOrNull { hv[it].first + hv[it].second } ?: -1
            SectionTitle("TODAY BY HOUR", if (peakHour >= 0) "peak " + peakHour.toString().padStart(2, '0') + ":00" else "24h")
            if (hv == null) {
                Text("Reading today's hours...", color = C.Muted, fontSize = 12.sp)
            } else {
                HourHeat(hv.map { (it.first + it.second) / 1048576.0f }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("00:00", color = C.Dim, fontSize = 10.sp)
                    Text("12:00", color = C.Dim, fontSize = 10.sp)
                    Text("23:00", color = C.Dim, fontSize = 10.sp)
                }
                Spacer(Modifier.height(4.dp))
                Text("Bars grow and warm up with each hour's usage: cyan calm, gold warm, orange busy, red heavy.", color = C.Muted, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(10.dp))

        DCard(modifier = Modifier.clickable { Eggs.fire(app, "report_tap") }, accent = C.Gold) {
            SectionTitle("CYCLE REPORT", cycleLabel(c))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox("RANK", rank, "vs the safe pace", C.Gold, Modifier.weight(1f))
                StatBox("AVERAGE", fmtMb(avgThisCycle), "a day so far", C.Cyan, Modifier.weight(1f))
                StatBox("PROJECTED", fmtMb(fc.projectedCycleMb), "by renewal", if (fc.projectedCycleMb > quota) C.Orange else C.Mint, Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Text(rankLabel(rank), color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                if (bestKey != null) "BEST DAY: " + fmtDay(parseDayStart(bestKey)) + " · " + fmtMb(bestMb) else "BEST DAY: no days yet",
                color = C.Muted, fontSize = 11.sp
            )
            Text(
                if (busiest != null) "BUSIEST APP: " + busiest.name + " · " + fmtMb((busiest.mobile + busiest.wifi) / 1048576.0) else "BUSIEST APP: -",
                color = C.Muted, fontSize = 11.sp
            )
            Spacer(Modifier.height(8.dp))
            PButton("SHARE REPORT CARD", C.Emerald, C.Ink, Modifier.fillMaxWidth()) {
                Eggs.fire(app, "report_card")
                val f = Exports.exportReportCard(app)
                if (f != null) Exports.shareFile(ctx, f, "image/png")
            }
        }
        Spacer(Modifier.height(10.dp))

        DCard(accent = C.Emerald) {
            SectionTitle("LAST 6 CYCLES", "mobile + wi-fi")
            SectionTitle("CYCLES VS PLAN", "dashed = " + app.quotaMb + " MB")
            CycleChart(cyclePairs.map { (it.first / 1048576.0).toFloat() }, quota.toFloat(), Modifier.fillMaxWidth())
            Text("Dashed line = plan. Bars = mobile data each cycle.", color = C.Muted, fontSize = 11.sp)
            Spacer(Modifier.height(6.dp))
            for (i in cycles.indices) {
                val cy = cycles[i]
                val p = cyclePairs[i]
                val totalMb = (p.first + p.second) / 1048576.0
                val mobileMb = p.first / 1048576.0
                val pctQ = if (quota > 0) mobileMb / quota * 100.0 else 0.0
                val frac = (totalMb / maxCycle).toFloat()
                Column(Modifier.padding(vertical = 6.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(cycleLabel(cy), color = if (cy.key == c.key) C.Gold else C.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("M " + fmtMb(mobileMb) + " · W " + fmtMb(p.second / 1048576.0), color = C.Muted, fontSize = 11.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(C.Bg2)) {
                        if (frac > 0f) {
                            Box(Modifier.fillMaxWidth(frac.coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(if (cy.key == c.key) C.Gold else C.Emerald))
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "Total " + fmtMb(totalMb) + " · mobile " + String.format(java.util.Locale.US, "%.0f", pctQ) + "% of " + app.quotaMb + " MB plan" + (if (pctQ > 100.0) " · over" else ""),
                        color = if (pctQ > 100.0) C.Danger else C.Dim,
                        fontSize = 10.sp
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("History stays on this phone. Android keeps about 3 months of per-app stats.", color = C.Dim, fontSize = 11.sp)
        }
    }
}
