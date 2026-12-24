package com.ace.datameter

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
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

    fun exportReportCard(app: MeterApp): File? {
        return try {
            val w = 1080
            val h = 1350
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val cv = Canvas(bmp)
            val bg = Paint()
            bg.color = Color.parseColor("#050B18")
            cv.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)

            fun txt(s: String, x: Float, y: Float, size: Float, col: String, serif: Boolean = false, bold: Boolean = true) {
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                p.color = Color.parseColor(col)
                p.textSize = size
                val st = if (bold) Typeface.BOLD else Typeface.NORMAL
                p.typeface = if (serif) Typeface.create(Typeface.SERIF, st) else Typeface.create(Typeface.DEFAULT, st)
                cv.drawText(s, x, y, p)
            }

            val frame = Paint()
            frame.color = Color.parseColor("#F4C95D")
            frame.style = Paint.Style.STROKE
            frame.strokeWidth = 6f
            cv.drawRect(24f, 24f, (w - 24).toFloat(), (h - 24).toFloat(), frame)

            val now = System.currentTimeMillis()
            val c = app.cycle(now)
            val total = app.totalQuotaMb(now).toDouble()
            val used = app.usedMobileMb()
            val left = maxOf(0.0, total - used)
            val pct = if (total > 0) (used / total * 100.0).toInt() else 0
            val budget = left / daysLeftInCycle(c.end, now)
            val rank = cycleRank(used, app.quotaMb.toDouble(), c, now)
            val top = app.apps.maxByOrNull { it.mobile }?.name ?: "-"

            txt("DATA METER", 76f, 160f, 76f, "#F4C95D", serif = true)
            txt("CYCLE REPORT", 76f, 222f, 32f, "#34D399")
            txt(cycleLabel(c), 76f, 274f, 30f, "#8CA3BF", bold = false)
            txt(fmtMb(used), 76f, 480f, 150f, "#EAF4FF", serif = true)
            txt("of " + fmtMb(total) + " mobile used", 76f, 540f, 40f, "#8CA3BF", bold = false)

            val barBg = Paint()
            barBg.color = Color.parseColor("#1F3B60")
            cv.drawRoundRect(76f, 596f, (w - 76).toFloat(), 626f, 15f, 15f, barBg)
            val frac = if (total > 0) (used / total).coerceIn(0.0, 1.0) else 0.0
            if (frac > 0.0) {
                val barFg = Paint()
                barFg.color = Color.parseColor(if (frac >= 1.0) "#EF4444" else if (frac >= 0.9) "#F97316" else "#10B981")
                cv.drawRoundRect(76f, 596f, 76f + ((w - 152) * frac).toFloat(), 626f, 15f, 15f, barFg)
            }
            txt(pct.toString() + "% used · rank " + rank, 76f, 690f, 46f, "#F4C95D")
            txt("LEFT " + fmtMb(left) + "   ·   SAFE " + fmtMb(budget) + " A DAY", 76f, 760f, 34f, "#EAF4FF")
            txt("WI-FI THIS CYCLE " + fmtMb(app.usedWifiMb()), 76f, 840f, 34f, "#22D3EE")
            txt("TOP APP " + top, 76f, 920f, 34f, "#EAF4FF")
            txt("BUNDLES LEFT " + fmtMb(app.bundleLeftMb(now).toDouble()) + " OF " + fmtMb(app.bundleMb(now).toDouble()), 76f, 1000f, 34f, "#34D399")
            txt("Position " + rankLabel(rank), 76f, 1120f, 28f, "#8CA3BF", bold = false)
            txt("Data Meter · offline · made on this phone", 76f, 1260f, 26f, "#4B6584", bold = false)

            val f = File(dir(app.appCtx), "datameter-report-" + dayKey(now) + ".png")
            f.outputStream().use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
            bmp.recycle()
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
