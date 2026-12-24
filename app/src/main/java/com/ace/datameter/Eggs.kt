package com.ace.datameter

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class Egg(val id: String, val hint: String, val tag: String, val title: String)

object EggUi {
    var banner by mutableStateOf<String?>(null)
    var bannerAt by mutableStateOf(0L)
}

object Eggs {
    private val catalog = ArrayList<Egg>()
    private val byEvent = HashMap<String, MutableList<String>>()

    private fun add(event: String, title: String, vararg hints: String) {
        var n = byEvent[event]?.size ?: 0
        for (h in hints) {
            n += 1
            val id = event + "_" + n
            catalog.add(Egg(id, h, event, title))
            byEvent.getOrPut(event) { ArrayList() }.add(id)
        }
    }

    init {
        // title and ring taps
        add("tap_title", "Title Tap", "The title is listening", "Two taps on DATA METER", "Three taps on the title", "Four taps on the title", "Five taps: the System notices", "Six taps on the title", "Seven taps on the title", "Eight taps on the title", "Nine taps on the title", "Ten taps: the System wakes", "Twelve taps on the title", "Fifteen taps: eye of the meter", "Twenty taps: rank SS")
        add("tap_ring", "Ring Tap", "The ring can feel that", "Tap the ring twice", "Three taps on the ring", "Four taps on the ring", "Five taps on the ring", "Six taps on the ring", "Seven taps on the ring", "Eight taps on the ring", "Nine taps on the ring", "Ten taps on the ring")
        // tabs
        add("tab_apps", "Apps Gate", "Open the APPS tab", "APPS twice", "APPS five times", "APPS ten times", "APPS twenty times")
        add("tab_history", "History Gate", "Open HISTORY", "HISTORY twice", "HISTORY five times", "HISTORY ten times")
        add("tab_more", "More Gate", "Open MORE settings", "MORE twice", "MORE five times", "MORE ten times")
        add("tab_meter", "Meter Gate", "Back to the METER tab", "METER twice", "METER ten times")
        // network tabs
        add("mode_wifi", "Wi-Fi Switch", "Switch to WI-FI", "WI-FI twice", "WI-FI five times")
        add("mode_both", "Both Switch", "Switch to BOTH", "BOTH twice", "BOTH five times")
        // sync
        add("sync", "Sync Press", "Press SYNC", "Press SYNC twice", "Press SYNC three times", "Press SYNC five times", "Press SYNC ten times", "Press SYNC twenty times")
        // bundles
        add("bundle_add", "Bundle Added", "Add the 500 MB bundle", "Add the 500 MB bundle twice", "Add it three times", "Add it five times", "Add it ten times")
        add("bundle_24h", "One Day Bundle", "Add the 24 hour bundle", "Add the 24 hour bundle twice")
        add("bundle_remove", "Bundle Removed", "Remove a bundle", "Remove two bundles", "Remove three bundles")
        add("bundle_custom", "Custom Bundle", "Add a custom bundle", "Add a second custom bundle", "Add a third custom bundle")
        // app limits and app detail
        add("limit_set", "App Limit", "Set an app alert limit", "Set a second app limit", "Set a third app limit", "Set a fifth app limit", "Set a tenth app limit")
        add("limit_remove", "Limit Removed", "Remove an app limit", "Remove a second app limit")
        add("app_detail", "App Detail", "Open an app's detail screen", "Open app detail twice", "Open app detail five times", "Open app detail ten times")
        // exports and sharing
        add("csv", "CSV Export", "Tap EXPORT CSV", "Export CSV twice", "Export CSV three times")
        add("apps_csv", "Apps CSV", "Tap APPS CSV", "Apps CSV twice", "Apps CSV three times")
        add("cycles_csv", "Cycles CSV", "Tap CYCLES CSV", "Cycles CSV twice")
        add("backup", "Backup", "Tap BACKUP JSON", "Back up twice")
        add("restore_ok", "Restore", "Restore a backup", "Restore a second backup")
        add("share_summary", "Summary Share", "Tap SHARE SUMMARY", "Share the summary twice")
        add("ask_pally", "Ask Pally", "Tap ASK PALLY ABOUT MY DATA", "Ask Pally twice")
        // tips
        add("tips", "Tips Gate", "Open WHAT USES DATA", "Open the tips twice", "Open the tips three times")
        // settings toggles
        add("demo_on", "Demo On", "Turn demo data on", "Turn demo data on twice", "Turn demo data on three times")
        add("demo_off", "Demo Off", "Turn demo data off")
        add("live_off", "Live Switch", "Turn the live notification off", "Flip live again", "Flip live a third time")
        add("light_on", "Light Mode", "Turn the light theme on", "Light theme twice")
        add("light_off", "Dark Mode", "Back to the dark theme", "Dark theme twice")
        add("lowdata_on", "Low-Data Mode", "Turn low-data mode on", "Low-data mode twice")
        add("lowdata_off", "Low-Data Off", "Turn low-data mode off")
        // plan editing
        add("quick_edit", "Plan Quick Edit", "Tap SET DATA LIMIT", "Open quick edit twice", "Open quick edit three times")
        add("plan_saved", "Plan Saved", "Save the plan", "Save the plan twice")
        // cards tapped
        add("forecast_tap", "Forecast Tap", "Tap the forecast card", "Tap the forecast twice", "Tap the forecast three times")
        add("report_tap", "Report Tap", "Tap the cycle report", "Tap the report twice")
        add("week_tap", "Week Compare", "Tap the week comparison card")
        add("hours_tap", "Hour Heat", "Tap the hour heatmap", "Tap the heatmap twice")
        // egg hunt itself
        add("egg_hint", "Today's Hint", "Tap today's hint", "Tap today's hint twice", "Tap today's hint three times")
        add("eggs_log", "Egg Log", "Open the egg log", "Open the egg log twice", "Open the egg log three times")
        // time of day
        add("morning", "Early Bird", "Open Data Meter in the early morning", "Early morning again")
        add("night", "Night Owl", "Open Data Meter late at night", "Late night again")
        add("friday", "Friday", "Open Data Meter on a Friday")
        add("weekend", "Weekend", "Open Data Meter on a weekend")
        add("day1", "Day One", "Open Data Meter on the 1st of a month")
        add("day10", "Renewal Zone", "Open Data Meter on the 10th")
        add("day28", "Day 28", "Open Data Meter on the 28th")
        // 1.4 additions
        add("report_card", "Report Card", "Share the cycle report card", "Share the report card twice")
        add("week7_apps", "Week Apps", "Check the last 7 days apps", "Check the last 7 days twice")
        add("bundle_left", "Bundle Left", "Tap the bundles left line", "Tap the bundles left line twice")
        add("lowdata_suggest", "Low-Data Nudge", "See the low-data suggestion card", "See the suggestion card twice")
        add("wifi_proj", "Wi-Fi Pace", "Tap the Wi-Fi projection", "Tap the Wi-Fi projection twice")
        add("both_saved", "Wi-Fi Free", "Tap the BOTH card Wi-Fi line", "Tap the BOTH card line twice")
        // 1.5 additions
        add("calc_tap", "Calculator Tap", "Tap the bundle calculator", "Tap the bundle calculator twice")
        add("calc_add", "Calculator Add", "Use the bundle calculator's add button")
        add("range30", "30 Days", "Switch History to 30 days", "Switch History to 30 days again")
        add("app30", "App 30 Days", "Open an app's last 30 days", "Open app 30 days twice")
        add("reminder_test", "Budget Nudge", "Send the daily budget reminder now", "Send it twice")
        add("carrier_preset", "Carrier Preset", "Tap a carrier preset", "Tap a carrier preset twice")
        add("auto_low_on", "Auto Low-Data", "Turn auto low-data at 90% on", "Auto low-data twice")
        add("auto_low_off", "Auto Low Off", "Turn auto low-data off")
        add("daily_rem_on", "Daily Reminder", "Turn the daily budget reminder on", "Daily reminder twice")
        add("daily_rem_off", "Reminder Off", "Turn the daily reminder off")
        add("weekly_switch", "Weekly Switch", "Turn the weekly report on", "Weekly report switch twice")
        add("weekly_send", "Weekly Report", "Send the weekly report", "Send the weekly report twice")
        add("limit_suggest", "Limit Suggested", "Tap the suggested app limit", "Tap the suggested limit twice")
    }

