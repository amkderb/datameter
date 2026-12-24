package com.ace.datameter

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import kotlin.math.max

fun openDataSettings(ctx: Context) {
    try {
        ctx.startActivity(Intent(Settings.ACTION_DATA_USAGE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Throwable) {
        try {
            ctx.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Throwable) {
        }
    }
}

@Composable
fun MeterScreen(app: MeterApp, mode: Int, onMode: (Int) -> Unit, onTips: () -> Unit) {
    val rev = app.rev
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val now = System.currentTimeMillis()
    val c = app.cycle(now)
    val totalQuota = app.totalQuotaMb(now)
    val usedMb = app.usedMobileMb()
    val wifiMb = app.usedWifiMb()
    val leftMb = totalQuota - usedMb
    val dLeft = daysLeftInCycle(c.end, now)
    val budget = max(0.0, leftMb) / dLeft
    val pct = if (totalQuota > 0) (usedMb / totalQuota).toFloat() else 0f
    val todayMb = app.todayMobile / 1048576.0
    val todayWifiMb = app.todayWifi / 1048576.0
    val over = leftMb <= 0
    val fast = !over && todayMb > max(5.0, budget * 1.25)
    var showLimit by remember { mutableStateOf(false) }
    var qQuota by remember { mutableStateOf(app.quotaMb.toString()) }
    var qRenew by remember { mutableStateOf(app.renewDay.toString()) }
    var showCustom by remember { mutableStateOf(false) }
    var cMb by remember { mutableStateOf("500") }
    var cCost by remember { mutableStateOf("15") }
    var cHours by remember { mutableStateOf("6") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("DATA METER", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = 1.5.sp, modifier = Modifier.clickable { Eggs.fire(app, "tap_title") })
                val synced = if (app.refreshedAt > 0L) " · synced " + fmtTime(app.refreshedAt) else ""
                Text(cycleLabel(c) + " · " + dLeft + " days left" + synced, color = C.Muted, fontSize = 12.sp)
            }
            PGhostButton(if (app.refreshing) "…" else "SYNC", C.Mint) {
                Eggs.fire(app, "sync")
                scope.launch { app.refreshNow() }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (app.demo) {
            DCard(accent = C.Gold) {
                Text("DEMO DATA · sample numbers, not your real usage", color = C.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
        } else if (app.lastError.isNotEmpty()) {
            DCard(accent = C.Danger) {
                Text("USAGE ACCESS IS OFF", color = C.Danger, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(4.dp))
                Text("Android won't share data numbers until Usage Access is allowed for Data Meter.", color = C.Text, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PGhostButton("OPEN USAGE ACCESS", C.Gold, Modifier.weight(1f)) {
                        try { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } catch (_: Throwable) {}
                    }
                    PGhostButton("USE DEMO DATA", C.Mint, Modifier.weight(1f)) {
                        app.toggleDemo(true)
                        scope.launch { app.refreshNow() }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        SegTabs(mode, onMode)
        Spacer(Modifier.height(10.dp))

        if (mode == 0) {
            DCard(accent = if (over) C.Danger else if (pct >= 0.9f) C.Orange else C.Border) {
                RingGauge(pct, "MOBILE USED", fmtMb(usedMb), "of " + fmtMb(totalQuota.toDouble()), gaugeColor(pct), Modifier.clickable { Eggs.fire(app, "tap_ring") })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("LEFT", fmtMb(max(0.0, leftMb)), if (over) "over by " + fmtMb(-leftMb) else "this cycle", if (over) C.Danger else C.Mint, Modifier.weight(1f))
                    StatBox("TODAY", fmtMb(todayMb), "since midnight", if (fast) C.Orange else C.Gold, Modifier.weight(1f))
                    StatBox("PER DAY", fmtMb(budget), "safe daily", C.Cyan, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlertPill("50%", pct >= 0.5f, Modifier.weight(1f))
                    AlertPill("80%", pct >= 0.8f, Modifier.weight(1f))
                    AlertPill("90%", pct >= 0.9f, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                BudgetBar(todayMb, budget)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PGhostButton("SET DATA LIMIT", C.Gold, Modifier.weight(1f)) {
                        qQuota = app.quotaMb.toString()
                        qRenew = app.renewDay.toString()
                        showLimit = true
                        Eggs.fire(app, "quick_edit")
                    }
                    PGhostButton(if (app.lowData) "LOW-DATA: ON" else "LOW-DATA: OFF", if (app.lowData) C.Danger else C.Muted, Modifier.weight(1f)) {
                        app.toggleLowData(!app.lowData)
                        if (app.lowData) Eggs.fire(app, "lowdata_on") else Eggs.fire(app, "lowdata_off")
                        scope.launch { app.refreshNow() }
                    }
                }
            }

            if (over || fast) {
                Spacer(Modifier.height(10.dp))
                DCard(accent = C.Danger) {
                    Text(if (over) "QUOTA FINISHED" else "BURNING DATA FAST", color = C.Danger, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 1.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (over) "You used all " + fmtMb(totalQuota.toDouble()) + " this cycle. Add a bundle or switch to Wi-Fi."
                        else "Today " + fmtMb(todayMb) + " vs your " + fmtMb(budget) + " daily budget. Slow down or add a bundle.",
                        color = C.Text, fontSize = 13.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PGhostButton("OPEN DATA SETTINGS", C.Gold, Modifier.weight(1f)) { openDataSettings(ctx) }
                        PGhostButton("TIPS", C.Mint, Modifier.weight(1f)) { onTips() }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Android 11+ won't let a normal app switch mobile data off without root, so Data Meter warns you and opens the phone's quick toggle instead.", color = C.Muted, fontSize = 11.sp)
                }
            }

            if (app.lowData && !over) {
                Spacer(Modifier.height(10.dp))
                DCard(accent = C.Danger) {
                    Text("LOW-DATA MODE ON", color = C.Danger, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 1.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Keep mobile data for messages only: " + fmtMb(max(0.0, leftMb)) + " left, so " + fmtMb(budget) + " a day. Use Wi-Fi for video, updates and downloads.", color = C.Text, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PGhostButton("OPEN DATA SETTINGS", C.Gold, Modifier.weight(1f)) { openDataSettings(ctx) }
                        PGhostButton("TURN OFF", C.Muted, Modifier.weight(1f)) {
                            app.toggleLowData(false)
                            Eggs.fire(app, "lowdata_off")
                            scope.launch { app.refreshNow() }
                        }
                    }
                }
            }

            if (!app.lowData && pct >= 0.8f) {
                Spacer(Modifier.height(10.dp))
                DCard(modifier = Modifier.clickable { Eggs.fire(app, "lowdata_suggest") }, accent = C.Orange) {
                    Text("LOW-DATA SUGGESTED", color = C.Orange, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 1.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("You're at " + String.format(java.util.Locale.US, "%.0f", pct * 100) + "% of your " + fmtMb(totalQuota.toDouble()) + " this cycle. Turn on low-data mode to keep mobile data for messages only; Wi-Fi still works as usual.", color = C.Text, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    PButton("TURN ON LOW-DATA", C.Emerald, C.Ink, Modifier.fillMaxWidth()) {
                        app.toggleLowData(true)
                        Eggs.fire(app, "lowdata_on")
                        scope.launch { app.refreshNow() }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            val fc = forecast(usedMb, totalQuota.toDouble(), c, now)
            val ro = fc.runOutAt
            DCard(modifier = Modifier.clickable { Eggs.fire(app, "forecast_tap") }, accent = if (ro != null) C.Orange else C.Mint) {
                SectionTitle("FORECAST · AT THIS PACE", fmtMb(fc.paceMbPerDay) + "/day")
                val elapsedMs = now - c.start
                if (elapsedMs < 12L * 3600000L) {
                    Text("Reading the first day of this cycle. The forecast shows once there is half a day of numbers.", color = C.Muted, fontSize = 12.sp)
                } else if (over) {
                    Text("You already used the whole quota this cycle. A bundle adds data right away.", color = C.Text, fontSize = 13.sp)
                } else if (ro != null) {
                    Text("You'll run out on " + fmtDay(ro) + ", " + daysBefore(c.end, ro) + " days before renewal", color = C.Orange, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Text("Projected " + fmtMb(fc.projectedCycleMb) + " by " + fmtDateShort(c.end - 60000L) + " on your " + fmtMb(totalQuota.toDouble()) + " quota. Safe pace is " + fmtMb(budget) + " a day.", color = C.Muted, fontSize = 12.sp)
                } else {
                    Text("You'll finish the cycle with " + fmtMb(max(0.0, totalQuota - fc.projectedCycleMb)) + " to spare", color = C.Mint, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Text("At this pace: " + fmtMb(fc.projectedCycleMb) + " of " + fmtMb(totalQuota.toDouble()) + " by " + fmtDateShort(c.end - 60000L) + ". Safe pace is " + fmtMb(budget) + " a day.", color = C.Muted, fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(10.dp))
            DCard(accent = C.Emerald) {
                SectionTitle("BUNDLES", "plan " + app.quotaMb + " MB")
                val active = app.activeBundles(now)
                val leftList = bundleLeftList(usedMb, app.quotaMb, active)
                if (active.isEmpty()) {
                    Text("No add-on bundles this cycle.", color = C.Muted, fontSize = 12.sp)
                }
                for (pair in leftList) {
                    val b = pair.first
                    val bLeft = pair.second
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(b.mb.toString() + " MB · " + b.cost + " EGP", color = C.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        val expLabel = if (b.expiresAt > 0L && b.expiresAt - now < 48L * 3600000L) "expires " + fmtDateTimeShort(b.expiresAt) else "expires " + fmtDateShort(b.expiresAt)
                        Column(Modifier.weight(1f)) {
                            Text(expLabel, color = C.Muted, fontSize = 11.sp)
                            Text(fmtMb(bLeft) + " left", color = if (bLeft <= 0.0) C.Danger else C.Mint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            if (bLeft <= b.mb * 0.2) {
                                Text(if (bLeft <= 0.5) "USED UP" else "ALMOST GONE", color = C.Danger, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text("REMOVE", color = C.Danger, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                            app.removeBundle(b.id)
                            Eggs.fire(app, "bundle_remove")
                            scope.launch { app.refreshNow() }
                        })
                    }
                }
                Spacer(Modifier.height(6.dp))
                PButton("+ 500 MB bundle (15 EGP)", C.Emerald, C.Ink, Modifier.fillMaxWidth()) {
                    app.addBundle(500, 15)
                    Eggs.fire(app, "bundle_add")
                    scope.launch { app.refreshNow() }
                }
                Spacer(Modifier.height(6.dp))
                PGhostButton("+ 500 MB · 24h only (15 EGP)", C.Gold, Modifier.fillMaxWidth()) {
                    app.addBundle(500, 15, 24)
                    Eggs.fire(app, "bundle_24h")
                    scope.launch { app.refreshNow() }
                }
                Spacer(Modifier.height(6.dp))
                PGhostButton("ADD CUSTOM BUNDLE", C.Cyan, Modifier.fillMaxWidth()) { showCustom = true }
                Spacer(Modifier.height(6.dp))
                val bTotal = app.bundleMb(now)
                val bLeft = app.bundleLeftMb(now)
                Text("Bundles left: " + fmtMb(bLeft.toDouble()) + " of " + fmtMb(bTotal.toDouble()), color = if (bTotal > 0 && bLeft <= 0) C.Danger else C.Mint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { Eggs.fire(app, "bundle_left") })
                Spacer(Modifier.height(2.dp))
                Text("Total this cycle: " + fmtMb(totalQuota.toDouble()) + " (" + app.quotaMb + " MB plan + " + bTotal + " MB bundles)", color = C.Muted, fontSize = 11.sp)
            }

            Spacer(Modifier.height(10.dp))
            val needBundle = if (over) usedMb - totalQuota.toDouble() else max(0.0, fc.projectedCycleMb - totalQuota.toDouble())
            val bCount = kotlin.math.ceil(needBundle / 500.0).toInt().coerceAtLeast(1)
            DCard(accent = C.Cyan, modifier = Modifier.clickable { Eggs.fire(app, "calc_tap") }) {
                SectionTitle("BUNDLE CALCULATOR", if (needBundle > 0.5) "best: " + bCount + " × 500 MB" else "no bundle needed")
                if (needBundle <= 0.5) {
                    Text("At this pace you finish inside your " + fmtMb(totalQuota.toDouble()) + " quota by renewal. No bundle needed.", color = C.Mint, fontSize = 13.sp)
                } else {
                    Text("At this pace you'll be " + fmtMb(needBundle) + " over by renewal.", color = C.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(3.dp))
                    Text("Best: " + bCount + " × 500 MB bundle = " + (bCount * 15) + " EGP for " + fmtMb(bCount * 500.0) + ", covers it with " + fmtMb(bCount * 500.0 - needBundle) + " spare.", color = C.Text, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    PButton("ADD " + bCount + " × 500 MB (" + (bCount * 15) + " EGP)", C.Emerald, C.Ink, Modifier.fillMaxWidth()) {
                        for (i in 0 until bCount) app.addBundle(500, 15)
                        Eggs.fire(app, "calc_add")
                        scope.launch { app.refreshNow() }
                    }
                }
            }
        }

        if (mode == 1) {
            DCard(accent = C.Cyan) {
                RingGauge(if (wifiMb > 0.0) 1f else 0f, "WI-FI THIS CYCLE", fmtMb(wifiMb), "today " + fmtMb(todayWifiMb), C.Cyan)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("THIS CYCLE", fmtMb(wifiMb), "since " + fmtDateShort(c.start), C.Cyan, Modifier.weight(1f))
                    StatBox("TODAY", fmtMb(todayWifiMb), "since midnight", C.Mint, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                val wifiElapsed = ((now - c.start) / 86400000.0).coerceAtLeast(0.5)
                val wifiPace = wifiMb / wifiElapsed
                val wifiProj = wifiPace * cycleDays(c)
                Row(Modifier.fillMaxWidth().clickable { Eggs.fire(app, "wifi_proj") }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("WI-FI PACE", fmtMb(wifiPace) + "/day", "at this pace", C.Cyan, Modifier.weight(1f))
                    StatBox("PROJECTED", fmtMb(wifiProj), "by renewal", C.Gold, Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                Text("Wi-Fi doesn't count toward your " + app.quotaMb + " MB mobile plan.", color = C.Muted, fontSize = 12.sp)
            }
        }

        if (mode == 2) {
            DCard(accent = C.Gold) {
                RingGauge(1f, "COMBINED THIS CYCLE", fmtMb(usedMb + wifiMb), "mobile " + fmtMb(usedMb) + " · wi-fi " + fmtMb(wifiMb), C.Gold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("MOBILE", fmtMb(usedMb), String.format(java.util.Locale.US, "%.0f", pct * 100) + "% of plan", C.Mint, Modifier.weight(1f))
                    StatBox("WI-FI", fmtMb(wifiMb), "this cycle", C.Cyan, Modifier.weight(1f))
                    StatBox("TODAY", fmtMb(todayMb + todayWifiMb), "all networks", C.Gold, Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                Text("Wi-Fi carried " + fmtMb(wifiMb) + " this cycle and none of it touched your " + app.quotaMb + " MB plan.", color = C.Cyan, fontSize = 12.sp, modifier = Modifier.clickable { Eggs.fire(app, "both_saved") })
            }
        }

        Spacer(Modifier.height(10.dp))
        val sorted = app.apps.sortedByDescending { it.bytes(mode) }
        val sum = sorted.sumOf { it.bytes(mode) }.coerceAtLeast(1L)
        DCard {
            SectionTitle("TOP APPS", if (sorted.isEmpty()) "" else modeName(mode))
            if (sorted.isEmpty()) {
                Text("No usage recorded yet on this phone.", color = C.Muted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                PButton("USE DEMO DATA", C.Gold, C.Ink, Modifier.fillMaxWidth()) {
                    app.toggleDemo(true)
                    scope.launch { app.refreshNow() }
                }
            } else {
                val top = sorted.take(5)
                for (i in top.indices) {
                    val a = top[i]
                    val lim = app.appLimits[a.pkg]
                    val sub = if (lim != null) "alert at " + lim + " MB" else a.pkg
                    BarRow(a.name, fmtMb(a.bytes(mode) / 1048576.0), a.bytes(mode).toFloat() / sum.toFloat(), C.AppColors[i % C.AppColors.size], sub)
                }
                if (sorted.size > 5) {
                    Spacer(Modifier.height(4.dp))
                    Text("+" + (sorted.size - 5) + " more apps on the APPS tab", color = C.Muted, fontSize = 11.sp)
                }
            }
        }
    }

    if (showLimit) {
        Dialog(onDismissRequest = { showLimit = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(Modifier.fillMaxWidth().padding(18.dp).background(C.Card, RoundedCornerShape(18.dp)).border(1.dp, C.Gold, RoundedCornerShape(18.dp)).padding(16.dp)) {
                Text("QUICK EDIT PLAN", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 16.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
                Text("Your monthly mobile quota and the day it renews.", color = C.Muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                FieldLabel("QUICK PRESETS")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PChip("250 MB", qQuota == "250") { qQuota = "250" }
                    PChip("500 MB", qQuota == "500") { qQuota = "500" }
                    PChip("750 MB", qQuota == "750") { qQuota = "750" }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PChip("1 GB", qQuota == "1000") { qQuota = "1000" }
                    PChip("2 GB", qQuota == "2000") { qQuota = "2000" }
                    PChip("5 GB", qQuota == "5000") { qQuota = "5000" }
                }
                Spacer(Modifier.height(8.dp))
                FieldLabel("MONTHLY QUOTA (MB)")
                PField(qQuota, { qQuota = it.filter { ch -> ch.isDigit() } }, "750", numeric = true)
                Spacer(Modifier.height(8.dp))
                FieldLabel("RENEWS ON DAY (1-31)")
                PField(qRenew, { qRenew = it.filter { ch -> ch.isDigit() } }, "10", numeric = true)
                Spacer(Modifier.height(4.dp))
                Text("Any day 1-31. Days 29-31 use the last day of shorter months.", color = C.Muted, fontSize = 11.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PButton("SAVE", C.Emerald, C.Ink, Modifier.weight(1f)) {
                        val q = qQuota.toIntOrNull() ?: app.quotaMb
                        val r = qRenew.toIntOrNull() ?: app.renewDay
                        app.savePlan(q, r)
                        app.exportMsg = "Plan saved: " + app.quotaMb + " MB on day " + app.renewDay
                        Eggs.fire(app, "plan_saved")
                        showLimit = false
                        scope.launch { app.refreshNow() }
                    }
                    PGhostButton("CANCEL", C.Muted, Modifier.weight(1f)) { showLimit = false }
                }
            }
        }
    }

    if (showCustom) {
        Dialog(onDismissRequest = { showCustom = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(Modifier.fillMaxWidth().padding(18.dp).background(C.Card, RoundedCornerShape(18.dp)).border(1.dp, C.Gold, RoundedCornerShape(18.dp)).padding(16.dp)) {
                Text("CUSTOM BUNDLE", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 16.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
                Text("Add any bundle you buy: how many MB, what it cost, how many hours it lasts. 0 hours means the rest of the cycle. A bundle in its last 6 hours sends a reminder.", color = C.Muted, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                FieldLabel("SIZE (MB)")
                PField(cMb, { cMb = it.filter { ch -> ch.isDigit() } }, "500", numeric = true)
                Spacer(Modifier.height(8.dp))
                FieldLabel("COST (EGP)")
                PField(cCost, { cCost = it.filter { ch -> ch.isDigit() } }, "15", numeric = true)
                Spacer(Modifier.height(8.dp))
                FieldLabel("LASTS (HOURS, 0 = CYCLE)")
                PField(cHours, { cHours = it.filter { ch -> ch.isDigit() } }, "6", numeric = true)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PButton("ADD", C.Emerald, C.Ink, Modifier.weight(1f)) {
                        val mb = cMb.toIntOrNull() ?: 0
                        val co = cCost.toIntOrNull() ?: 0
                        val h = cHours.toIntOrNull() ?: 0
                        if (mb > 0) {
                            app.addBundle(mb, co, h)
                            Eggs.fire(app, "bundle_custom")
                            showCustom = false
                            scope.launch { app.refreshNow() }
                        }
                    }
                    PGhostButton("CANCEL", C.Muted, Modifier.weight(1f)) { showCustom = false }
                }
            }
        }
    }
}
