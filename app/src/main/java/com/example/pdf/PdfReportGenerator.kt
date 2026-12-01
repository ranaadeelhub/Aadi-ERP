package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.db.AccountEntity
import com.example.data.db.CategoryEntity
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.data.repo.BalanceSnapshot
import com.example.data.repo.FinanceAnalytics
import com.example.data.repo.MemberStatementEntry
import com.example.data.repo.MemberStatementReport
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TransactionReceiptData(
    val transaction: TransactionEntity,
    val receiptNumber: String,
    val account: AccountEntity?,
    val toAccount: AccountEntity?,
    val category: CategoryEntity?,
    val memberNames: List<String>,
    val balanceSnapshot: BalanceSnapshot?,
    val currencyCode: String,
    val isUrdu: Boolean,
    val generatedAtMillis: Long = System.currentTimeMillis(),
) {
    companion object {
        fun buildReceiptNumber(tx: TransactionEntity): String {
            val year = SimpleDateFormat("yyyy", Locale.US).format(Date(tx.timestamp))
            return "RCP-$year-${tx.id.toString().padStart(6, '0')}"
        }
    }
}

object PdfReportGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_X * 2f

    private fun pdfDir(context: Context): File =
        File(context.cacheDir, "pdfs").apply { mkdirs() }

    private fun loadTypeface(context: Context, isUrdu: Boolean, bold: Boolean = false): Typeface {
        val fontRes = if (isUrdu) R.font.noto_naskh_arabic else R.font.plus_jakarta_sans
        val base = runCatching { ResourcesCompat.getFont(context, fontRes) }.getOrNull() ?: Typeface.SANS_SERIF
        return if (bold) Typeface.create(base, Typeface.BOLD) else base
    }

    private fun loadMonoTypeface(context: Context, bold: Boolean = false): Typeface {
        val base = runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono) }.getOrNull() ?: Typeface.MONOSPACE
        return if (bold) Typeface.create(base, Typeface.BOLD) else base
    }

    fun generateTransactionReceiptPdf(context: Context, data: TransactionReceiptData): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val isUrdu = data.isUrdu
        val tx = data.transaction
        val bodyFont = loadTypeface(context, isUrdu, bold = false)
        val boldFont = loadTypeface(context, isUrdu, bold = true)
        val monoFont = loadMonoTypeface(context, bold = true)

        val bgWhite = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgWhite)

        val emerald = Color.rgb(15, 92, 77)
        val slate900 = Color.rgb(15, 23, 42)
        val slate600 = Color.rgb(71, 85, 105)
        val borderGray = Color.rgb(226, 232, 240)
        val tintSurface = Color.rgb(244, 247, 246)

        val headerFill = Paint().apply { color = emerald; style = Paint.Style.FILL }
        val cardFill = Paint().apply { color = tintSurface; style = Paint.Style.FILL }
        val strokePaint = Paint().apply { color = borderGray; style = Paint.Style.STROKE; strokeWidth = 1f }

        // Top institutional banner
        var y = 32f
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 76f), 10f, 10f, headerFill)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = boldFont
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 255, 255, 255)
            textSize = 11f
            typeface = bodyFont
        }
        val rightHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10f
            typeface = monoFont
            textAlign = Paint.Align.RIGHT
        }

        canvas.drawText("Aadi-ERP", MARGIN_X + 18f, y + 32f, brandPaint)
        canvas.drawText(
            if (isUrdu) "سرکاری لین دین کی رسید" else "OFFICIAL TRANSACTION RECEIPT",
            MARGIN_X + 18f,
            y + 52f,
            subtitlePaint
        )
        canvas.drawText(data.receiptNumber, PAGE_WIDTH - MARGIN_X - 18f, y + 32f, rightHeaderPaint)
        canvas.drawText("TX #${tx.id}", PAGE_WIDTH - MARGIN_X - 18f, y + 50f, rightHeaderPaint.apply { textSize = 9.5f })

        y += 96f

        // Highlight Amount Card
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 78f), 10f, 10f, cardFill)
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 78f), 10f, 10f, strokePaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate600
            textSize = 10.5f
            typeface = boldFont
        }
        val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emerald
            textSize = 24f
            typeface = monoFont
        }
        val (typeEn, typeUr) = FinanceAnalytics.transactionTypeLabels(tx.type)
        val typeText = if (isUrdu) typeUr else typeEn

        canvas.drawText(if (isUrdu) "کل رقم ($typeText)" else "AMOUNT ($typeText)", MARGIN_X + 18f, y + 24f, labelPaint)
        canvas.drawText(MoneyFormat.format(tx.amountMinor, data.currencyCode), MARGIN_X + 18f, y + 56f, amountPaint)
        if (tx.transferFeeMinor > 0L) {
            val feePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = slate600
                textSize = 9.5f
                typeface = bodyFont
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(
                "Fee: ${MoneyFormat.format(tx.transferFeeMinor, data.currencyCode)}",
                PAGE_WIDTH - MARGIN_X - 18f,
                y + 54f,
                feePaint
            )
        }

        y += 98f

        // Key-value receipt details
        val rows = mutableListOf<Pair<String, String>>()
        rows.add((if (isUrdu) "رسید نمبر" else "Receipt Number") to data.receiptNumber)
        rows.add((if (isUrdu) "ٹرانزیکشن آئی ڈی" else "Transaction ID") to "#TX-${tx.id}")
        if (tx.transferReference.isNotBlank()) {
            rows.add((if (isUrdu) "منتقلی ریفرنس" else "Transfer Reference") to tx.transferReference)
        } else if (tx.reference.isNotBlank()) {
            rows.add((if (isUrdu) "ریفرنس نمبر" else "Reference") to tx.reference)
        }
        rows.add((if (isUrdu) "تاریخ اور وقت" else "Date & Time") to DateFormatUtil.formatDateTime(tx.timestamp, isUrdu))
        val accountLabel = buildString {
            append(data.account?.name ?: "Account #${tx.accountId}")
            val bank = data.account?.bankName.orEmpty()
            if (bank.isNotBlank()) append(" ($bank)")
        }
        rows.add(
            (if (tx.type == TransactionType.TRANSFER) {
                if (isUrdu) "کس کھاتے سے" else "Source Account"
            } else {
                if (isUrdu) "کھاتہ" else "Account"
            }) to accountLabel
        )
        if (data.toAccount != null) {
            val destLabel = buildString {
                append(data.toAccount.name)
                if (data.toAccount.bankName.isNotBlank()) append(" (${data.toAccount.bankName})")
            }
            rows.add((if (isUrdu) "کس کھاتے میں" else "Destination Account") to destLabel)
        }
        if (data.category != null) {
            rows.add((if (isUrdu) "کیٹیگری" else "Category") to if (isUrdu) data.category.nameUrdu else data.category.name)
        }
        rows.add(
            (if (isUrdu) "خاندان کا فرد" else "Family Member") to
                if (data.memberNames.isNotEmpty()) data.memberNames.joinToString(", ") else (if (isUrdu) "گھریلو / عمومی" else "General / N/A")
        )
        rows.add((if (isUrdu) "لین دین کی قسم" else "Transaction Type") to typeText)
        val method = tx.paymentMethod.ifBlank {
            data.account?.type?.let { if (isUrdu) it.labelUr else it.labelEn } ?: "Account"
        }
        rows.add((if (isUrdu) "ادائیگی کا طریقہ" else "Payment Method") to method)

        data.balanceSnapshot?.let { snap ->
            rows.add(
                (if (isUrdu) "پچھلا بیلنس" else "Previous Balance") to
                    MoneyFormat.format(snap.previousBalanceMinor, data.currencyCode)
            )
            rows.add(
                (if (isUrdu) "اپ ڈیٹ شدہ بیلنس" else "Updated Balance") to
                    MoneyFormat.format(snap.updatedBalanceMinor, data.currencyCode)
            )
            if (snap.destPreviousBalanceMinor != null && snap.destUpdatedBalanceMinor != null && data.toAccount != null) {
                rows.add(
                    "${data.toAccount.name} (${if (isUrdu) "پہلے -> بعد" else "Prev -> New"})" to
                        "${MoneyFormat.format(snap.destPreviousBalanceMinor, data.currencyCode)} -> ${MoneyFormat.format(snap.destUpdatedBalanceMinor, data.currencyCode)}"
                )
            }
        }

        val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate600
            textSize = 10.5f
            typeface = bodyFont
        }
        val valTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900
            textSize = 10.5f
            typeface = boldFont
        }
        val dividerPaint = Paint().apply { color = borderGray; strokeWidth = 0.8f }

        for ((k, v) in rows) {
            val valLayout = StaticLayout.Builder.obtain(v, 0, v.length, valTextPaint, (CONTENT_WIDTH * 0.56f).toInt())
                .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
                .build()
            val rowH = maxOf(22f, valLayout.height + 12f)
            canvas.drawText(k, MARGIN_X + 6f, y + 14f, keyPaint)
            canvas.save()
            canvas.translate(MARGIN_X + CONTENT_WIDTH * 0.44f, y + 3f)
            valLayout.draw(canvas)
            canvas.restore()
            canvas.drawLine(MARGIN_X, y + rowH, PAGE_WIDTH - MARGIN_X, y + rowH, dividerPaint)
            y += rowH + 4f
        }

        // Description / Notes Box
        y += 8f
        val noteTitle = if (isUrdu) "تفصیل / نوٹ" else "DESCRIPTION / NOTES"
        canvas.drawText(noteTitle, MARGIN_X + 4f, y + 12f, labelPaint)
        y += 18f
        val noteContent = tx.note.ifBlank { "-" }
        val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900
            textSize = 11f
            typeface = bodyFont
        }
        val noteLayout = StaticLayout.Builder.obtain(noteContent, 0, noteContent.length, notePaint, (CONTENT_WIDTH - 24f).toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .build()
        val noteBoxHeight = maxOf(44f, noteLayout.height + 20f)
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + noteBoxHeight), 8f, 8f, cardFill)
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + noteBoxHeight), 8f, 8f, strokePaint)
        canvas.save()
        canvas.translate(MARGIN_X + 12f, y + 10f)
        noteLayout.draw(canvas)
        canvas.restore()

        // Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate600
            textSize = 9f
            typeface = bodyFont
        }
        canvas.drawLine(MARGIN_X, PAGE_HEIGHT - 56f, PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 56f, dividerPaint)
        canvas.drawText(
            "Generated by Aadi-ERP • ${DateFormatUtil.formatDateTime(data.generatedAtMillis, isUrdu)}",
            MARGIN_X,
            PAGE_HEIGHT - 36f,
            footerPaint
        )
        canvas.drawText(
            "Offline Verified Record",
            PAGE_WIDTH - MARGIN_X,
            PAGE_HEIGHT - 36f,
            footerPaint.apply { textAlign = Paint.Align.RIGHT }
        )

        doc.finishPage(page)
        val outFile = File(pdfDir(context), "receipt_${data.receiptNumber}.pdf")
        FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        doc.close()
        return outFile
    }

    fun generateMemberStatementPdf(
        context: Context,
        report: MemberStatementReport,
        currencyCode: String,
        isUrdu: Boolean,
    ): File {
        val doc = PdfDocument()
        val bodyFont = loadTypeface(context, isUrdu, bold = false)
        val boldFont = loadTypeface(context, isUrdu, bold = true)
        val monoFont = loadMonoTypeface(context, bold = true)

        val emerald = Color.rgb(15, 92, 77)
        val slate900 = Color.rgb(15, 23, 42)
        val slate600 = Color.rgb(71, 85, 105)
        val borderGray = Color.rgb(220, 226, 232)
        val tintSurface = Color.rgb(245, 248, 247)
        val greenInk = Color.rgb(21, 128, 61)
        val redInk = Color.rgb(185, 28, 28)

        val bgWhite = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
        val headerFill = Paint().apply { color = emerald; style = Paint.Style.FILL }
        val cardFill = Paint().apply { color = tintSurface; style = Paint.Style.FILL }
        val strokePaint = Paint().apply { color = borderGray; style = Paint.Style.STROKE; strokeWidth = 1f }
        val tableHeaderFill = Paint().apply { color = Color.rgb(235, 241, 240); style = Paint.Style.FILL }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgWhite)

        var y = 30f
        // Statement Header Banner
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 66f), 8f, 8f, headerFill)
        canvas.drawText(
            "Aadi-ERP",
            MARGIN_X + 16f,
            y + 28f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 18f; typeface = boldFont }
        )
        canvas.drawText(
            if (isUrdu) "فرد کا مکمل مالیاتی بیان (اسٹیٹمنٹ)" else "OFFICIAL FAMILY MEMBER FINANCIAL STATEMENT",
            MARGIN_X + 16f,
            y + 48f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 255, 255, 255); textSize = 10f; typeface = bodyFont }
        )
        val genDatePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 9f; typeface = monoFont; textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("MEM #${report.member.id}", PAGE_WIDTH - MARGIN_X - 16f, y + 28f, genDatePaint)
        canvas.drawText(
            DateFormatUtil.formatDate(report.generatedAtMillis, isUrdu),
            PAGE_WIDTH - MARGIN_X - 16f,
            y + 46f,
            genDatePaint
        )
        y += 78f

        // Member Info + Period Card
        val periodText = buildString {
            val s = report.startMillis?.let { DateFormatUtil.formatDate(it, isUrdu) } ?: "Beginning"
            val e = report.endMillis?.let { DateFormatUtil.formatDate(it, isUrdu) } ?: "Present"
            append("$s  —  $e")
        }
        val statusLabel = if (report.member.isDeleted) {
            "Archived (${report.member.deletionReason ?: ""})"
        } else "Active"

        val infoH = if (report.member.isDeleted) 74f else 58f
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + infoH), 8f, 8f, cardFill)
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + infoH), 8f, 8f, strokePaint)

        val infoTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 12f; typeface = boldFont }
        val infoSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 9.5f; typeface = bodyFont }
        canvas.drawText("${report.member.name} (${report.member.relationship})", MARGIN_X + 14f, y + 20f, infoTitlePaint)
        canvas.drawText("Member ID: #MEM-${report.member.id}   •   Period: $periodText", MARGIN_X + 14f, y + 38f, infoSubPaint)
        if (report.member.isDeleted) {
            canvas.drawText("Status: $statusLabel", MARGIN_X + 14f, y + 56f, infoSubPaint)
        }
        y += infoH + 10f

        // Summary 3x2 Grid
        val summaryItems = listOf(
            (if (isUrdu) "ابتدائی بیلنس" else "Opening Balance") to MoneyFormat.format(report.openingBalanceMinor, currencyCode),
            (if (isUrdu) "کل آمدنی" else "Total Income") to MoneyFormat.format(report.totalIncomeMinor, currencyCode),
            (if (isUrdu) "کل اخراجات" else "Total Expenses") to MoneyFormat.format(report.totalExpensesMinor, currencyCode),
            (if (isUrdu) "وصول شدہ رقم" else "Money Received") to MoneyFormat.format(report.totalReceivedMinor, currencyCode),
            (if (isUrdu) "ادا شدہ رقم" else "Money Paid") to MoneyFormat.format(report.totalPaidMinor, currencyCode),
            (if (isUrdu) "اختتامی بیلنس" else "Closing Balance") to MoneyFormat.format(report.closingBalanceMinor, currencyCode),
        )
        val cellW = (CONTENT_WIDTH - 16f) / 3f
        val cellH = 40f
        summaryItems.forEachIndexed { idx, (lbl, valStr) ->
            val col = idx % 3
            val row = idx / 3
            val cx = MARGIN_X + col * (cellW + 8f)
            val cy = y + row * (cellH + 8f)
            canvas.drawRoundRect(RectF(cx, cy, cx + cellW, cy + cellH), 6f, 6f, cardFill)
            canvas.drawRoundRect(RectF(cx, cy, cx + cellW, cy + cellH), 6f, 6f, strokePaint)
            canvas.drawText(
                lbl,
                cx + 8f,
                cy + 14f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 8.5f; typeface = bodyFont }
            )
            canvas.drawText(
                valStr,
                cx + 8f,
                cy + 31f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 10.5f; typeface = monoFont }
            )
        }
        y += cellH * 2f + 22f

        fun drawTableHeader(atY: Float): Float {
            canvas.drawRect(MARGIN_X, atY, PAGE_WIDTH - MARGIN_X, atY + 22f, tableHeaderFill)
            val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 8.5f; typeface = boldFont }
            canvas.drawText("Date", MARGIN_X + 4f, atY + 14f, hp)
            canvas.drawText("TX", MARGIN_X + 74f, atY + 14f, hp)
            canvas.drawText("Description / Account", MARGIN_X + 106f, atY + 14f, hp)
            val hpRight = Paint(hp).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("In", MARGIN_X + 382f, atY + 14f, hpRight)
            canvas.drawText("Out", MARGIN_X + 448f, atY + 14f, hpRight)
            canvas.drawText("Balance", PAGE_WIDTH - MARGIN_X - 4f, atY + 14f, hpRight)
            return atY + 24f
        }

        fun drawPageFooter(c: Canvas, pNum: Int) {
            val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 8.5f; typeface = bodyFont }
            c.drawLine(MARGIN_X, PAGE_HEIGHT - 38f, PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 38f, strokePaint)
            c.drawText("Aadi-ERP • Offline Member Financial Statement", MARGIN_X, PAGE_HEIGHT - 22f, fp)
            c.drawText("Page $pNum", PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 22f, fp.apply { textAlign = Paint.Align.RIGHT })
        }

        y = drawTableHeader(y)

        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 8.3f; typeface = bodyFont }
        val cellSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 7.5f; typeface = bodyFont }
        val numInPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = greenInk; textSize = 8.3f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        val numOutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = redInk; textSize = 8.3f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        val numBalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 8.3f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        val rowDivider = Paint().apply { color = borderGray; strokeWidth = 0.6f }

        if (report.entries.isEmpty()) {
            canvas.drawText(
                if (isUrdu) "منتخب مدت میں کوئی لین دین نہیں ملا" else "No transactions found in the selected date range.",
                MARGIN_X + 8f,
                y + 18f,
                cellSubPaint.apply { textSize = 10f }
            )
        } else {
            val dateOnlyFmt = SimpleDateFormat("dd MMM yy", Locale.US)
            val timeFmt = SimpleDateFormat("hh:mm a", Locale.US)

            for (entry in report.entries) {
                if (y + 32f > PAGE_HEIGHT - 48f) {
                    drawPageFooter(canvas, pageNum)
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgWhite)
                    y = 32f
                    y = drawTableHeader(y)
                }

                canvas.drawText(dateOnlyFmt.format(Date(entry.dateTimeMillis)), MARGIN_X + 4f, y + 11f, cellPaint)
                canvas.drawText(timeFmt.format(Date(entry.dateTimeMillis)), MARGIN_X + 4f, y + 21f, cellSubPaint)
                canvas.drawText("#${entry.txId}", MARGIN_X + 74f, y + 11f, cellPaint)

                val descShort = if (entry.description.length > 34) entry.description.take(31) + "..." else entry.description
                val subLine = "${if (isUrdu) entry.typeLabelUr else entry.typeLabelEn} • ${entry.accountName}"
                val subShort = if (subLine.length > 38) subLine.take(35) + "..." else subLine
                canvas.drawText(descShort, MARGIN_X + 106f, y + 11f, cellPaint)
                canvas.drawText(subShort, MARGIN_X + 106f, y + 21f, cellSubPaint)

                val inStr = if (entry.moneyInMinor > 0L) MoneyFormat.minorToEditString(entry.moneyInMinor) else "-"
                val outStr = if (entry.moneyOutMinor > 0L) MoneyFormat.minorToEditString(entry.moneyOutMinor) else "-"
                val balStr = MoneyFormat.minorToEditString(entry.runningBalanceMinor)

                canvas.drawText(inStr, MARGIN_X + 382f, y + 14f, numInPaint)
                canvas.drawText(outStr, MARGIN_X + 448f, y + 14f, numOutPaint)
                canvas.drawText(balStr, PAGE_WIDTH - MARGIN_X - 4f, y + 14f, numBalPaint)

                canvas.drawLine(MARGIN_X, y + 26f, PAGE_WIDTH - MARGIN_X, y + 26f, rowDivider)
                y += 28f
            }
        }

        drawPageFooter(canvas, pageNum)
        doc.finishPage(page)

        val safeName = report.member.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "member" }
        val outFile = File(pdfDir(context), "statement_${safeName}_${report.member.id}.pdf")
        FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        doc.close()
        return outFile
    }

    fun sharePdfFile(context: Context, file: File, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun printPdfFile(context: Context, file: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?,
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("Missing destination")
                    return
                }
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }
}