    val all: List<Egg> get() = catalog
    val total: Int get() = catalog.size
    fun num(egg: Egg): Int = catalog.indexOf(egg) + 1
    fun foundCount(store: MeterApp): Int = catalog.count { store.eggsFound.containsKey(it.id) }

    private val lines = listOf(
        "Hidden clause unlocked. The System approves.",
        "You found something nobody told you about.",
        "A tiny gate opened and closed behind you.",
        "The shadows noticed that.",
        "Bonus quest complete. No reward but this.",
        "SYSTEM: curiosity stat +1",
        "The System logs this and tells no one.",
        "That is one secret scratched off the list.",
        "A ripple in the ink.",
        "Shadow soldiers applaud quietly.",
        "Achievement inscribed in small print.",
        "The gate was always open.",
        "You looked closely. Rare skill.",
        "The System keeps a private ledger."
    )

    fun fire(store: MeterApp, event: String): Boolean {
        val list = byEvent[event] ?: return false
        val next = list.firstOrNull { !store.eggsFound.containsKey(it) } ?: return false
        store.eggsFound = store.eggsFound + (next to System.currentTimeMillis())
        store.save()
        EggUi.banner = lines[(next.hashCode() and 0x7FFFFFFF) % lines.size]
        EggUi.bannerAt = System.currentTimeMillis()
        store.rev += 1
        return true
    }

