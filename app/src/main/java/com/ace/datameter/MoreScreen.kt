package com.ace.datameter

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import kotlin.math.max

fun pallySummary(app: MeterApp): String {
    val now = System.currentTimeMillis()
    val c = app.cycle(now)
    val total = app.totalQuotaMb(now).toDouble()
    val used = app.usedMobileMb()
    val left = max(0.0, total - used)
    val budget = left / daysLeftInCycle(c.end, now)
    val pct = if (total > 0) (used / total * 100.0).toInt() else 0
    val top = app.apps.maxByOrNull { it.mobile }?.name ?: "-"
    return "Data Meter: " + fmtMb(used) + " of " + fmtMb(total) + " mobile used this cycle (" + pct + "%), " +
        fmtMb(left) + " left, today's budget " + fmtMb(budget) + ". Wi-Fi: " + fmtMb(app.usedWifiMb()) +
        ". Top app: " + top + ". Cycle: " + cycleLabel(c)
}

@Composable
fun MoreScreen(app: MeterApp, onTips: () -> Unit, onEggs: () -> Unit) {
    val rev = app.rev
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var quotaText by remember { mutableStateOf(app.quotaMb.toString()) }
    var renewText by remember { mutableStateOf(app.renewDay.toString()) }
    var showRestore by remember { mutableStateOf(false) }
    var backupText by remember { mutableStateOf("") }
    var remTime by remember { mutableStateOf(app.dailyTime) }
    val applyPreset: (String, Int) -> Unit = { label, mb ->
        app.savePlan(mb, app.renewDay)
        quotaText = app.quotaMb.toString()
        renewText = app.renewDay.toString()
        app.exportMsg = "Preset saved: " + label
        Eggs.fire(app, "carrier_preset")
        scope.launch { app.refreshNow() }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("MORE", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = 1.5.sp)
        Text("Plan, alerts, export and tips", color = C.Muted, fontSize = 12.sp)
        if (app.exportMsg.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(app.exportMsg, color = C.Mint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))

        DCard(accent = C.Emerald) {
            SectionTitle("PLAN")
            FieldLabel("MONTHLY QUOTA (MB)")
            PField(quotaText, { quotaText = it.filter { ch -> ch.isDigit() } }, "750", numeric = true)
            Spacer(Modifier.height(8.dp))
            FieldLabel("RENEWS ON DAY (1-31)")
            PField(renewText, { renewText = it.filter { ch -> ch.isDigit() } }, "10", numeric = true)
            Spacer(Modifier.height(4.dp))
            Text("Any day 1-31. Days 29-31 use the last day of shorter months.", color = C.Muted, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            FieldLabel("CARRIER PRESETS")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PChip("VODAFONE 750 MB", false) { applyPreset("Vodafone 750 MB", 750) }
                PChip("ETISALAT 1 GB", false) { applyPreset("Etisalat 1 GB", 1000) }
            }
            Row(Modifier.fillMaxWidth()) {
                PChip("ORANGE 750 MB", false) { applyPreset("Orange 750 MB", 750) }
                PChip("WE 1 GB", false) { applyPreset("WE 1 GB", 1000) }
            }
            Spacer(Modifier.height(10.dp))
            PButton("SAVE PLAN", C.Emerald, C.Ink, Modifier.fillMaxWidth()) {
                val q = quotaText.toIntOrNull() ?: app.quotaMb
                val r = renewText.toIntOrNull() ?: app.renewDay
                app.savePlan(q, r)
                quotaText = app.quotaMb.toString()
                renewText = app.renewDay.toString()
                app.exportMsg = "Plan saved: " + app.quotaMb + " MB on day " + app.renewDay
                scope.launch { app.refreshNow() }
            }
        }

        Spacer(Modifier.height(10.dp))
        DCard(accent = C.Gold) {
            SectionTitle("ALERTS & LIVE")
            SwitchRow("Live notification", "Ongoing % left + today's budget in the status bar", app.liveNotif) { v ->
                app.toggleLiveNotif(v)
                if (!v) Eggs.fire(app, "live_off")
                scope.launch { app.refreshNow() }
            }
            SwitchRow("Demo data", "Sample numbers to preview the app (not real usage)", app.demo) { v ->
                app.toggleDemo(v)
                Eggs.fire(app, if (v) "demo_on" else "demo_off")
                scope.launch { app.refreshNow() }
            }
            SwitchRow("Low-data mode", "Keeps mobile data for messages only and shows a danger card on METER", app.lowData) { v ->
                app.toggleLowData(v)
                Eggs.fire(app, if (v) "lowdata_on" else "lowdata_off")
                scope.launch { app.refreshNow() }
            }
            SwitchRow("Auto low-data at 90%", "Turns low-data mode on by itself when you pass 90% of your data", app.autoLowData) { v ->
                app.updateAutoLowData(v)
                Eggs.fire(app, if (v) "auto_low_on" else "auto_low_off")
                scope.launch { app.refreshNow() }
            }
            SwitchRow("Daily budget reminder", "A notification at your time with today's budget left", app.dailyReminder) { v ->
                app.updateDailyReminder(v)
                Eggs.fire(app, if (v) "daily_rem_on" else "daily_rem_off")
                scope.launch { app.refreshNow() }
            }
            if (app.dailyReminder) {
                FieldLabel("REMINDER TIME (HH:MM)")
                PField(remTime, { remTime = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5) }, "08:00")
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PButton("SAVE TIME", C.Emerald, C.Ink, Modifier.weight(1f)) {
                        app.updateDailyTime(remTime)
                        remTime = app.dailyTime
                        app.exportMsg = "Daily reminder at " + app.dailyTime
                        app.rev += 1
                    }
                    PGhostButton("SEND NOW", C.Gold, Modifier.weight(1f)) {
                        Reminders.postDailyNow(ctx, app)
                        Eggs.fire(app, "reminder_test")
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
            SwitchRow("Weekly report", "Sunday 18:00 notification with the last 7 days", app.weeklyReport) { v ->
                app.updateWeeklyReport(v)
                Eggs.fire(app, "weekly_switch")
                scope.launch { app.refreshNow() }
            }
            Text("Alerts fire at 50%, 80%, 90%, when the quota runs out, when today's usage is over your daily budget, when the pace says you'll run out early, when a bundle passes half, 80% or runs out, and for any per-app limit you set.", color = C.Muted, fontSize = 11.sp)
            Spacer(Modifier.height(4.dp))
            Text("Tip: add Data Meter to your Quick Settings panel (pull down twice, edit tiles) for a percent-left tile that opens the app.", color = C.Muted, fontSize = 11.sp)
        }

        Spacer(Modifier.height(10.dp))
        DCard {
            SectionTitle("PERMISSIONS", if (UsageRepo.hasAccess(ctx)) "usage access ON" else "usage access OFF")
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Usage access", color = C.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("Lets Data Meter read Android's data numbers", color = C.Muted, fontSize = 11.sp)
                }
                PGhostButton("OPEN", C.Gold) {
                    try { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } catch (_: Throwable) {}
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Notifications", color = C.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("For the live meter and data alerts", color = C.Muted, fontSize = 11.sp)
                }
                PGhostButton("OPEN", C.Gold) {
                    try {
                        val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        i.putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                        ctx.startActivity(i)
                    } catch (_: Throwable) {
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        DCard(accent = C.Violet) {
            SectionTitle("DISPLAY", if (app.lightTheme) "light" else "dark")
            SwitchRow("Light theme", "White background and dark ink instead of the night palette", app.lightTheme) { v ->
                app.toggleLight(v)
                Eggs.fire(app, if (v) "light_on" else "light_off")
            }
            Text("The System look: night ink navy with cyan-gold panels and corner brackets, or the white day mode for bright rooms.", color = C.Muted, fontSize = 11.sp)
        }

        Spacer(Modifier.height(10.dp))
        DCard(accent = C.Blue) {
            SectionTitle("DATA")
            PButton("EXPORT CSV", C.Emerald, C.Ink, Modifier.fillMaxWidth()) {
                Eggs.fire(app, "csv")
                val f = Exports.exportCsv(app)
                if (f != null) {
                    app.exportMsg = "Saved CSV: " + f.name
                } else {
                    app.exportMsg = "Export failed"
                }
                app.rev += 1
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PGhostButton("SHARE CSV", C.Mint, Modifier.weight(1f)) {
                    val f = Exports.exportCsv(app)
                    if (f != null) Exports.shareFile(ctx, f, "text/csv")
                }
                PGhostButton("BACKUP JSON", C.Gold, Modifier.weight(1f)) {
                    Eggs.fire(app, "backup")
                    val f = Exports.exportBackup(app)
                    if (f != null) {
                        app.exportMsg = "Saved backup: " + f.name
                        app.rev += 1
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PGhostButton("SHARE BACKUP", C.Gold, Modifier.weight(1f)) {
                    val f = Exports.exportBackup(app)
                    if (f != null) Exports.shareFile(ctx, f, "application/json")
                }
                PGhostButton("RESTORE BACKUP", C.Mint, Modifier.weight(1f)) { showRestore = true }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PGhostButton("APPS CSV", C.Cyan, Modifier.weight(1f)) {
                    Eggs.fire(app, "apps_csv")
                    val f = Exports.exportAppsCsv(app)
                    app.exportMsg = if (f != null) "Saved apps CSV: " + f.name else "Export failed"
                    app.rev += 1
                }
                PGhostButton("SHARE APPS CSV", C.Cyan, Modifier.weight(1f)) {
                    val f = Exports.exportAppsCsv(app)
                    if (f != null) Exports.shareFile(ctx, f, "text/csv")
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PGhostButton("CYCLES CSV", C.Cyan, Modifier.weight(1f)) {
                    Eggs.fire(app, "cycles_csv")
                    val f = Exports.exportCyclesCsv(app)
                    app.exportMsg = if (f != null) "Saved cycles CSV: " + f.name else "Export failed"
                    app.rev += 1
                }
                PGhostButton("SHARE SUMMARY", C.Gold, Modifier.weight(1f)) {
                    Eggs.fire(app, "share_summary")
                    Exports.shareSummary(ctx, pallySummary(app))
                }
            }
            Spacer(Modifier.height(8.dp))
            PGhostButton("SHARE CYCLES CSV", C.Cyan, Modifier.fillMaxWidth()) {
                val f = Exports.exportCyclesCsv(app)
                if (f != null) Exports.shareFile(ctx, f, "text/csv")
            }
            Spacer(Modifier.height(8.dp))
            PGhostButton("ASK PALLY ABOUT MY DATA", C.Gold, Modifier.fillMaxWidth()) {
                Eggs.fire(app, "ask_pally")
                Exports.shareText(ctx, pallySummary(app))
            }
            Spacer(Modifier.height(6.dp))
            Text("Backup JSON includes plan, bundles, history, limits, reminders and eggs. Restore it on any install to bring everything back.", color = C.Muted, fontSize = 11.sp)
        }

        Spacer(Modifier.height(10.dp))
        DCard(accent = C.Gold) {
            SectionTitle("EGG HUNT", Eggs.foundCount(app).toString() + " / " + Eggs.total)
            Text("TODAY'S HINT", color = C.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(3.dp))
            Text(Eggs.dailyHint(app), color = C.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { Eggs.fire(app, "egg_hint") })
            Spacer(Modifier.height(8.dp))
            PGhostButton("EGG LOG", C.Gold, Modifier.fillMaxWidth()) { onEggs() }
            Spacer(Modifier.height(4.dp))
            Text("Hidden eggs everywhere: taps, exports, toggles, odd hours. Found ones are scratched off in the log; the rest stay ???.", color = C.Muted, fontSize = 11.sp)
        }

        Spacer(Modifier.height(10.dp))
        DCard(accent = C.Cyan) {
            SectionTitle("TIPS")
            PGhostButton("WHAT USES DATA", C.Cyan, Modifier.fillMaxWidth()) {
                Eggs.fire(app, "tips")
                onTips()
            }
        }

        Spacer(Modifier.height(10.dp))
        DCard {
            SectionTitle("ABOUT")
            Text("DATA METER v" + BuildConfig.VERSION_NAME, color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 1.sp)
            Text("build " + BuildConfig.GIT_SHA.take(7), color = C.Dim, fontSize = 11.sp)
            Spacer(Modifier.height(6.dp))
            Text("Android 11+ doesn't let a normal app switch mobile data off without root, so Data Meter warns you and gives a one-tap shortcut to the phone's data settings instead.", color = C.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Text("Fully offline. Numbers come from Android's own usage stats on this phone.", color = C.Muted, fontSize = 12.sp)
        }

        if (showRestore) {
            Dialog(onDismissRequest = { showRestore = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Column(Modifier.fillMaxWidth().padding(18.dp).background(C.Card, RoundedCornerShape(18.dp)).border(1.dp, C.Gold, RoundedCornerShape(18.dp)).padding(16.dp)) {
                    Text("RESTORE BACKUP", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Paste the backup JSON you saved earlier.", color = C.Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    BasicTextField(
                        value = backupText,
                        onValueChange = { backupText = it },
                        textStyle = TextStyle(color = C.Text, fontSize = 12.sp),
                        cursorBrush = SolidColor(C.Mint),
                        modifier = Modifier.fillMaxWidth().height(110.dp).background(C.Bg2, RoundedCornerShape(12.dp))
                            .border(1.dp, C.Border, RoundedCornerShape(12.dp)).padding(10.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PButton("RESTORE", C.Emerald, C.Ink, Modifier.weight(1f)) {
                            val ok = app.importBackup(backupText)
                            if (ok) {
                                app.exportMsg = "Backup restored"
                                Eggs.fire(app, "restore_ok")
                                showRestore = false
                                scope.launch { app.refreshNow() }
                            } else {
                                app.exportMsg = "That backup text isn't valid JSON"
                                app.rev += 1
                            }
                        }
                        PGhostButton("CANCEL", C.Muted, Modifier.weight(1f)) { showRestore = false }
                    }
                }
            }
        }
    }
}

@Composable
fun TipRow(num: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(num, color = C.Gold, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(end = 8.dp))
        Text(text, color = C.Text, fontSize = 13.sp)
    }
}

@Composable
fun TipsScreen(app: MeterApp, onBack: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        PGhostButton("← BACK", C.Mint) { onBack() }
        Spacer(Modifier.height(10.dp))
        Text("WHAT USES DATA", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(10.dp))
        DCard(accent = C.Gold) {
            TipRow("1", "Video is the biggest eater. Put YouTube at 480p and turn on data saver inside TikTok and Instagram.")
            TipRow("2", "Download on Wi-Fi: playlists, episodes, maps, app updates.")
            TipRow("3", "Turn on Data Saver in the phone's data settings. It stops most background eating in one switch.")
            TipRow("4", "Restrict background data for apps you don't use every day.")
            TipRow("5", "Play Store > Settings > Network: auto-update apps over Wi-Fi only.")
            TipRow("6", "Check TOP APPS here: the app at the top is where your MB go this cycle.")
            TipRow("7", "Watch TODAY against PER DAY. Over the daily budget? Use Wi-Fi until tomorrow.")
            TipRow("8", "Near the limit? A 500 MB bundle is 15 EGP, usually cheaper than out-of-bundle rates.")
        }
        Spacer(Modifier.height(10.dp))
        PButton("OPEN DATA SETTINGS", C.Emerald, C.Ink, Modifier.fillMaxWidth()) { openDataSettings(ctx) }
        Spacer(Modifier.height(8.dp))
        PGhostButton("OPEN WI-FI SETTINGS", C.Cyan, Modifier.fillMaxWidth()) {
            try { ctx.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) } catch (_: Throwable) {}
        }
        Spacer(Modifier.height(8.dp))
        Text("One-tap shortcut only: Android 11+ blocks apps from switching mobile data off for you without root.", color = C.Muted, fontSize = 11.sp)
    }
}

@Composable
fun AccessScreen(onCheck: () -> Unit, onDemo: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp)) {
        Spacer(Modifier.height(30.dp))
        Text("DATA METER", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 36.sp, letterSpacing = 2.sp)
        Text("KNOW WHERE YOUR MB GO.", color = C.Mint, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(22.dp))
        DCard(accent = C.Gold) {
            Text("ONE PERMISSION TO START", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 1.sp)
            Spacer(Modifier.height(8.dp))
            Text("Android keeps per-app data numbers behind Usage Access. Data Meter reads them on this phone only; nothing leaves the device.", color = C.Muted, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Text("1. Tap OPEN USAGE ACCESS", color = C.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("2. Find Data Meter in the list", color = C.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("3. Turn \"Allow usage tracking\" ON", color = C.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("4. Come back. The app checks by itself", color = C.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(14.dp))
        PButton("OPEN USAGE ACCESS", C.Emerald, C.Ink, Modifier.fillMaxWidth()) {
            try {
                ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            } catch (_: Throwable) {
                try { ctx.startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (_: Throwable) {}
            }
        }
        Spacer(Modifier.height(10.dp))
        PGhostButton("CHECK AGAIN", C.Mint, Modifier.fillMaxWidth()) { onCheck() }
        Spacer(Modifier.height(17.dp))
        Text("Just looking around? Preview with sample numbers.", color = C.Dim, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        PGhostButton("TRY WITH DEMO DATA", C.Gold, Modifier.fillMaxWidth()) { onDemo() }
    }
}
