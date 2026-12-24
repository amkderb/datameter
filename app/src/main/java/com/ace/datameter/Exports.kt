package com.ace.datameter

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

object Exports {
    private fun dir(ctx: Context): File = File(ctx.filesDir, "exports").apply { mkdirs() }

    fun exportCsv(app: MeterApp): File? {
        return try {
            val f = File(dir(app.appCtx), "datameter-usage-" + dayKey(System.currentTimeMillis()) + ".csv")
            val sb = StringBuilder("date,mobile_mb,wifi_mb\n")
            for (k in app.daily.keys.sorted()) {
                val v = app.daily[k] ?: continue
                sb.append(k).append(',')
                    .append(String.format(Locale.US, "%.2f", v.first / 1048576.0)).append(',')
                    .append(String.format(Locale.US, "%.2f", v.second / 1048576.0)).append('\n')
            }
            f.writeText(sb.toString())
            f
        } catch (_: Throwable) {
            null
        }
    }

    fun exportAppsCsv(app: MeterApp): File? {
        return try {
            val f = File(dir(app.appCtx), "datameter-apps-" + dayKey(System.currentTimeMillis()) + ".csv")
            val sb = StringBuilder("app,package,mobile_mb,wifi_mb,total_mb\n")
            val sorted = app.apps.sortedByDescending { it.mobile + it.wifi }
            for (a in sorted) {
                sb.append(csv(a.name)).append(',')
                    .append(csv(a.pkg)).append(',')
                    .append(String.format(Locale.US, "%.2f", a.mobile / 1048576.0)).append(',')
                    .append(String.format(Locale.US, "%.2f", a.wifi / 1048576.0)).append(',')
                    .append(String.format(Locale.US, "%.2f", (a.mobile + a.wifi) / 1048576.0)).append('\n')
            }
            f.writeText(sb.toString())
            f
        } catch (_: Throwable) {
            null
        }
    }

    fun exportCyclesCsv(app: MeterApp): File? {
        return try {
            val f = File(dir(app.appCtx), "datameter-cycles-" + dayKey(System.currentTimeMillis()) + ".csv")
            val now = System.currentTimeMillis()
            val c0 = cycleFor(now, app.renewDay)
            val list = ArrayList<Cycle>()
            var cc = c0
            for (i in 0 until 12) {
                list.add(cc)
                cc = prevCycle(cc, app.renewDay)
            }
            list.reverse()
            val sb = StringBuilder("cycle_start,cycle_end,mobile_mb,wifi_mb,total_mb,plan_mb\n")
            for (cy in list) {
                val p = cycleBytes(app.daily, cy)
                sb.append(dayKey(cy.start)).append(',')
                    .append(dayKey(cy.end)).append(',')
                    .append(String.format(Locale.US, "%.2f", p.first / 1048576.0)).append(',')
                    .append(String.format(Locale.US, "%.2f", p.second / 1048576.0)).append(',')
                    .append(String.format(Locale.US, "%.2f", (p.first + p.second) / 1048576.0)).append(',')
                    .append(app.quotaMb).append('\n')
            }
            f.writeText(sb.toString())
            f
        } catch (_: Throwable) {
            null
        }
    }

    private fun csv(s: String): String {
        return if (s.contains(',') || s.contains('"')) "\"" + s.replace("\"", "\"\"") + "\"" else s
    }

    fun exportBackup(app: MeterApp): File? {
        return try {
            val f = File(dir(app.appCtx), "datameter-backup-" + dayKey(System.currentTimeMillis()) + ".json")
            f.writeText(app.stateJson().toString(2))
            f
        } catch (_: Throwable) {
            null
        }
    }

    fun shareFile(ctx: Context, f: File, mime: String) {
        try {
            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
            val i = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(i, "Share Data Meter export").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Throwable) {
        }
    }

    fun shareSummary(ctx: Context, text: String) {
        try {
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            ctx.startActivity(Intent.createChooser(i, "Share Data Meter summary").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Throwable) {
        }
    }

    fun shareText(ctx: Context, text: String) {
        try {
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            ctx.startActivity(Intent.createChooser(i, "Share with Pally").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Throwable) {
        }
    }
}
