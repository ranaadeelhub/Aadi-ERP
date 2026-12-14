package com.example.business.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.business.db.PurchaseEntity
import com.example.business.db.PurchaseItemEntity
import com.example.business.db.SaleEntity
import com.example.business.db.SaleItemEntity
import com.example.business.db.SaleReturnEntity
import com.example.business.repo.BusinessFinancialReports
import com.example.business.repo.CustomerStatementReport
import com.example.business.repo.SupplierStatementReport
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BusinessPdfGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_X * 2f

    private val brandBlue = Color.rgb(20, 82, 216)
    private val slate900 = Color.rgb(15, 23, 42)
    private val slate600 = Color.rgb(71, 85, 105)
    private val borderGray = Color.rgb(220, 228, 240)
    private val tintSurface = Color.rgb(243, 246, 255)
    private val tableHeaderTint = Color.rgb(233, 240, 255)
    private val greenInk = Color.rgb(16, 168, 120)
    private val redInk = Color.rgb(214, 58, 68)

    private fun pdfDir(context: Context): File =
        File(context.cacheDir, "pdfs").apply { mkdirs() }

    private fun loadTypeface(context: Context, isUrdu: Boolean, bold: Boolean = false): Typeface {
        val fontRes = if (isUrdu) R.font.noto_naskh_arabic else R.font.inter
        val base = runCatching { ResourcesCompat.getFont(context, fontRes) }.getOrNull() ?: Typeface.SANS_SERIF
        return if (bold) Typeface.create(base, Typeface.BOLD) else base
    }

    private fun loadMonoTypeface(context: Context, bold: Boolean = false): Typeface {
        val base = runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono) }.getOrNull() ?: Typeface.MONOSPACE
        return if (bold) Typeface.create(base, Typeface.BOLD) else base
    }

    fun generateSaleInvoicePdf(
        context: Context,
        businessName: String,
        sale: SaleEntity,
        returns: List<SaleReturnEntity>,
        currencyCode: String,
        isUrdu: Boolean,
        items: List<SaleItemEntity> = emptyList(),
    ): File {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val canvas = page.canvas

        val bodyFont = loadTypeface(context, isUrdu, bold = false)
        val boldFont = loadTypeface(context, isUrdu, bold = true)
        val monoFont = loadMonoTypeface(context, bold = true)

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), Paint().apply { color = Color.WHITE })

        val headerFill = Paint().apply { color = brandBlue; style = Paint.Style.FILL }
        val cardFill = Paint().apply { color = tintSurface; style = Paint.Style.FILL }
        val strokePaint = Paint().apply { color = borderGray; style = Paint.Style.STROKE; strokeWidth = 1f }
        val tableHeaderFill = Paint().apply { color = tableHeaderTint; style = Paint.Style.FILL }

        var y = 32f
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 76f), 10f, 10f, headerFill)
        canvas.drawText(
            businessName.ifBlank { "Aadi-ERP Business" },
            MARGIN_X + 18f,
            y + 32f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 19f; typeface = boldFont }
        )
        canvas.drawText(
            if (isUrdu) "کاروباری فروخت بل / رسید" else "OFFICIAL SALES INVOICE & RECEIPT",
            MARGIN_X + 18f,
            y + 54f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 255, 255, 255); textSize = 10.5f; typeface = bodyFont }
        )
        val rightHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 11f; typeface = monoFont; textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(sale.invoiceNumber, PAGE_WIDTH - MARGIN_X - 18f, y + 32f, rightHeader)
        canvas.drawText(sale.status.labelEn.uppercase(Locale.US), PAGE_WIDTH - MARGIN_X - 18f, y + 52f, rightHeader.apply { textSize = 9.5f })

        y += 94f

        val totalReturns = returns.sumOf { it.amountMinor }
        val totalCashRefund = returns.sumOf { it.refundMinor }
        val balanceDue = (sale.totalAmountMinor - totalReturns - (sale.paidMinor - totalCashRefund).coerceAtLeast(0L)).coerceAtLeast(0L)

        // Summary Highlight Card
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 84f), 10f, 10f, cardFill)
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 84f), 10f, 10f, strokePaint)

        canvas.drawText(
            if (isUrdu) "کل بل رقم" else "INVOICE TOTAL",
            MARGIN_X + 16f,
            y + 24f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 10f; typeface = boldFont }
        )
        canvas.drawText(
            MoneyFormat.format(sale.totalAmountMinor, currencyCode),
            MARGIN_X + 16f,
            y + 56f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = brandBlue; textSize = 23f; typeface = monoFont }
        )

        val rightStatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900; textSize = 10.5f; typeface = monoFont; textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Paid: ${MoneyFormat.format(sale.paidMinor, currencyCode)}", PAGE_WIDTH - MARGIN_X - 16f, y + 30f, rightStatPaint.apply { color = greenInk })
        canvas.drawText("Balance Due: ${MoneyFormat.format(balanceDue, currencyCode)}", PAGE_WIDTH - MARGIN_X - 16f, y + 54f, rightStatPaint.apply { color = if (balanceDue > 0L) redInk else slate900 })

        y += 100f

        val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 10.5f; typeface = bodyFont }
        val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 10.5f; typeface = boldFont }
        val divider = Paint().apply { color = borderGray; strokeWidth = 0.8f }

        if (items.isNotEmpty()) {
            canvas.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 22f, tableHeaderFill)
            val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 8.8f; typeface = boldFont }
            val hpR = Paint(hp).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(if (isUrdu) "پروڈکٹ" else "Product / Item", MARGIN_X + 6f, y + 14f, hp)
            canvas.drawText(if (isUrdu) "مقدار" else "Qty", MARGIN_X + 305f, y + 14f, hpR)
            canvas.drawText(if (isUrdu) "ریٹ" else "Rate", MARGIN_X + 405f, y + 14f, hpR)
            canvas.drawText(if (isUrdu) "کل" else "Line Total", PAGE_WIDTH - MARGIN_X - 6f, y + 14f, hpR)
            y += 26f

            val itemP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 9.2f; typeface = bodyFont }
            val itemMonoR = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 9.2f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
            items.take(12).forEach { item ->
                canvas.drawText(item.productName.take(36), MARGIN_X + 6f, y + 12f, itemP)
                canvas.drawText("${trimQty(item.quantity)} ${item.unit}", MARGIN_X + 305f, y + 12f, itemMonoR)
                canvas.drawText(MoneyFormat.minorToEditString(item.unitPriceMinor), MARGIN_X + 405f, y + 12f, itemMonoR)
                canvas.drawText(MoneyFormat.format(item.lineTotalMinor, currencyCode), PAGE_WIDTH - MARGIN_X - 6f, y + 12f, itemMonoR)
                canvas.drawLine(MARGIN_X, y + 18f, PAGE_WIDTH - MARGIN_X, y + 18f, divider)
                y += 21f
            }
            if (items.size > 12) {
                canvas.drawText("+${items.size - 12} more items...", MARGIN_X + 6f, y + 12f, keyPaint)
                y += 18f
            }
            y += 10f
        }

        val rows = mutableListOf(
            (if (isUrdu) "انوائس نمبر" else "Invoice Number") to sale.invoiceNumber,
            (if (isUrdu) "کسٹمر" else "Customer") to sale.customerNameSnapshot,
            (if (isUrdu) "تاریخ" else "Sale Date") to DateFormatUtil.formatDateTime(sale.saleDateMillis, isUrdu),
            (if (isUrdu) "تفصیل" else "Description") to sale.description,
        )
        if (items.isEmpty()) {
            rows.add((if (isUrdu) "مقدار × قیمت" else "Qty x Unit Price") to "${trimQty(sale.quantity)} x ${MoneyFormat.format(sale.unitPriceMinor, currencyCode)}")
        }
        if (sale.discountMinor > 0L) {
            rows.add((if (isUrdu) "رعایت (ڈسکاؤنٹ)" else "Discount") to MoneyFormat.format(sale.discountMinor, currencyCode))
        }
        rows.add((if (isUrdu) "کل رقم" else "Total Amount") to MoneyFormat.format(sale.totalAmountMinor, currencyCode))
        rows.add((if (isUrdu) "وصول شدہ رقم" else "Paid Amount") to MoneyFormat.format(sale.paidMinor, currencyCode))
        rows.add((if (isUrdu) "ادائیگی کا طریقہ" else "Payment Method") to sale.paymentMethod)
        if (totalReturns > 0L) {
            rows.add((if (isUrdu) "واپسی / ایڈجسٹمنٹ" else "Sales Returns") to MoneyFormat.format(totalReturns, currencyCode))
        }
        rows.add((if (isUrdu) "بقیہ بیلنس" else "Remaining Balance") to MoneyFormat.format(balanceDue, currencyCode))

        for ((k, v) in rows) {
            val layout = StaticLayout.Builder.obtain(v, 0, v.length, valPaint, (CONTENT_WIDTH * 0.56f).toInt())
                .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
                .build()
            val rowH = maxOf(20f, layout.height + 8f)
            canvas.drawText(k, MARGIN_X + 6f, y + 13f, keyPaint)
            canvas.save()
            canvas.translate(MARGIN_X + CONTENT_WIDTH * 0.44f, y + 2f)
            layout.draw(canvas)
            canvas.restore()
            canvas.drawLine(MARGIN_X, y + rowH, PAGE_WIDTH - MARGIN_X, y + rowH, divider)
            y += rowH + 3f
        }

        if (sale.note.isNotBlank()) {
            y += 10f
            canvas.drawText("${if (isUrdu) "نوٹ" else "Notes"}: ${sale.note}", MARGIN_X + 6f, y + 12f, keyPaint)
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 9f; typeface = bodyFont }
        canvas.drawLine(MARGIN_X, PAGE_HEIGHT - 52f, PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 52f, divider)
        canvas.drawText(
            "Aadi-ERP Business • ${DateFormatUtil.formatDateTime(System.currentTimeMillis(), isUrdu)}",
            MARGIN_X,
            PAGE_HEIGHT - 32f,
            footerPaint
        )
        canvas.drawText(
            "Offline Verified Invoice",
            PAGE_WIDTH - MARGIN_X,
            PAGE_HEIGHT - 32f,
            footerPaint.apply { textAlign = Paint.Align.RIGHT }
        )

        doc.finishPage(page)
        val safeInv = sale.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val outFile = File(pdfDir(context), "business_invoice_${safeInv}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generatePurchaseInvoicePdf(
        context: Context,
        businessName: String,
        purchase: PurchaseEntity,
        items: List<PurchaseItemEntity>,
        currencyCode: String,
        isUrdu: Boolean,
    ): File {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val canvas = page.canvas

        val bodyFont = loadTypeface(context, isUrdu, bold = false)
        val boldFont = loadTypeface(context, isUrdu, bold = true)
        val monoFont = loadMonoTypeface(context, bold = true)

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), Paint().apply { color = Color.WHITE })

        val headerFill = Paint().apply { color = brandBlue; style = Paint.Style.FILL }
        val cardFill = Paint().apply { color = tintSurface; style = Paint.Style.FILL }
        val strokePaint = Paint().apply { color = borderGray; style = Paint.Style.STROKE; strokeWidth = 1f }
        val tableHeaderFill = Paint().apply { color = tableHeaderTint; style = Paint.Style.FILL }
        val divider = Paint().apply { color = borderGray; strokeWidth = 0.8f }

        var y = 32f
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 76f), 10f, 10f, headerFill)
        canvas.drawText(
            businessName.ifBlank { "Aadi-ERP Business" },
            MARGIN_X + 18f,
            y + 32f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 19f; typeface = boldFont }
        )
        canvas.drawText(
            if (isUrdu) "کاروباری خریداری بل / واؤچر" else "OFFICIAL PURCHASE VOUCHER & BILL",
            MARGIN_X + 18f,
            y + 54f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 255, 255, 255); textSize = 10.5f; typeface = bodyFont }
        )
        val rightHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 11f; typeface = monoFont; textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(purchase.invoiceNumber, PAGE_WIDTH - MARGIN_X - 18f, y + 32f, rightHeader)
        canvas.drawText(purchase.status.labelEn.uppercase(Locale.US), PAGE_WIDTH - MARGIN_X - 18f, y + 52f, rightHeader.apply { textSize = 9.5f })

        y += 94f

        val payableDue = (purchase.totalAmountMinor - purchase.paidMinor).coerceAtLeast(0L)
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 84f), 10f, 10f, cardFill)
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 84f), 10f, 10f, strokePaint)

        canvas.drawText(
            if (isUrdu) "کل خریداری رقم" else "PURCHASE TOTAL",
            MARGIN_X + 16f,
            y + 24f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 10f; typeface = boldFont }
        )
        canvas.drawText(
            MoneyFormat.format(purchase.totalAmountMinor, currencyCode),
            MARGIN_X + 16f,
            y + 56f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = brandBlue; textSize = 23f; typeface = monoFont }
        )

        val rightStatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900; textSize = 10.5f; typeface = monoFont; textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Paid: ${MoneyFormat.format(purchase.paidMinor, currencyCode)}", PAGE_WIDTH - MARGIN_X - 16f, y + 30f, rightStatPaint.apply { color = greenInk })
        canvas.drawText("Payable Due: ${MoneyFormat.format(payableDue, currencyCode)}", PAGE_WIDTH - MARGIN_X - 16f, y + 54f, rightStatPaint.apply { color = if (payableDue > 0L) redInk else slate900 })

        y += 100f

        val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 10.5f; typeface = bodyFont }
        val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 10.5f; typeface = boldFont }

        if (items.isNotEmpty()) {
            canvas.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 22f, tableHeaderFill)
            val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 8.8f; typeface = boldFont }
            val hpR = Paint(hp).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(if (isUrdu) "پروڈکٹ" else "Product / Item", MARGIN_X + 6f, y + 14f, hp)
            canvas.drawText(if (isUrdu) "مقدار" else "Qty", MARGIN_X + 305f, y + 14f, hpR)
            canvas.drawText(if (isUrdu) "ریٹ" else "Rate", MARGIN_X + 405f, y + 14f, hpR)
            canvas.drawText(if (isUrdu) "کل" else "Line Total", PAGE_WIDTH - MARGIN_X - 6f, y + 14f, hpR)
            y += 26f

            val itemP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 9.2f; typeface = bodyFont }
            val itemMonoR = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 9.2f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
            items.take(12).forEach { item ->
                canvas.drawText(item.productName.take(36), MARGIN_X + 6f, y + 12f, itemP)
                canvas.drawText("${trimQty(item.quantity)} ${item.unit}", MARGIN_X + 305f, y + 12f, itemMonoR)
                canvas.drawText(MoneyFormat.minorToEditString(item.unitPriceMinor), MARGIN_X + 405f, y + 12f, itemMonoR)
                canvas.drawText(MoneyFormat.format(item.lineTotalMinor, currencyCode), PAGE_WIDTH - MARGIN_X - 6f, y + 12f, itemMonoR)
                canvas.drawLine(MARGIN_X, y + 18f, PAGE_WIDTH - MARGIN_X, y + 18f, divider)
                y += 21f
            }
            if (items.size > 12) {
                canvas.drawText("+${items.size - 12} more items...", MARGIN_X + 6f, y + 12f, keyPaint)
                y += 18f
            }
            y += 10f
        }

        val rows = mutableListOf(
            (if (isUrdu) "بل نمبر" else "Purchase Invoice") to purchase.invoiceNumber,
            (if (isUrdu) "سپلائر" else "Supplier") to purchase.supplierNameSnapshot,
            (if (isUrdu) "تاریخ" else "Purchase Date") to DateFormatUtil.formatDateTime(purchase.purchaseDateMillis, isUrdu),
            (if (isUrdu) "تفصیل" else "Description") to purchase.description,
        )
        if (purchase.additionalExpenseMinor > 0L) {
            rows.add((if (isUrdu) "اضافی اخراجات" else "Additional Expenses") to MoneyFormat.format(purchase.additionalExpenseMinor, currencyCode))
        }
        rows.add((if (isUrdu) "کل رقم" else "Total Amount") to MoneyFormat.format(purchase.totalAmountMinor, currencyCode))
        rows.add((if (isUrdu) "ادا شدہ رقم" else "Paid Amount") to MoneyFormat.format(purchase.paidMinor, currencyCode))
        rows.add((if (isUrdu) "واجب الادا" else "Remaining Payable") to MoneyFormat.format(payableDue, currencyCode))
        rows.add((if (isUrdu) "ادائیگی کا طریقہ" else "Payment Method") to purchase.paymentMethod)

        for ((k, v) in rows) {
            val layout = StaticLayout.Builder.obtain(v, 0, v.length, valPaint, (CONTENT_WIDTH * 0.56f).toInt())
                .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
                .build()
            val rowH = maxOf(20f, layout.height + 8f)
            canvas.drawText(k, MARGIN_X + 6f, y + 13f, keyPaint)
            canvas.save()
            canvas.translate(MARGIN_X + CONTENT_WIDTH * 0.44f, y + 2f)
            layout.draw(canvas)
            canvas.restore()
            canvas.drawLine(MARGIN_X, y + rowH, PAGE_WIDTH - MARGIN_X, y + rowH, divider)
            y += rowH + 3f
        }

        if (purchase.note.isNotBlank()) {
            y += 10f
            canvas.drawText("${if (isUrdu) "نوٹ" else "Notes"}: ${purchase.note}", MARGIN_X + 6f, y + 12f, keyPaint)
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 9f; typeface = bodyFont }
        canvas.drawLine(MARGIN_X, PAGE_HEIGHT - 52f, PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 52f, divider)
        canvas.drawText(
            "Aadi-ERP Business • ${DateFormatUtil.formatDateTime(System.currentTimeMillis(), isUrdu)}",
            MARGIN_X,
            PAGE_HEIGHT - 32f,
            footerPaint
        )
        canvas.drawText(
            "Offline Verified Voucher",
            PAGE_WIDTH - MARGIN_X,
            PAGE_HEIGHT - 32f,
            footerPaint.apply { textAlign = Paint.Align.RIGHT }
        )

        doc.finishPage(page)
        val safeInv = purchase.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val outFile = File(pdfDir(context), "business_purchase_${safeInv}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateCustomerStatementPdf(
        context: Context,
        businessName: String,
        report: CustomerStatementReport,
        currencyCode: String,
        isUrdu: Boolean,
    ): File {
        val doc = PdfDocument()
        val bodyFont = loadTypeface(context, isUrdu, bold = false)
        val boldFont = loadTypeface(context, isUrdu, bold = true)
        val monoFont = loadMonoTypeface(context, bold = true)

        val bgWhite = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
        val headerFill = Paint().apply { color = brandBlue; style = Paint.Style.FILL }
        val cardFill = Paint().apply { color = tintSurface; style = Paint.Style.FILL }
        val strokePaint = Paint().apply { color = borderGray; style = Paint.Style.STROKE; strokeWidth = 1f }
        val tableHeaderFill = Paint().apply { color = tableHeaderTint; style = Paint.Style.FILL }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgWhite)

        var y = 30f
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 66f), 8f, 8f, headerFill)
        canvas.drawText(
            businessName.ifBlank { "Aadi-ERP Business" },
            MARGIN_X + 16f,
            y + 28f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 17f; typeface = boldFont }
        )
        canvas.drawText(
            if (isUrdu) "کسٹمر کھاتہ اسٹیٹمنٹ" else "CUSTOMER LEDGER STATEMENT",
            MARGIN_X + 16f,
            y + 48f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 255, 255, 255); textSize = 10f; typeface = bodyFont }
        )
        val rightHdr = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 9.5f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        canvas.drawText("CUST #${report.customer.id}", PAGE_WIDTH - MARGIN_X - 16f, y + 28f, rightHdr)
        canvas.drawText(DateFormatUtil.formatDate(report.generatedAtMillis, isUrdu), PAGE_WIDTH - MARGIN_X - 16f, y + 46f, rightHdr)
        y += 78f

        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 60f), 8f, 8f, cardFill)
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 60f), 8f, 8f, strokePaint)
        canvas.drawText(report.customer.name, MARGIN_X + 14f, y + 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 12.5f; typeface = boldFont })
        val contact = listOf(report.customer.phone, report.customer.address).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Customer Account" }
        canvas.drawText(contact, MARGIN_X + 14f, y + 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 9.5f; typeface = bodyFont })
        y += 72f

        val cards = listOf(
            "Opening Balance" to MoneyFormat.format(report.customer.openingBalanceMinor, currencyCode),
            "Total Sales" to MoneyFormat.format(report.summary.totalSalesMinor, currencyCode),
            "Payments Received" to MoneyFormat.format(report.summary.totalPaymentsReceivedMinor, currencyCode),
            "Outstanding Due" to MoneyFormat.format(report.summary.outstandingBalanceMinor, currencyCode),
        )
        y = drawMetricGrid(canvas, cards, y, 2, cardFill, strokePaint, bodyFont, monoFont)

        fun drawHeader(atY: Float): Float {
            canvas.drawRect(MARGIN_X, atY, PAGE_WIDTH - MARGIN_X, atY + 22f, tableHeaderFill)
            val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 8.5f; typeface = boldFont }
            val hpR = Paint(hp).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("Date", MARGIN_X + 4f, atY + 14f, hp)
            canvas.drawText("Ref", MARGIN_X + 68f, atY + 14f, hp)
            canvas.drawText("Description / Account", MARGIN_X + 132f, atY + 14f, hp)
            canvas.drawText("Billed", MARGIN_X + 382f, atY + 14f, hpR)
            canvas.drawText("Paid/Cr", MARGIN_X + 448f, atY + 14f, hpR)
            canvas.drawText("Balance", PAGE_WIDTH - MARGIN_X - 4f, atY + 14f, hpR)
            return atY + 24f
        }

        fun drawFooter(c: Canvas, pNum: Int) {
            val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 8.5f; typeface = bodyFont }
            c.drawLine(MARGIN_X, PAGE_HEIGHT - 38f, PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 38f, strokePaint)
            c.drawText("Aadi-ERP • Customer Ledger Statement", MARGIN_X, PAGE_HEIGHT - 22f, fp)
            c.drawText("Page $pNum", PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 22f, fp.apply { textAlign = Paint.Align.RIGHT })
        }

        y = drawHeader(y)
        val cellP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 8.2f; typeface = bodyFont }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 7.4f; typeface = bodyFont }
        val debP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = redInk; textSize = 8.2f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        val credP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = greenInk; textSize = 8.2f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        val balP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 8.2f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        val rowDiv = Paint().apply { color = borderGray; strokeWidth = 0.6f }
        val df = SimpleDateFormat("dd MMM yy", Locale.US)

        if (report.rows.isEmpty()) {
            canvas.drawText("No customer transactions in this range.", MARGIN_X + 8f, y + 18f, cellP)
        } else {
            for (r in report.rows) {
                if (y + 30f > PAGE_HEIGHT - 46f) {
                    drawFooter(canvas, pageNum)
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgWhite)
                    y = drawHeader(32f)
                }
                canvas.drawText(df.format(Date(r.timestamp)), MARGIN_X + 4f, y + 11f, cellP)
                canvas.drawText(r.reference.take(11), MARGIN_X + 68f, y + 11f, cellP)
                canvas.drawText(r.description.take(30), MARGIN_X + 132f, y + 11f, cellP)
                canvas.drawText("${if (isUrdu) r.typeLabelUr else r.typeLabelEn} • ${r.accountName}".take(34), MARGIN_X + 132f, y + 21f, subP)
                canvas.drawText(if (r.debitMinor > 0L) MoneyFormat.minorToEditString(r.debitMinor) else "-", MARGIN_X + 382f, y + 14f, debP)
                canvas.drawText(if (r.creditMinor > 0L) MoneyFormat.minorToEditString(r.creditMinor) else "-", MARGIN_X + 448f, y + 14f, credP)
                canvas.drawText(MoneyFormat.minorToEditString(r.runningBalanceMinor), PAGE_WIDTH - MARGIN_X - 4f, y + 14f, balP)
                canvas.drawLine(MARGIN_X, y + 25f, PAGE_WIDTH - MARGIN_X, y + 25f, rowDiv)
                y += 27f
            }
        }

        drawFooter(canvas, pageNum)
        doc.finishPage(page)
        val safeName = report.customer.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "customer" }
        val outFile = File(pdfDir(context), "customer_statement_${safeName}_${report.customer.id}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateSupplierStatementPdf(
        context: Context,
        businessName: String,
        report: SupplierStatementReport,
        currencyCode: String,
        isUrdu: Boolean,
    ): File {
        val doc = PdfDocument()
        val bodyFont = loadTypeface(context, isUrdu, bold = false)
        val boldFont = loadTypeface(context, isUrdu, bold = true)
        val monoFont = loadMonoTypeface(context, bold = true)

        val bgWhite = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
        val headerFill = Paint().apply { color = brandBlue; style = Paint.Style.FILL }
        val cardFill = Paint().apply { color = tintSurface; style = Paint.Style.FILL }
        val strokePaint = Paint().apply { color = borderGray; style = Paint.Style.STROKE; strokeWidth = 1f }
        val tableHeaderFill = Paint().apply { color = tableHeaderTint; style = Paint.Style.FILL }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgWhite)

        var y = 30f
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 66f), 8f, 8f, headerFill)
        canvas.drawText(
            businessName.ifBlank { "Aadi-ERP Business" },
            MARGIN_X + 16f,
            y + 28f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 17f; typeface = boldFont }
        )
        canvas.drawText(
            if (isUrdu) "سپلائر کھاتہ اسٹیٹمنٹ" else "SUPPLIER PAYABLE STATEMENT",
            MARGIN_X + 16f,
            y + 48f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 255, 255, 255); textSize = 10f; typeface = bodyFont }
        )
        val rightHdr = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 9.5f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        canvas.drawText("SUP #${report.supplier.id}", PAGE_WIDTH - MARGIN_X - 16f, y + 28f, rightHdr)
        canvas.drawText(DateFormatUtil.formatDate(report.generatedAtMillis, isUrdu), PAGE_WIDTH - MARGIN_X - 16f, y + 46f, rightHdr)
        y += 78f

        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 60f), 8f, 8f, cardFill)
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 60f), 8f, 8f, strokePaint)
        canvas.drawText(report.supplier.name, MARGIN_X + 14f, y + 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 12.5f; typeface = boldFont })
        val contact = listOf(report.supplier.phone, report.supplier.address).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Supplier Account" }
        canvas.drawText(contact, MARGIN_X + 14f, y + 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 9.5f; typeface = bodyFont })
        y += 72f

        val cards = listOf(
            "Opening Payable" to MoneyFormat.format(report.supplier.openingPayableMinor, currencyCode),
            "Total Purchases" to MoneyFormat.format(report.summary.totalPurchasesMinor, currencyCode),
            "Payments Made" to MoneyFormat.format(report.summary.totalPaymentsMadeMinor, currencyCode),
            "Outstanding Payable" to MoneyFormat.format(report.summary.outstandingPayableMinor, currencyCode),
        )
        y = drawMetricGrid(canvas, cards, y, 2, cardFill, strokePaint, bodyFont, monoFont)

        fun drawHeader(atY: Float): Float {
            canvas.drawRect(MARGIN_X, atY, PAGE_WIDTH - MARGIN_X, atY + 22f, tableHeaderFill)
            val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 8.5f; typeface = boldFont }
            val hpR = Paint(hp).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("Date", MARGIN_X + 4f, atY + 14f, hp)
            canvas.drawText("Ref", MARGIN_X + 68f, atY + 14f, hp)
            canvas.drawText("Description / Account", MARGIN_X + 132f, atY + 14f, hp)
            canvas.drawText("Paid", MARGIN_X + 382f, atY + 14f, hpR)
            canvas.drawText("Purchased", MARGIN_X + 448f, atY + 14f, hpR)
            canvas.drawText("Payable", PAGE_WIDTH - MARGIN_X - 4f, atY + 14f, hpR)
            return atY + 24f
        }

        fun drawFooter(c: Canvas, pNum: Int) {
            val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 8.5f; typeface = bodyFont }
            c.drawLine(MARGIN_X, PAGE_HEIGHT - 38f, PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 38f, strokePaint)
            c.drawText("Aadi-ERP • Supplier Ledger Statement", MARGIN_X, PAGE_HEIGHT - 22f, fp)
            c.drawText("Page $pNum", PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 22f, fp.apply { textAlign = Paint.Align.RIGHT })
        }

        y = drawHeader(y)
        val cellP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 8.2f; typeface = bodyFont }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 7.4f; typeface = bodyFont }
        val paidP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = greenInk; textSize = 8.2f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        val purP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = redInk; textSize = 8.2f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        val balP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 8.2f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        val rowDiv = Paint().apply { color = borderGray; strokeWidth = 0.6f }
        val df = SimpleDateFormat("dd MMM yy", Locale.US)

        if (report.rows.isEmpty()) {
            canvas.drawText("No supplier transactions in this range.", MARGIN_X + 8f, y + 18f, cellP)
        } else {
            for (r in report.rows) {
                if (y + 30f > PAGE_HEIGHT - 46f) {
                    drawFooter(canvas, pageNum)
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgWhite)
                    y = drawHeader(32f)
                }
                canvas.drawText(df.format(Date(r.timestamp)), MARGIN_X + 4f, y + 11f, cellP)
                canvas.drawText(r.reference.take(11), MARGIN_X + 68f, y + 11f, cellP)
                canvas.drawText(r.description.take(30), MARGIN_X + 132f, y + 11f, cellP)
                canvas.drawText("${if (isUrdu) r.typeLabelUr else r.typeLabelEn} • ${r.accountName}".take(34), MARGIN_X + 132f, y + 21f, subP)
                canvas.drawText(if (r.debitMinor > 0L) MoneyFormat.minorToEditString(r.debitMinor) else "-", MARGIN_X + 382f, y + 14f, paidP)
                canvas.drawText(if (r.creditMinor > 0L) MoneyFormat.minorToEditString(r.creditMinor) else "-", MARGIN_X + 448f, y + 14f, purP)
                canvas.drawText(MoneyFormat.minorToEditString(r.runningBalanceMinor), PAGE_WIDTH - MARGIN_X - 4f, y + 14f, balP)
                canvas.drawLine(MARGIN_X, y + 25f, PAGE_WIDTH - MARGIN_X, y + 25f, rowDiv)
                y += 27f
            }
        }

        drawFooter(canvas, pageNum)
        doc.finishPage(page)
        val safeName = report.supplier.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "supplier" }
        val outFile = File(pdfDir(context), "supplier_statement_${safeName}_${report.supplier.id}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateBusinessFinancialReportPdf(
        context: Context,
        businessName: String,
        periodLabel: String,
        reports: BusinessFinancialReports,
        currencyCode: String,
        isUrdu: Boolean,
    ): File {
        val doc = PdfDocument()
        val bodyFont = loadTypeface(context, isUrdu, bold = false)
        val boldFont = loadTypeface(context, isUrdu, bold = true)
        val monoFont = loadMonoTypeface(context, bold = true)

        val bgWhite = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
        val headerFill = Paint().apply { color = brandBlue; style = Paint.Style.FILL }
        val cardFill = Paint().apply { color = tintSurface; style = Paint.Style.FILL }
        val strokePaint = Paint().apply { color = borderGray; style = Paint.Style.STROKE; strokeWidth = 1f }
        val secTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = brandBlue; textSize = 11.5f; typeface = boldFont }
        val rowKeyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 9.5f; typeface = bodyFont }
        val rowValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 9.5f; typeface = monoFont; textAlign = Paint.Align.RIGHT }
        val divPaint = Paint().apply { color = borderGray; strokeWidth = 0.7f }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgWhite)

        fun finishAndStartNextPage(): Float {
            val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 8.5f; typeface = bodyFont }
            canvas.drawLine(MARGIN_X, PAGE_HEIGHT - 36f, PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 36f, strokePaint)
            canvas.drawText("Aadi-ERP Business • Financial Report", MARGIN_X, PAGE_HEIGHT - 20f, fp)
            canvas.drawText("Page $pageNum", PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 20f, fp.apply { textAlign = Paint.Align.RIGHT })
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            canvas = page.canvas
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgWhite)
            return 34f
        }

        var y = 30f
        canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 66f), 8f, 8f, headerFill)
        canvas.drawText(
            businessName.ifBlank { "Aadi-ERP Business" },
            MARGIN_X + 16f,
            y + 28f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 17f; typeface = boldFont }
        )
        canvas.drawText(
            "COMPREHENSIVE BUSINESS FINANCIAL REPORT • $periodLabel",
            MARGIN_X + 16f,
            y + 48f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 255, 255, 255); textSize = 9.5f; typeface = bodyFont }
        )
        y += 80f

        val cf = reports.cashFlow

        val kpiCards = listOf(
            "Available Cash & Bank" to MoneyFormat.format(reports.totalAvailableBalanceMinor, currencyCode),
            "Net Sales" to MoneyFormat.format(reports.netSalesMinor, currencyCode),
            "Invested (Purchases + Exp)" to MoneyFormat.format(reports.totalInvestedSpentMinor, currencyCode),
            "Actual Net Cash Flow" to MoneyFormat.format(cf.netCashFlowMinor, currencyCode),
            "Total Purchases" to MoneyFormat.format(reports.purchaseTotalMinor, currencyCode),
            "Receivables / Payables" to "${MoneyFormat.format(reports.totalReceivablesMinor, currencyCode)} / ${MoneyFormat.format(reports.totalPayablesMinor, currencyCode)}",
        )
        y = drawMetricGrid(canvas, kpiCards, y, 2, cardFill, strokePaint, bodyFont, monoFont)

        fun drawSectionRows(title: String, rows: List<Pair<String, String>>) {
            if (y + 40f + rows.size * 18f > PAGE_HEIGHT - 46f) {
                y = finishAndStartNextPage()
            }
            canvas.drawText(title, MARGIN_X, y + 12f, secTitlePaint)
            y += 20f
            rows.forEach { (k, v) ->
                if (y + 20f > PAGE_HEIGHT - 44f) y = finishAndStartNextPage()
                canvas.drawText(k, MARGIN_X + 6f, y + 12f, rowKeyPaint)
                canvas.drawText(v, PAGE_WIDTH - MARGIN_X - 6f, y + 12f, rowValPaint)
                canvas.drawLine(MARGIN_X, y + 17f, PAGE_WIDTH - MARGIN_X, y + 17f, divPaint)
                y += 19f
            }
            y += 12f
        }

        val allocationRows = reports.accountAllocations
            .filter { !it.account.isArchived }
            .map { alloc ->
                "${alloc.account.name} (In: ${MoneyFormat.minorToEditString(alloc.totalReceivedMinor)} | Out: ${MoneyFormat.minorToEditString(alloc.totalPaidMinor)})" to
                    MoneyFormat.format(alloc.currentBalanceMinor, currencyCode)
            } + listOf(
            "Total Available Business Balance" to MoneyFormat.format(reports.totalAvailableBalanceMinor, currencyCode),
            "Total Invested / Spent (Period)" to MoneyFormat.format(reports.totalInvestedSpentMinor, currencyCode),
        )
        drawSectionRows("1. MONEY ALLOCATION & ACCOUNT BALANCES", allocationRows)

        drawSectionRows(
            "2. ACTUAL CASH FLOW STATEMENT",
            listOf(
                "Customer Payments Collected" to MoneyFormat.format(cf.customerPaymentsReceivedMinor, currencyCode),
                "Other Business Income Received" to MoneyFormat.format(cf.otherIncomeReceivedMinor, currencyCode),
                "Total Money Received" to MoneyFormat.format(cf.totalCashInflowMinor, currencyCode),
                "Supplier Payments Paid" to MoneyFormat.format(cf.supplierPaymentsPaidMinor, currencyCode),
                "Operating Expenses Paid" to MoneyFormat.format(cf.operatingExpensesPaidMinor, currencyCode),
                "Sales Return Cash Refunds" to MoneyFormat.format(cf.saleReturnRefundsMinor, currencyCode),
                "Total Money Paid" to MoneyFormat.format(cf.totalCashOutflowMinor, currencyCode),
                "Net Cash Movement" to MoneyFormat.format(cf.netCashFlowMinor, currencyCode),
                "Internal Account Transfers (Neutral)" to MoneyFormat.format(cf.internalTransfersVolumeMinor, currencyCode),
            )
        )

        drawSectionRows(
            "3. PURCHASE & EXPENSE SUMMARY",
            listOf(
                "Total Purchases (${reports.purchaseCount})" to MoneyFormat.format(reports.purchaseTotalMinor, currencyCode),
                "Goods Subtotal" to MoneyFormat.format(reports.purchaseGoodsSubtotalMinor, currencyCode),
                "Paid to Suppliers on Period Purchases" to MoneyFormat.format(reports.purchasePaidMinor, currencyCode),
                "Remaining Payable on Period Purchases" to MoneyFormat.format(reports.purchaseRemainingPayableMinor, currencyCode),
            ) + reports.expenseBreakdown.map {
                "${it.nameEn} (${it.sharePercent}%)" to MoneyFormat.format(it.amountMinor, currencyCode)
            }
        )

        if (reports.dailySales.isNotEmpty()) {
            drawSectionRows(
                "4. DAILY SALES SUMMARY",
                reports.dailySales.take(15).map { d ->
                    "${d.dateLabel} (${d.invoiceCount} inv)" to MoneyFormat.format(d.netSalesMinor, currencyCode)
                }
            )
        }

        if (reports.receivables.isNotEmpty()) {
            drawSectionRows(
                "5. CUSTOMER RECEIVABLES",
                reports.receivables.take(15).map { c ->
                    "${c.customer.name} (${c.unpaidInvoiceCount} unpaid)" to MoneyFormat.format(c.outstandingBalanceMinor, currencyCode)
                }
            )
        }

        if (reports.payables.isNotEmpty()) {
            drawSectionRows(
                "6. SUPPLIER PAYABLES",
                reports.payables.take(15).map { s ->
                    "${s.supplier.name} (${s.unpaidPurchaseCount} unpaid)" to MoneyFormat.format(s.outstandingPayableMinor, currencyCode)
                }
            )
        }

        val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 8.5f; typeface = bodyFont }
        canvas.drawLine(MARGIN_X, PAGE_HEIGHT - 36f, PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 36f, strokePaint)
        canvas.drawText("Aadi-ERP Business • Offline Verified Report", MARGIN_X, PAGE_HEIGHT - 20f, fp)
        canvas.drawText("Page $pageNum", PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 20f, fp.apply { textAlign = Paint.Align.RIGHT })

        doc.finishPage(page)
        val outFile = File(pdfDir(context), "business_financial_report_${System.currentTimeMillis() / 1000}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    private fun drawMetricGrid(
        canvas: Canvas,
        items: List<Pair<String, String>>,
        startY: Float,
        columns: Int,
        cardFill: Paint,
        strokePaint: Paint,
        bodyFont: Typeface,
        monoFont: Typeface,
    ): Float {
        val gap = 8f
        val cellW = (CONTENT_WIDTH - gap * (columns - 1)) / columns.toFloat()
        val cellH = 38f
        items.forEachIndexed { idx, (label, value) ->
            val col = idx % columns
            val row = idx / columns
            val cx = MARGIN_X + col * (cellW + gap)
            val cy = startY + row * (cellH + gap)
            canvas.drawRoundRect(RectF(cx, cy, cx + cellW, cy + cellH), 6f, 6f, cardFill)
            canvas.drawRoundRect(RectF(cx, cy, cx + cellW, cy + cellH), 6f, 6f, strokePaint)
            canvas.drawText(
                label,
                cx + 8f,
                cy + 14f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate600; textSize = 8.2f; typeface = bodyFont }
            )
            canvas.drawText(
                value,
                cx + 8f,
                cy + 30f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate900; textSize = 10f; typeface = monoFont }
            )
        }
        val rowsCount = (items.size + columns - 1) / columns
        return startY + rowsCount * (cellH + gap) + 8f
    }

    private fun trimQty(qty: Double): String {
        val longVal = qty.toLong()
        return if (qty == longVal.toDouble()) longVal.toString() else String.format(Locale.US, "%.2f", qty)
    }
}
