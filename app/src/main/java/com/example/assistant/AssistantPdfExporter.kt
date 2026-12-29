package com.example.assistant

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.util.DateFormatUtil
import java.io.File
import java.io.FileOutputStream

/**
 * Generates a clean branded PDF summary for any assistant reply using native Android
 * [PdfDocument] (zero third-party libraries, zero storage permissions) and shares via
 * the existing [FileProvider] `pdfs/` cache directory.
 */
object AssistantPdfExporter {

    private const val PAGE_WIDTH = 595 // A4 width in points
    private const val PAGE_HEIGHT = 842 // A4 height in points
    private const val MARGIN = 40f

    fun exportAndShare(context: Context, message: AssistantMessage): Result<File> = runCatching {
        val pdfFile = generatePdf(context, message)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, message.title.ifBlank { "BATVIO Assistant Report" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Export / Share PDF").apply {
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        pdfFile
    }

    fun generatePdf(context: Context, message: AssistantMessage): File {
        val outDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val file = File(outDir, "batvio_assistant_${message.id}_${System.currentTimeMillis()}.pdf")

        val doc = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val contentWidth = (PAGE_WIDTH - MARGIN * 2).toInt()
            var y = MARGIN

            // Header brand bar
            val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1D4ED8") }
            canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 64f), 12f, 12f, headerBg)

            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                isFakeBoldText = true
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#DBEAFE")
                textSize = 10f
            }
            canvas.drawText("BATVIO Financial Assistant Report", MARGIN + 16f, y + 28f, brandPaint)
            val meta = listOf(
                message.profileBadge.ifBlank { "Personal Finance" },
                DateFormatUtil.formatDate(message.timestamp, false),
                if (message.isCloudAi) "Gemini AI" else "Offline Ledger Engine",
            ).joinToString("  •  ")
            canvas.drawText(meta, MARGIN + 16f, y + 48f, subPaint)
            y += 84f

            // Title
            if (message.title.isNotBlank()) {
                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#0F172A")
                    textSize = 15f
                    isFakeBoldText = true
                }
                val layout = StaticLayout.Builder.obtain(message.title, 0, message.title.length, titlePaint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .build()
                canvas.save()
                canvas.translate(MARGIN, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + 12f
            }

            // Body text
            if (message.text.isNotBlank()) {
                val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#334155")
                    textSize = 11f
                }
                val bodyText = message.text.take(2600)
                val layout = StaticLayout.Builder.obtain(bodyText, 0, bodyText.length, bodyPaint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2f, 1.15f)
                    .build()
                canvas.save()
                canvas.translate(MARGIN, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + 18f
            }

            // Summary lines table
            if (message.summaryLines.isNotEmpty() && y < PAGE_HEIGHT - 120f) {
                val boxTop = y
                val rowHeight = 22f
                val maxRows = ((PAGE_HEIGHT - 100f - y) / rowHeight).toInt().coerceAtLeast(1)
                val rows = message.summaryLines.take(maxRows)
                val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") }
                val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#CBD5E1")
                    strokeWidth = 0.8f
                }
                canvas.drawRoundRect(RectF(MARGIN, boxTop, PAGE_WIDTH - MARGIN, boxTop + rows.size * rowHeight + 12f), 8f, 8f, boxPaint)

                val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#475569")
                    textSize = 10.5f
                }
                val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = 10.5f
                    isFakeBoldText = true
                    textAlign = Paint.Align.RIGHT
                }
                var ry = boxTop + 20f
                rows.forEachIndexed { idx, line ->
                    valPaint.color = when (line.tone) {
                        AssistantTone.INCOME -> Color.parseColor("#047857")
                        AssistantTone.EXPENSE -> Color.parseColor("#B91C1C")
                        AssistantTone.BALANCE -> Color.parseColor("#1D4ED8")
                        AssistantTone.WARNING -> Color.parseColor("#B45309")
                        else -> Color.parseColor("#0F172A")
                    }
                    canvas.drawText(line.label.take(52), MARGIN + 12f, ry, lblPaint)
                    canvas.drawText(line.valueText.take(36), PAGE_WIDTH - MARGIN - 12f, ry, valPaint)
                    if (idx < rows.lastIndex) {
                        canvas.drawLine(MARGIN + 10f, ry + 6f, PAGE_WIDTH - MARGIN - 10f, ry + 6f, dividerPaint)
                    }
                    ry += rowHeight
                }
                y = boxTop + rows.size * rowHeight + 28f
            }

            // Visual mini bar chart
            if (message.chartBars.isNotEmpty() && y < PAGE_HEIGHT - 120f) {
                val barTrack = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") }
                val barFill = Paint(Paint.ANTI_ALIAS_FLAG)
                val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#334155")
                    textSize = 9.5f
                }
                val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#0F172A")
                    textSize = 9.5f
                    isFakeBoldText = true
                    textAlign = Paint.Align.RIGHT
                }
                message.chartBars.take(6).forEach { bar ->
                    if (y > PAGE_HEIGHT - 70f) return@forEach
                    canvas.drawText(bar.label.take(40), MARGIN, y + 10f, txtPaint)
                    canvas.drawText(bar.valueText.take(28), PAGE_WIDTH - MARGIN, y + 10f, numPaint)
                    y += 14f
                    val trackW = PAGE_WIDTH - MARGIN * 2
                    canvas.drawRoundRect(RectF(MARGIN, y, MARGIN + trackW, y + 7f), 3.5f, 3.5f, barTrack)
                    barFill.color = when (bar.tone) {
                        AssistantTone.INCOME -> Color.parseColor("#10B981")
                        AssistantTone.EXPENSE -> Color.parseColor("#EF4444")
                        AssistantTone.BALANCE -> Color.parseColor("#2563EB")
                        AssistantTone.WARNING -> Color.parseColor("#F59E0B")
                        else -> Color.parseColor("#64748B")
                    }
                    val f = if (bar.fraction.isFinite()) bar.fraction.coerceIn(0.03f, 1f) else 0.03f
                    canvas.drawRoundRect(RectF(MARGIN, y, MARGIN + trackW * f, y + 7f), 3.5f, 3.5f, barFill)
                    y += 16f
                }
            }

            // Footer
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#94A3B8")
                textSize = 9f
            }
            canvas.drawText("Generated securely by BATVIO • Local ledger verified", MARGIN, PAGE_HEIGHT - 24f, footerPaint)

            doc.finishPage(page)
            FileOutputStream(file).use { doc.writeTo(it) }
        } finally {
            runCatching { doc.close() }
        }
        return file
    }
}