    fun timeCheck(store: MeterApp) {
        val c = Calendar.getInstance()
        val h = c.get(Calendar.HOUR_OF_DAY)
        val dow = c.get(Calendar.DAY_OF_WEEK)
        val d = c.get(Calendar.DAY_OF_MONTH)
        if (h in 4..7) fire(store, "morning")
        if (h >= 22 || h < 4) fire(store, "night")
        if (dow == Calendar.FRIDAY) fire(store, "friday")
        if (dow == Calendar.SATURDAY || dow == Calendar.SUNDAY) fire(store, "weekend")
        if (d == 1) fire(store, "day1")
        if (d == 10) fire(store, "day10")
        if (d == 28) fire(store, "day28")
    }

    fun dailyHint(store: MeterApp): String {
        val unfound = catalog.filter { !store.eggsFound.containsKey(it.id) }
        if (unfound.isEmpty()) return "All eggs found. The System has nothing left to hide."
        val c = Calendar.getInstance()
        val day = c.get(Calendar.DAY_OF_YEAR) + c.get(Calendar.YEAR) * 366
        return unfound[day % unfound.size].hint
    }
}

fun eggDateLabel(ms: Long): String = SimpleDateFormat("d MMM", Locale.US).format(Date(ms))

@Composable
fun EggOverlay() {
    val msg = EggUi.banner
    if (msg != null) {
        LaunchedEffect(EggUi.bannerAt) {
            delay(2800)
            EggUi.banner = null
        }
        Box(Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Card)
                    .border(1.5.dp, C.Gold, RoundedCornerShape(14.dp)).padding(14.dp)
            ) {
                Text("[SYSTEM]", color = C.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(4.dp))
                Text(msg, color = C.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun EggLogScreen(store: MeterApp, onBack: () -> Unit) {
    val rev = store.rev
    LaunchedEffect(Unit) { Eggs.fire(store, "eggs_log") }
    Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            PGhostButton("← BACK", C.Mint) { onBack() }
            Spacer(Modifier.width(10.dp))
            Text("EGG LOG", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            Text(Eggs.foundCount(store).toString() + "/" + Eggs.total, color = C.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            "Hidden eggs found by tapping, exploring and just using the app. Found ones are scratched off; the rest stay as ??? slots. Today's hint sits in MORE.",
            color = C.Muted, fontSize = 11.sp, modifier = Modifier.padding(vertical = 8.dp)
        )
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(Eggs.all) { e ->
                val at = store.eggsFound[e.id]
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (at != null) C.Card2 else C.Card)
                        .border(1.dp, if (at != null) C.Gold.copy(alpha = 0.6f) else C.Border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "#" + Eggs.num(e).toString().padStart(3, '0'),
                        color = C.Dim, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(42.dp)
                    )
                    Column(Modifier.weight(1f)) {
                        if (at != null) {
                            Text("✓ " + e.title, color = C.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("found " + eggDateLabel(at), color = C.Muted, fontSize = 10.sp)
                        } else {
                            Text("???", color = C.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}
