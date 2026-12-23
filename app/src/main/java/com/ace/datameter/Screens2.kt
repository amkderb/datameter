package com.ace.datameter

import androidx.compose.foundation.background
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun AppsScreen(app: MeterApp, mode: Int, onMode: (Int) -> Unit) {
    val rev = app.rev
    val scope = rememberCoroutineScope()
    val sorted = app.apps.sortedByDescending { it.bytes(mode) }
    val sum = sorted.sumOf { it.bytes(mode) }.coerceAtLeast(1L)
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
                for (i in sorted.indices) {
                    val a = sorted[i]
                    BarRow(a.name, fmtMb(a.bytes(mode) / 1048576.0), a.bytes(mode).toFloat() / sum.toFloat(), C.AppColors[i % C.AppColors.size], a.pkg)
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
    val keys = dayKeysBetween(c.start, now)
    val values = keys.map { (app.daily[it]?.first ?: 0L) / 1048576f }
    val maxDay = values.maxOrNull() ?: 0f
    val avgDay = if (values.isEmpty()) 0f else values.sum() / values.size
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("HISTORY", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = 1.5.sp)
        Text("Daily bars and the last 6 cycles", color = C.Muted, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        DCard {
            SectionTitle("THIS CYCLE · DAILY MOBILE MB", "avg " + fmtMb(avgDay.toDouble()))
            DailyChart(values, true, C.Emerald, Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(fmtDateShort(c.start), color = C.Dim, fontSize = 10.sp)
                Text("peak " + fmtMb(maxDay.toDouble()), color = C.Muted, fontSize = 10.sp)
                Text("today", color = C.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        DCard(accent = C.Emerald) {
            SectionTitle("LAST 6 CYCLES", "mobile + wi-fi")
            for (i in cycles.indices) {
                val cy = cycles[i]
                val p = cyclePairs[i]
                val totalMb = (p.first + p.second) / 1048576.0
                val frac = (totalMb / maxCycle).toFloat()
                Column(Modifier.padding(vertical = 6.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(cycleLabel(cy), color = if (cy.key == c.key) C.Gold else C.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("M " + fmtMb(p.first / 1048576.0) + " · W " + fmtMb(p.second / 1048576.0), color = C.Muted, fontSize = 11.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(C.Bg2)) {
                        if (frac > 0f) {
                            Box(Modifier.fillMaxWidth(frac.coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(if (cy.key == c.key) C.Gold else C.Emerald))
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("History stays on this phone. Android keeps about 3 months of per-app stats.", color = C.Dim, fontSize = 11.sp)
        }
    }
}
