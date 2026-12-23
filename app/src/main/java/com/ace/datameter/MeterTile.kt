package com.ace.datameter

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class MeterTile : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        update()
    }

    @Suppress("DEPRECATION")
    override fun onClick() {
        super.onClick()
        try {
            val i = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            if (Build.VERSION.SDK_INT >= 34) {
                val pi = PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                startActivityAndCollapse(pi)
            } else {
                startActivityAndCollapse(i)
            }
        } catch (_: Throwable) {
        }
    }

    private fun update() {
        try {
            val t = qsTile ?: return
            val p = getSharedPreferences("datameter_snap", Context.MODE_PRIVATE)
            val pct = p.getString("pct", "—") ?: "—"
            val left = p.getString("left", "—") ?: "—"
            t.label = "Data " + pct
            if (Build.VERSION.SDK_INT >= 29) {
                t.subtitle = left + " left"
            }
            t.state = if (p.getInt("bar", 0) >= 90) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
            t.updateTile()
        } catch (_: Throwable) {
        }
    }

    companion object {
        fun refresh(ctx: Context) {
            try {
                TileService.requestListeningState(ctx, ComponentName(ctx, MeterTile::class.java))
            } catch (_: Throwable) {
            }
        }
    }
}
