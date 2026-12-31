package dev.appaudit.report

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import dev.appaudit.util.formatBytes
import dev.appaudit.util.formatDateRange
import dev.appaudit.util.formatDuration
import java.io.File
import java.io.FileOutputStream

/**
 * Draws the weekly "who was noisiest" share card (1080 x 1440) with plain
 * android.graphics — no network, no third-party SDK.
 */
object ReportCardRenderer {

    const val WIDTH = 1080
    const val HEIGHT = 1440

    private const val BG = "#0B1220"
    private const val CARD = "#111C33"
    private const val TEXT = "#F8FAFC"
    private const val MUTED = "#94A3B8"
    private const val FAINT = "#64748B"
    private const val ACCENT = "#5EEAD4"
    private const val ALERT = "#F87171"

    fun render(context: Context, report: WeeklyReport, labels: Map<String, String>): Bitmap {
        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor(BG))

        val pad = 72f

        // Top pill
        canvas.drawRoundRect(RectF(pad, 72f, pad + 380f, 136f), 32f, 32f, fill("#1E293B"))
        draw(canvas, "APP AUDIT · 周报", pad + 30f, 116f, 32f, ACCENT, bold = true)

        // Headline
        draw(canvas, "本周谁最吵？", pad, 270f, 86f, TEXT, bold = true)
        draw(canvas, "${formatDateRange(report.since, report.until)} · 最近 7 天", pad, 344f, 36f, MUTED)

        // Stat tiles
        val gap = 20f
        val statW = (WIDTH - pad * 2 - gap * 2) / 3f
        drawStat(canvas, pad, 404f, statW, "后台流量", formatBytes(report.totalBackgroundBytes))
        drawStat(canvas, pad + statW + gap, 404f, statW, "未打开却耗流的应用", "${report.appsWithBackgroundTraffic}")
        drawStat(canvas, pad + (statW + gap) * 2, 404f, statW, "采样覆盖率", "${report.coveragePercent}%")

        // Ranking
        val top = report.topNoisy
        if (top.isEmpty()) {
            draw(canvas, "样本还不够", pad, 700f, 56f, TEXT, bold = true)
            draw(canvas, "请开启「使用情况访问」，让 AppAudit 采样一段时间。", pad, 774f, 36f, MUTED)
            draw(canvas, "采样每小时一次，数据只保存在本机。", pad, 830f, 36f, MUTED)
        } else {
            var y = 600f
            top.forEachIndexed { index, stat ->
                drawRow(canvas, pad, y, index + 1, labels[stat.packageName] ?: stat.packageName, stat)
                y += 140f
            }
        }

        // Footer
        draw(canvas, "AppAudit · 100% 离线 · 无网络权限", pad, HEIGHT - 66f, 30f, FAINT)
        return bmp
    }

    /** Writes the card to cache and opens the system share sheet. */
    fun share(context: Context, bitmap: Bitmap) {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "appaudit-weekly-report.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "我的 AppAudit 周报——100% 离线，无网络权限。")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "分享周报"))
    }

    private fun drawStat(canvas: Canvas, x: Float, y: Float, w: Float, label: String, value: String) {
        canvas.drawRoundRect(RectF(x, y, x + w, y + 136f), 24f, 24f, fill(CARD))
        val labelPaint = textPaint(26f, MUTED)
        canvas.drawText(ellipsize(label, labelPaint, w - 40f), x + 24f, y + 48f, labelPaint)
        canvas.drawText(value, x + 24f, y + 110f, textPaint(46f, TEXT, bold = true))
    }

    private fun drawRow(canvas: Canvas, pad: Float, y: Float, rank: Int, label: String, stat: AppWeeklyStat) {
        canvas.drawRoundRect(RectF(pad, y, WIDTH - pad, y + 120f), 24f, 24f, fill(CARD))

        canvas.drawCircle(pad + 56f, y + 60f, 34f, fill(if (rank == 1) ALERT else "#334155"))
        canvas.drawText(
            "$rank", pad + 56f, y + 72f,
            textPaint(34f, TEXT, bold = true, align = Paint.Align.CENTER)
        )

        val namePaint = textPaint(42f, TEXT, bold = true)
        canvas.drawText(ellipsize(label, namePaint, WIDTH - pad * 2 - 280f), pad + 112f, y + 56f, namePaint)

        val sub = buildString {
            append(formatBytes(stat.backgroundBytes)).append(" 后台")
            if (stat.backgroundEvents > 0) append(" · ${stat.backgroundEvents} 条告警")
            if (stat.foregroundMillis > 0) append(" · 前台 ${formatDuration(stat.foregroundMillis)}")
        }
        val subPaint = textPaint(28f, MUTED)
        canvas.drawText(ellipsize(sub, subPaint, WIDTH - pad * 2 - 280f), pad + 112f, y + 98f, subPaint)

        canvas.drawText(
            "${stat.noiseScore}", WIDTH - pad - 36f, y + 76f,
            textPaint(52f, ACCENT, bold = true, align = Paint.Align.RIGHT)
        )
    }

    private fun fill(hex: String) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor(hex)
        style = Paint.Style.FILL
    }

    private fun textPaint(
        size: Float,
        hex: String,
        bold: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT,
    ): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        color = Color.parseColor(hex)
        textAlign = align
        typeface = if (bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        else Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }

    private fun draw(
        canvas: Canvas, text: String, x: Float, y: Float,
        size: Float, hex: String, bold: Boolean = false,
    ) {
        canvas.drawText(text, x, y, textPaint(size, hex, bold))
    }

    private fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String =
        TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()
}
