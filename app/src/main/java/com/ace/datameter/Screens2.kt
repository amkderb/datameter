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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun AppsScreen(app: MeterApp, mode: Int, onMode: (Int) -> Unit) {
    val rev = app.rev
    val scope = rememberCoroutineScope()
    val sorted = app.apps.sortedByDescending { it.bytes(mode) }
    val sum = sorted.sumOf { it.bytes(mode) }.coerceAtLeast(1L)
    var target by remember { mutableStateOf<AppUse?>(null) }
    var limitText by remember { mutableStateOf("100") }
    var targetName by remember { mutableStateOf("") }
    var targetPkg by remember { mutableStateOf("") }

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
                    BarRow(a.name, fmtMb(a.bytes(mode) / 1048576.0), a.bytes(mode).toFloat() / sum.toFloat(), C.AppColors[i % C.AppColors.size], sub)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Text(
                            if (lim == null) "SET ALERT LIMIT" else "EDIT LIMIT · " + lim + " MB",
                            color = if (overLim) C.Danger else C.Gold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                                targetName = a.name
                                targetPkg = a.pkg
                                limitText = (lim ?: 100).toString()
                                target = a
                            }.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Tap SET ALERT LIMIT on an app to get a notification when it passes that much mobile data in a cycle.", color = C.Muted, fontSize = 11.sp)
            }
        }
    }

    val t = target
    if (t != null) {
        Dialog(onDismissRequest = { target = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(Modifier.fillMaxWidth().padding(18.dp).background(C.Card, RoundedCornerShape(18.dp)).border(1.dp, C.Gold, RoundedCornerShape(18.dp)).padding(16.dp)) {
                Text("ALERT FOR " + targetName.uppercase(), color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 16.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
                Text("Tell me when this app passes this many MB of mobile data in the cycle. One alert per cycle.", color = C.Muted, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                FieldLabel("LIMIT (MB)")
                PField(limitText, { limitText = it.filter { ch -> ch.isDigit() } }, "100", numeric = true)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PButton("SET", C.Emerald, C.Ink, Modifier.weight(1f)) {
                        val v = limitText.toIntOrNull()
                        if (v != null && v > 0 && targetPkg.isNotEmpty()) app.setAppLimit(targetPkg, v)
                        target = null
                        scope.launch { app.refreshNow() }
                    }
                    if (app.appLimits.containsKey(targetPkg)) {
                        PGhostButton("REMOVE", C.Danger, Modifier.weight(1f)) {
                            app.removeAppLimit(targetPkg)
                            target = null
                            scope.launch { app.refreshNow() }
                        }
                    }
                    PGhostButton("CANCEL", C.Muted, Modifier.weight(1f)) { target = null }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(app: MeterApp) {
    val rev = app.rev
    val now = System.currentTimeMillis()
    val c = app.cycle(now)
    var chartMode by remember { mutableStateOf(0) }
    val keys = dayKeysBetween(c.start, now)
    val values = keys.map { dailyMb(app.daily, it, chartMode).toFloat() }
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("HISTORY", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = 1.5.sp)
        Text("Daily bars and the last 6 cycles", color = C.Muted, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        DCard {
            SectionTitle("THIS CYCLE · DAILY " + modeName(chartMode) + " MB", "avg " + fmtMb(avgDay.toDouble()))
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                PChip("MOBILE", chartMode == 0) { chartMode = 0 }
                PChip("WI-FI", chartMode == 1) { chartMode = 1 }
                PChip("BOTH", chartMode == 2) { chartMode = 2 }
            }
            DailyChart(values, true, when (chartMode) { 1 -> C.Cyan; 2 -> C.Gold; else -> C.Emerald }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(fmtDateShort(c.start), color = C.Dim, fontSize = 10.sp)
                Text("peak " + fmtMb(maxDay.toDouble()), color = C.Muted, fontSize = 10.sp)
                Text("today", color = C.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Text("Last 7 days: " + fmtMb(avg7) + " a day average.", color = C.Muted, fontSize = 11.sp)
        }
        Spacer(Modifier.height(10.dp))
        DCard(accent = C.Emerald) {
            SectionTitle("LAST 6 CYCLES", "mobile + wi-fi")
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
