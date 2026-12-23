package com.ace.datameter

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MeterService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Notifier.ensureChannels(this)
        try {
            startForeground(Notifier.LIVE_ID, Notifier.live(this, MeterApp(applicationContext)))
        } catch (_: Throwable) {
            try {
                MeterService.stop(this)
            } catch (_: Throwable) {
            }
        }
        scope.launch {
            while (isActive) {
                try {
                    val a = MeterApp(applicationContext)
                    if (a.liveNotif) {
                        a.refreshNow()
                        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        nm.notify(Notifier.LIVE_ID, Notifier.live(applicationContext, a))
                    } else {
                        break
                    }
                } catch (_: Throwable) {
                }
                delay(60000L)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun start(ctx: Context) {
            try {
                val i = Intent(ctx, MeterService::class.java)
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
            } catch (_: Throwable) {
            }
        }

        fun stop(ctx: Context) {
            try {
                ctx.stopService(Intent(ctx, MeterService::class.java))
            } catch (_: Throwable) {
            }
        }
    }
}
