package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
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
import com.example.data.repo.AccountLedgerSummary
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
    val attachmentUri: String? = null,
) {
    companion object {
        fun buildReceiptNumber(tx: TransactionEntity): String {
            val year = SimpleDateFormat("yyyy", Locale.US).format(Date(tx.timestamp))
            return "RCP-$year-${tx.id.toString().padStart(6, '0')}"
        }
    }
}

data class PersonalCategoryPdfRow(
    val name: String,
    val amountMinor: Long,
    val shareRatio: Float,
)

data class PersonalAccountPdfRow(
    val name: String,
    val typeLabel: String,
    val balanceMinor: Long,
)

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

        val emerald = Color.rgb(20, 82, 216) // BATVIO brand blue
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

        canvas.drawText("BATVIO", MARGIN_X + 18f, y + 32f, brandPaint)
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
            "Generated by BATVIO • ${DateFormatUtil.formatDateTime(data.generatedAtMillis, isUrdu)}",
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

        // Optional Page 2: Attached receipt photo
        val attachedBitmap = loadScaledBitmap(context, data.attachmentUri, maxW = 1040, maxH = 1400)
        if (attachedBitmap != null) {
            val page2 = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 2).create())
            val c2 = page2.canvas
            c2.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgWhite)
            c2.drawRoundRect(RectF(MARGIN_X, 32f, PAGE_WIDTH - MARGIN_X, 92f), 10f, 10f, headerFill)
            c2.drawText("BATVIO", MARGIN_X + 18f, 58f, brandPaint)
            c2.drawText(
                if (isUrdu) "منسلک رسید کی تصویر" else "ATTACHED RECEIPT PHOTOGRAPH",
                MARGIN_X + 18f,
                77f,
                subtitlePaint
            )
            c2.drawText(data.receiptNumber, PAGE_WIDTH - MARGIN_X - 18f, 62f, rightHeaderPaint)

            val availW = CONTENT_WIDTH - 16f
            val availH = PAGE_HEIGHT - 170f
            val scale = minOf(availW / attachedBitmap.width.toFloat(), availH / attachedBitmap.height.toFloat(), 1f)
            val drawW = attachedBitmap.width * scale
            val drawH = attachedBitmap.height * scale
            val left = MARGIN_X + (CONTENT_WIDTH - drawW) / 2f
            val top = 112f
            c2.drawRoundRect(RectF(left - 4f, top - 4f, left + drawW + 4f, top + drawH + 4f), 8f, 8f, strokePaint)
            c2.drawBitmap(
                attachedBitmap,
                Rect(0, 0, attachedBitmap.width, attachedBitmap.height),
                RectF(left, top, left + drawW, top + drawH),
                null
            )
            attachedBitmap.recycle()
            c2.drawText(
                "BATVIO • ${data.receiptNumber}",
                MARGIN_X,
                PAGE_HEIGHT - 30f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 9f; typeface = bodyFont }
            )
            doc.finishPage(page2)
        }

        val outFile = File(pdfDir(context), "receipt_${data.receiptNumber}.pdf")
        FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        doc.close()
        return outFile
    }

    private fun loadScaledBitmap(context: Context, uriString: String?, maxW: Int, maxH: Int): Bitmap? {
        if (uriString.isNullOrBlank()) return null
        return runCatching {
            val uri = Uri.parse(uriString)
            fun openStream() = when {
                uri.scheme == null || uri.scheme == "file" -> {
                    val path = uri.path ?: uriString
                    val file = File(path)
                    if (file.exists()) FileInputStream(file) else null
                }
                else -> context.contentResolver.openInputStream(uri)
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStream()?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > maxW || bounds.outHeight / sample > maxH) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
            openStream()?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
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
            "BATVIO",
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
            c.drawText("BATVIO • Offline Member Financial Statement", MARGIN_X, PAGE_HEIGHT - 22f, fp)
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

    fun generatePersonalSummaryPdf(
        context: Context,
        periodLabel: String,
        incomeMinor: Long,
        expenseMinor: Long,
        categoryRows: List<PersonalCategoryPdfRow>,
        accountRows: List<PersonalAccountPdfRow>,
        transactions: List<TransactionEntity>,
        accountsById: Map<Long, AccountEntity>,
        categoriesById: Map<Long, CategoryEntity>,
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
        val barTrack = Paint().apply { color = Color.rgb(226, 232, 240); style = Paint.Style.FILL }
        val barFill = Paint().apply { color = emerald; style = Paint.Style.FILL }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgWhite)

        var y = 30f
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 66f), 8f, 8f, headerFill)
        canvas.drawText(
            "BATVIO",
            MARGIN_X + 16f,
            y + 28f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 18f; typeface = boldFont }
        )
        canvas.drawText(
            if (isUrdu) "ذاتی و گھریلو مالیاتی رپورٹ" else "PERSONAL FINANCE FINANCIAL SUMMARY",
            MARGIN_X + 16f,
            y + 48f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 255, 255, 255); textSize = 10f; typeface = bodyFont }
        )
        val rightHdr = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 9.5f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        canvas.drawText(periodLabel, PAGE_WIDTH - MARGIN_X - 16f, y + 28f, rightHdr)
        canvas.drawText(DateFormatUtil.formatDate(System.currentTimeMillis(), isUrdu), PAGE_WIDTH - MARGIN_X - 16f, y + 46f, rightHdr)
        y += 80f

        val netMinor = incomeMinor - expenseMinor
        val savingsRate = if (incomeMinor > 0L) ((netMinor * 100.0) / incomeMinor).toInt() else 0
        val kpis = listOf(
            Triple(if (isUrdu) "کل آمدنی" else "Total Income", MoneyFormat.format(incomeMinor, currencyCode), greenInk),
            Triple(if (isUrdu) "کل اخراجات" else "Total Expenses", MoneyFormat.format(expenseMinor, currencyCode), redInk),
            Triple(if (isUrdu) "خالص بچت" else "Net Cashflow", MoneyFormat.format(netMinor, currencyCode), if (netMinor >= 0L) emerald else redInk),
            Triple(if (isUrdu) "بچت کی شرح" else "Savings Rate", "$savingsRate%", slate900),
        )
        val kpiW = (CONTENT_WIDTH - 24f) / 4f
        kpis.forEachIndexed { idx, (lbl, v, col) ->
            val cx = MARGIN_X + idx * (kpiW + 8f)
            canvas.drawRoundRect(RectF(cx, y, cx + kpiW, y + 46f), 6f, 6f, cardFill)
            canvas.drawRoundRect(RectF(cx, y, cx + kpiW, y + 46f), 6f, 6f, strokePaint)
            canvas.drawText(lbl, cx + 8f, y + 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 8f; typeface = bodyFont })
            canvas.drawText(v, cx + 8f, y + 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col; textSize = 10f; typeface = monoFont })
        }
        y += 62f

        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 11f; typeface = boldFont }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 9f; typeface = bodyFont }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 8f; typeface = bodyFont }
        val amtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 9f; typeface = monoFont; textAlign = Paint.Align.RIGHT }

        fun footer(c: Canvas, p: Int) {
            val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 8.5f; typeface = bodyFont }
            c.drawLine(MARGIN_X, PAGE_HEIGHT - 38f, PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 38f, strokePaint)
            c.drawText("BATVIO • Personal Finance Summary ($periodLabel)", MARGIN_X, PAGE_HEIGHT - 22f, fp)
            c.drawText("Page $p", PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 22f, fp.apply { textAlign = Paint.Align.RIGHT })
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_HEIGHT - 48f) {
                footer(canvas, pageNum)
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgWhite)
                y = 32f
            }
        }

        if (categoryRows.isNotEmpty()) {
            canvas.drawText(if (isUrdu) "کیٹیگری کے مطابق خرچ" else "EXPENSE BY CATEGORY", MARGIN_X, y + 12f, secPaint)
            y += 20f
            for (row in categoryRows.take(12)) {
                ensureSpace(26f)
                val pct = (row.shareRatio * 100f).toInt()
                canvas.drawText("${row.name} ($pct%)", MARGIN_X, y + 10f, cellPaint)
                canvas.drawText(MoneyFormat.format(row.amountMinor, currencyCode), PAGE_WIDTH - MARGIN_X, y + 10f, amtPaint)
                canvas.drawRoundRect(RectF(MARGIN_X, y + 14f, PAGE_WIDTH - MARGIN_X, y + 20f), 3f, 3f, barTrack)
                val fillW = (CONTENT_WIDTH * row.shareRatio.coerceIn(0f, 1f)).coerceAtLeast(4f)
                canvas.drawRoundRect(RectF(MARGIN_X, y + 14f, MARGIN_X + fillW, y + 20f), 3f, 3f, barFill)
                y += 26f
            }
            y += 8f
        }

        if (accountRows.isNotEmpty()) {
            ensureSpace(44f)
            canvas.drawText(if (isUrdu) "کھاتوں کا بیلنس" else "ACCOUNT BALANCES", MARGIN_X, y + 12f, secPaint)
            y += 20f
            for (acc in accountRows) {
                ensureSpace(22f)
                canvas.drawText("${acc.name} (${acc.typeLabel})", MARGIN_X + 4f, y + 12f, cellPaint)
                canvas.drawText(MoneyFormat.format(acc.balanceMinor, currencyCode), PAGE_WIDTH - MARGIN_X - 4f, y + 12f, amtPaint)
                canvas.drawLine(MARGIN_X, y + 18f, PAGE_WIDTH - MARGIN_X, y + 18f, strokePaint)
                y += 20f
            }
            y += 10f
        }

        ensureSpace(44f)
        canvas.drawText(
            if (isUrdu) "مدت کے لین دین (${transactions.size})" else "PERIOD TRANSACTIONS (${transactions.size})",
            MARGIN_X,
            y + 12f,
            secPaint
        )
        y += 20f
        val dateFmt = SimpleDateFormat("dd MMM yy", Locale.US)
        for (tx in transactions.take(100)) {
            ensureSpace(24f)
            val accName = accountsById[tx.accountId]?.name ?: "#${tx.accountId}"
            val catName = tx.categoryId?.let { categoriesById[it]?.let { c -> if (isUrdu) c.nameUrdu else c.name } }
            val (tEn, tUr) = FinanceAnalytics.transactionTypeLabels(tx.type)
            val title = tx.note.ifBlank { if (isUrdu) tUr else tEn }
            val shortTitle = if (title.length > 42) title.take(39) + "..." else title
            canvas.drawText(dateFmt.format(Date(tx.timestamp)), MARGIN_X + 2f, y + 11f, subPaint)
            canvas.drawText(shortTitle, MARGIN_X + 64f, y + 11f, cellPaint)
            canvas.drawText(listOfNotNull(catName, accName).joinToString(" • "), MARGIN_X + 64f, y + 20f, subPaint)
            val amtColor = when (tx.type) {
                TransactionType.INCOME, TransactionType.BALANCE_ADJUSTMENT, TransactionType.COMMITTEE_PAYOUT -> greenInk
                TransactionType.EXPENSE, TransactionType.SAVINGS_CONTRIBUTION, TransactionType.COMMITTEE_CONTRIBUTION -> redInk
                else -> slate900
            }
            canvas.drawText(
                MoneyFormat.format(tx.amountMinor, currencyCode),
                PAGE_WIDTH - MARGIN_X - 2f,
                y + 13f,
                Paint(amtPaint).apply { color = amtColor }
            )
            canvas.drawLine(MARGIN_X, y + 23f, PAGE_WIDTH - MARGIN_X, y + 23f, strokePaint)
            y += 25f
        }

        footer(canvas, pageNum)
        doc.finishPage(page)

        val outFile = File(pdfDir(context), "personal_summary_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        doc.close()
        return outFile
    }

    fun generateAccountStatementPdf(
        context: Context,
        account: AccountEntity,
        summary: AccountLedgerSummary,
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
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 66f), 8f, 8f, headerFill)
        canvas.drawText(
            "BATVIO",
            MARGIN_X + 16f,
            y + 28f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 18f; typeface = boldFont }
        )
        canvas.drawText(
            if (isUrdu) "کھاتے کا مکمل اسٹیٹمنٹ" else "OFFICIAL ACCOUNT STATEMENT",
            MARGIN_X + 16f,
            y + 48f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 255, 255, 255); textSize = 10f; typeface = bodyFont }
        )
        val rPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 9.5f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        canvas.drawText("ACC #${account.id}", PAGE_WIDTH - MARGIN_X - 16f, y + 28f, rPaint)
        canvas.drawText(DateFormatUtil.formatDate(System.currentTimeMillis(), isUrdu), PAGE_WIDTH - MARGIN_X - 16f, y + 46f, rPaint)
        y += 78f

        val subtitle = buildString {
            append(if (isUrdu) account.type.labelUr else account.type.labelEn)
            if (account.bankName.isNotBlank()) append(" • ${account.bankName}")
        }
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 48f), 8f, 8f, cardFill)
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 48f), 8f, 8f, strokePaint)
        canvas.drawText(account.name, MARGIN_X + 14f, y + 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 12f; typeface = boldFont })
        canvas.drawText(subtitle, MARGIN_X + 14f, y + 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 9.5f; typeface = bodyFont })
        y += 58f

        val summaryBoxes = listOf(
            (if (isUrdu) "ابتدائی بیلنس" else "Opening Balance") to MoneyFormat.format(account.openingBalanceMinor, currencyCode),
            (if (isUrdu) "کل وصولی" else "Total Money In") to MoneyFormat.format(summary.totalInflowMinor, currencyCode),
            (if (isUrdu) "کل ادائیگی" else "Total Money Out") to MoneyFormat.format(summary.totalOutflowMinor, currencyCode),
            (if (isUrdu) "موجودہ بیلنس" else "Closing Balance") to MoneyFormat.format(summary.closingBalanceMinor, currencyCode),
        )
        val boxW = (CONTENT_WIDTH - 24f) / 4f
        summaryBoxes.forEachIndexed { idx, (lbl, valStr) ->
            val cx = MARGIN_X + idx * (boxW + 8f)
            canvas.drawRoundRect(RectF(cx, y, cx + boxW, y + 42f), 6f, 6f, cardFill)
            canvas.drawRoundRect(RectF(cx, y, cx + boxW, y + 42f), 6f, 6f, strokePaint)
            canvas.drawText(lbl, cx + 6f, y + 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 8f; typeface = bodyFont })
            canvas.drawText(valStr, cx + 6f, y + 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 9.5f; typeface = monoFont })
        }
        y += 54f

        fun drawHdr(atY: Float): Float {
            canvas.drawRect(MARGIN_X, atY, PAGE_WIDTH - MARGIN_X, atY + 22f, tableHeaderFill)
            val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 8.5f; typeface = boldFont }
            canvas.drawText("Date", MARGIN_X + 4f, atY + 14f, hp)
            canvas.drawText("TX", MARGIN_X + 70f, atY + 14f, hp)
            canvas.drawText("Description", MARGIN_X + 104f, atY + 14f, hp)
            val hpR = Paint(hp).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("In", MARGIN_X + 382f, atY + 14f, hpR)
            canvas.drawText("Out", MARGIN_X + 448f, atY + 14f, hpR)
            canvas.drawText("Balance", PAGE_WIDTH - MARGIN_X - 4f, atY + 14f, hpR)
            return atY + 24f
        }

        fun drawFtr(c: Canvas, p: Int) {
            val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 8.5f; typeface = bodyFont }
            c.drawLine(MARGIN_X, PAGE_HEIGHT - 38f, PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 38f, strokePaint)
            c.drawText("BATVIO • Account Statement (${account.name})", MARGIN_X, PAGE_HEIGHT - 22f, fp)
            c.drawText("Page $p", PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 22f, fp.apply { textAlign = Paint.Align.RIGHT })
        }

        y = drawHdr(y)
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 8.3f; typeface = bodyFont }
        val cellSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 7.5f; typeface = bodyFont }
        val numInPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = greenInk; textSize = 8.3f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        val numOutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = redInk; textSize = 8.3f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        val numBalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 8.3f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        val dateOnlyFmt = SimpleDateFormat("dd MMM yy", Locale.US)

        for (entry in summary.entries) {
            if (y + 28f > PAGE_HEIGHT - 48f) {
                drawFtr(canvas, pageNum)
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgWhite)
                y = 32f
                y = drawHdr(y)
            }
            canvas.drawText(dateOnlyFmt.format(Date(entry.transaction.timestamp)), MARGIN_X + 4f, y + 12f, cellPaint)
            canvas.drawText("#${entry.transaction.id}", MARGIN_X + 70f, y + 12f, cellPaint)
            val desc = if (entry.description.length > 36) entry.description.take(33) + "..." else entry.description
            canvas.drawText(desc, MARGIN_X + 104f, y + 11f, cellPaint)
            canvas.drawText(if (isUrdu) entry.typeLabelUr else entry.typeLabelEn, MARGIN_X + 104f, y + 20f, cellSubPaint)
            canvas.drawText(if (entry.moneyInMinor > 0L) MoneyFormat.minorToEditString(entry.moneyInMinor) else "-", MARGIN_X + 382f, y + 14f, numInPaint)
            canvas.drawText(if (entry.moneyOutMinor > 0L) MoneyFormat.minorToEditString(entry.moneyOutMinor) else "-", MARGIN_X + 448f, y + 14f, numOutPaint)
            canvas.drawText(MoneyFormat.minorToEditString(entry.runningBalanceMinor), PAGE_WIDTH - MARGIN_X - 4f, y + 14f, numBalPaint)
            canvas.drawLine(MARGIN_X, y + 24f, PAGE_WIDTH - MARGIN_X, y + 24f, strokePaint)
            y += 26f
        }

        drawFtr(canvas, pageNum)
        doc.finishPage(page)
        val safeName = account.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "account" }
        val outFile = File(pdfDir(context), "account_statement_${safeName}_${account.id}.pdf")
        FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        doc.close()
        return outFile
    }

    fun generateTransactionsLedgerPdf(
        context: Context,
        filterLabel: String,
        transactions: List<TransactionEntity>,
        accountsById: Map<Long, AccountEntity>,
        categoriesById: Map<Long, CategoryEntity>,
        membersById: Map<Long, FamilyMemberEntity>,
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
        val greenInk = Color.rgb(21, 128, 61)
        val redInk = Color.rgb(185, 28, 28)

        val bgWhite = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
        val headerFill = Paint().apply { color = emerald; style = Paint.Style.FILL }
        val strokePaint = Paint().apply { color = borderGray; style = Paint.Style.STROKE; strokeWidth = 1f }
        val tableHeaderFill = Paint().apply { color = Color.rgb(235, 241, 240); style = Paint.Style.FILL }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgWhite)

        var y = 30f
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 60f), 8f, 8f, headerFill)
        canvas.drawText("BATVIO", MARGIN_X + 16f, y + 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 18f; typeface = boldFont })
        canvas.drawText(
            if (isUrdu) "لین دین کا مکمل ریکارڈ" else "TRANSACTIONS LEDGER ($filterLabel)",
            MARGIN_X + 16f,
            y + 46f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 255, 255, 255); textSize = 10f; typeface = bodyFont }
        )
        canvas.drawText(
            "${transactions.size} ${if (isUrdu) "اندراجات" else "entries"}",
            PAGE_WIDTH - MARGIN_X - 16f,
            y + 36f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 10f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        )
        y += 72f

        fun drawHdr(atY: Float): Float {
            canvas.drawRect(MARGIN_X, atY, PAGE_WIDTH - MARGIN_X, atY + 22f, tableHeaderFill)
            val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 8.5f; typeface = boldFont }
            canvas.drawText("Date", MARGIN_X + 4f, atY + 14f, hp)
            canvas.drawText("Account / Member", MARGIN_X + 74f, atY + 14f, hp)
            canvas.drawText("Note / Category", MARGIN_X + 220f, atY + 14f, hp)
            canvas.drawText("Amount", PAGE_WIDTH - MARGIN_X - 4f, atY + 14f, Paint(hp).apply { textAlign = Paint.Align.RIGHT })
            return atY + 24f
        }

        fun drawFtr(c: Canvas, p: Int) {
            val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 8.5f; typeface = bodyFont }
            c.drawLine(MARGIN_X, PAGE_HEIGHT - 38f, PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 38f, strokePaint)
            c.drawText("BATVIO • Personal Ledger Export", MARGIN_X, PAGE_HEIGHT - 22f, fp)
            c.drawText("Page $p", PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 22f, fp.apply { textAlign = Paint.Align.RIGHT })
        }

        y = drawHdr(y)
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 8.3f; typeface = bodyFont }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 7.5f; typeface = bodyFont }
        val dateOnlyFmt = SimpleDateFormat("dd MMM yy", Locale.US)

        for (tx in transactions) {
            if (y + 28f > PAGE_HEIGHT - 48f) {
                drawFtr(canvas, pageNum)
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgWhite)
                y = 32f
                y = drawHdr(y)
            }
            val accName = accountsById[tx.accountId]?.name ?: "#${tx.accountId}"
            val memName = tx.memberId?.let { membersById[it]?.name } ?: ""
            val catName = tx.categoryId?.let { categoriesById[it]?.let { c -> if (isUrdu) c.nameUrdu else c.name } } ?: ""
            val (tEn, tUr) = FinanceAnalytics.transactionTypeLabels(tx.type)
            val noteText = tx.note.ifBlank { if (isUrdu) tUr else tEn }
            val shortNote = if (noteText.length > 34) noteText.take(31) + "..." else noteText

            canvas.drawText(dateOnlyFmt.format(Date(tx.timestamp)), MARGIN_X + 4f, y + 12f, cellPaint)
            canvas.drawText(accName.take(22), MARGIN_X + 74f, y + 11f, cellPaint)
            if (memName.isNotBlank()) canvas.drawText(memName.take(22), MARGIN_X + 74f, y + 20f, subPaint)
            canvas.drawText(shortNote, MARGIN_X + 220f, y + 11f, cellPaint)
            canvas.drawText(listOf(if (isUrdu) tUr else tEn, catName).filter { it.isNotBlank() }.joinToString(" • "), MARGIN_X + 220f, y + 20f, subPaint)
            val amtColor = when (tx.type) {
                TransactionType.INCOME, TransactionType.BALANCE_ADJUSTMENT, TransactionType.COMMITTEE_PAYOUT -> greenInk
                TransactionType.EXPENSE, TransactionType.SAVINGS_CONTRIBUTION, TransactionType.COMMITTEE_CONTRIBUTION -> redInk
                else -> slate900
            }
            canvas.drawText(
                MoneyFormat.format(tx.amountMinor, currencyCode),
                PAGE_WIDTH - MARGIN_X - 4f,
                y + 14f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = amtColor; textSize = 8.5f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
            )
            canvas.drawLine(MARGIN_X, y + 24f, PAGE_WIDTH - MARGIN_X, y + 24f, strokePaint)
            y += 26f
        }

        drawFtr(canvas, pageNum)
        doc.finishPage(page)
        val outFile = File(pdfDir(context), "transactions_ledger_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        doc.close()
        return outFile
    }

    fun generateTransactionsCsvFile(
        context: Context,
        transactions: List<TransactionEntity>,
        accountsById: Map<Long, AccountEntity>,
        categoriesById: Map<Long, CategoryEntity>,
        membersById: Map<Long, FamilyMemberEntity>,
        currencyCode: String,
    ): File {
        val sb = StringBuilder()
        sb.appendLine("id,date,type,amount,currency,account,to_account,category,member,note")
        val isoFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        fun esc(v: String): String = "\"${v.replace("\"", "\"\"")}\""
        for (tx in transactions) {
            val acc = accountsById[tx.accountId]?.name ?: ""
            val toAcc = tx.toAccountId?.let { accountsById[it]?.name } ?: ""
            val cat = tx.categoryId?.let { categoriesById[it]?.name } ?: ""
            val mem = tx.memberId?.let { membersById[it]?.name } ?: ""
            sb.appendLine(
                listOf(
                    tx.id.toString(),
                    esc(isoFmt.format(Date(tx.timestamp))),
                    tx.type.name,
                    MoneyFormat.minorToEditString(tx.amountMinor),
                    currencyCode,
                    esc(acc),
                    esc(toAcc),
                    esc(cat),
                    esc(mem),
                    esc(tx.note),
                ).joinToString(",")
            )
        }
        val outFile = File(pdfDir(context), "transactions_ledger_${System.currentTimeMillis()}.csv")
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        return outFile
    }

    fun shareCsvFile(context: Context, file: File, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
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

    fun generateTransactionReceiptImage(context: Context, data: TransactionReceiptData): File {
        val width = 1080
        val height = 1480
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bgPaint = Paint().apply { color = Color.rgb(237, 241, 252); style = Paint.Style.FILL }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val tx = data.transaction
        val isUrdu = data.isUrdu
        val boldFont = loadTypeface(context, isUrdu, bold = true)
        val bodyFont = loadTypeface(context, isUrdu, bold = false)
        val monoFont = loadMonoTypeface(context, bold = true)

        val cardRect = RectF(60f, 60f, width - 60f, height - 60f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        canvas.drawRoundRect(cardRect, 42f, 42f, cardPaint)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(20, 82, 216) }
        val headerRect = RectF(60f, 60f, width - 60f, 270f)
        canvas.drawRoundRect(headerRect, 42f, 42f, headerPaint)
        canvas.drawRect(60f, 210f, width - 60f, 270f, headerPaint)

        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = boldFont; textSize = 54f }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(220, 232, 255); typeface = bodyFont; textSize = 30f }
        canvas.drawText("BATVIO", 110f, 155f, whiteBold)
        canvas.drawText(if (isUrdu) "ڈیجیٹل رسید" else "DIGITAL TRANSACTION RECEIPT", 110f, 210f, whiteSub)

        val (typeEn, typeUr) = FinanceAnalytics.transactionTypeLabels(tx.type)
        val typeLabel = if (isUrdu) typeUr else typeEn
        val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(235, 242, 255) }
        canvas.drawRect(60f, 270f, width - 60f, 460f, tintPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(90, 107, 137); typeface = bodyFont; textSize = 30f }
        val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (tx.type == TransactionType.INCOME) Color.rgb(5, 150, 105) else Color.rgb(20, 82, 216)
            typeface = monoFont
            textSize = 68f
            textAlign = Paint.Align.CENTER
        }
        val centeredLabel = Paint(labelPaint).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText(typeLabel.uppercase(Locale.US), width / 2f, 340f, centeredLabel)
        canvas.drawText(MoneyFormat.format(tx.amountMinor, data.currencyCode), width / 2f, 420f, amountPaint)

        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            typeface = boldFont
            textSize = 32f
            textAlign = Paint.Align.RIGHT
        }
        val divPaint = Paint().apply { color = Color.rgb(226, 232, 240); strokeWidth = 2f }

        var y = 550f
        fun drawRow(label: String, value: String) {
            canvas.drawText(label, 110f, y, labelPaint)
            val safeVal = if (value.length > 34) value.take(31) + "..." else value
            canvas.drawText(safeVal, width - 110f, y, valPaint)
            y += 28f
            canvas.drawLine(110f, y, width - 110f, y, divPaint)
            y += 60f
        }

        drawRow(if (isUrdu) "رسید نمبر" else "Receipt No", data.receiptNumber)
        drawRow(if (isUrdu) "لین دین آئی ڈی" else "Transaction ID", "#TX-${tx.id}")
        drawRow(if (isUrdu) "تاریخ" else "Date", DateFormatUtil.formatDate(tx.timestamp, isUrdu))
        drawRow(if (isUrdu) "وقت" else "Time", SimpleDateFormat("hh:mm a", Locale.US).format(Date(tx.timestamp)))
        drawRow(if (isUrdu) "کیٹیگری" else "Category", data.category?.let { if (isUrdu) it.nameUrdu else it.name } ?: typeLabel)
        drawRow(if (isUrdu) "اکاؤنٹ" else "Account", data.account?.name ?: "Account #${tx.accountId}")
        if (tx.reference.isNotBlank()) drawRow(if (isUrdu) "حوالہ" else "Reference", tx.reference)
        if (tx.note.isNotBlank()) drawRow(if (isUrdu) "نوٹ" else "Notes", tx.note)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            typeface = bodyFont
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("BATVIO — Your Money, Clearly.", width / 2f, height - 110f, footerPaint)

        val outFile = File(pdfDir(context), "batvio_receipt_${tx.id}.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        bitmap.recycle()
        return outFile
    }

    fun shareImageFile(context: Context, file: File, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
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
