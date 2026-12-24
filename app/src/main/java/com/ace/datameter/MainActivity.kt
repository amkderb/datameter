package com.ace.datameter

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var resumeTick by mutableStateOf(0)

    override fun onResume() {
        super.onResume()
        resumeTick += 1
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MeterRoot(resumeTick) }
    }
}

@Composable
fun MeterRoot(resumeTick: Int) {
    val ctx = LocalContext.current.applicationContext
    val app = remember { MeterApp(ctx) }
    val scope = rememberCoroutineScope()
    val rev = app.rev
    var access by remember { mutableStateOf(UsageRepo.hasAccess(ctx)) }
    var demoFromAccess by remember { mutableStateOf(false) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } catch (_: Throwable) {
            }
        }
        if (app.liveNotif) MeterService.start(ctx)
        try {
            Reminders.sync(ctx, app)
        } catch (_: Throwable) {
        }
    }

    LaunchedEffect(resumeTick) {
        access = UsageRepo.hasAccess(ctx)
        if (access || app.demo) scope.launch { app.refreshNow() }
    }

    LaunchedEffect(Unit) { Eggs.timeCheck(app) }

    Box(Modifier.fillMaxSize().background(C.Bg)) {
        if (!access && !app.demo && !demoFromAccess) {
            AccessScreen(
                onCheck = { access = UsageRepo.hasAccess(ctx) },
                onDemo = {
                    app.toggleDemo(true)
                    Eggs.fire(app, "demo_on")
                    demoFromAccess = true
                    scope.launch { app.refreshNow() }
                }
            )
        } else {
            MainShell(app)
        }
        EggOverlay()
    }
}

@Composable
fun MainShell(app: MeterApp) {
    val rev = app.rev
    var tab by remember { mutableStateOf(0) }
    var mode by remember { mutableStateOf(0) }
    var sub by remember { mutableStateOf("") }

    BackHandler(enabled = sub.isNotEmpty()) { sub = "" }
    BackHandler(enabled = sub.isEmpty() && tab != 0) { tab = 0 }
    LaunchedEffect(tab, sub) { app.refreshNow() }

    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (sub == "tips") {
                TipsScreen(app) { sub = "" }
            } else if (sub == "eggs") {
                EggLogScreen(app) { sub = "" }
            } else {
                val onMode: (Int) -> Unit = { m ->
                    if (m != mode) {
                        when (m) {
                            1 -> Eggs.fire(app, "mode_wifi")
                            2 -> Eggs.fire(app, "mode_both")
                        }
                        mode = m
                    }
                }
                when (tab) {
                    0 -> MeterScreen(app, mode, onMode) { sub = "tips" }
                    1 -> AppsScreen(app, mode, onMode)
                    2 -> HistoryScreen(app)
                    else -> MoreScreen(app, { sub = "tips" }, { sub = "eggs" })
                }
            }
        }
        if (sub.isEmpty()) BottomNav(tab) { newTab ->
            if (newTab != tab) {
                when (newTab) {
                    1 -> Eggs.fire(app, "tab_apps")
                    2 -> Eggs.fire(app, "tab_history")
                    3 -> Eggs.fire(app, "tab_more")
                    0 -> Eggs.fire(app, "tab_meter")
                }
                tab = newTab
            }
        }
    }
}
