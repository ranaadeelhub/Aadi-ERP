package com.example.assistant

import com.example.business.db.BusinessAccountType
import com.example.business.db.BusinessLedgerType
import com.example.data.db.AccountType
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.concurrent.atomic.AtomicLong

/**
 * Strictly read-only, Business-profile-isolated query handler for the BATVIO Offline Assistant.
 * Never reads or mixes Personal Finance records.
 */
object BatvioBusinessAssistantHandler {

    fun handle(
        parsed: ParsedAssistantQuery,
        biz: AssistantBusinessSnapshot,
        lang: AssistantLanguage,
        context: AssistantConversationContext,
        nextId: AtomicLong,
    ): AssistantTurnResult {
        val badge = "Business • ${biz.businessName}"
        val cur = biz.currencyCode
        val activeAccounts = biz.accounts.filter { !it.isArchived }
        val accountMap = biz.accounts.associateBy { it.id }
        val categoryMap = biz.categories.associateBy { it.id }
        val activeSales = biz.sales.filter { !it.isVoided }
        val activePurchases = biz.purchases.filter { !it.isVoided }
        val activeLedger = biz.ledgerEntries.filter { !it.isVoided }

        fun makeMsg(
            title: String,
            text: String,
            lines: List<AssistantSummaryLine> = emptyList(),
            chartBars: List<AssistantChartBar> = emptyList(),
            related: List<AssistantRelatedTx> = emptyList(),
            followUps: List<String> = emptyList(),
            note: String = "",
            noData: Boolean = false,
            viewAll: Boolean = false,
        ) = AssistantMessage(
            id = nextId.incrementAndGet(),
            isUser = false,
            title = title,
            text = text,
            summaryLines = lines,
            chartBars = chartBars,
            relatedTransactions = related,
            followUpSuggestions = followUps,
            note = note,
            noDataFound = noData,
            showViewAllAction = viewAll,
            profileBadge = badge,
            responseLanguage = lang,
        )

        val defaultFollowUps = when (lang) {
            AssistantLanguage.URDU_SCRIPT -> listOf(
                "اس مہینے فروخت اور خریداری بتائیں",
                "کسٹمرز سے کتنے پیسے لینے ہیں؟",
                "سپلائرز کو کتنی ادائیگی باقی ہے؟",
            )
            AssistantLanguage.ENGLISH -> listOf(
                "Explain this report in more detail",
                "Compare with last month",
                "Customer dues remaining?",
            )
            AssistantLanguage.ROMAN_URDU -> listOf(
                "Is report ko aur detail se samjhao",
                "Ab pichle month se compare karo",
                "Mere customers ke total kitne paise lene hain?",
            )
        }

        return when (parsed) {
            is ParsedAssistantQuery.BusinessCustomerDues -> {
                val summaries = if (parsed.customerName != null) {
                    biz.customerSummaries.filter {
                        SmartQueryParser.normalize(it.customer.name)
                            .contains(SmartQueryParser.normalize(parsed.customerName))
                    }
                } else {
                    biz.customerSummaries
                }
                val totalReceivable = summaries.sumOf { it.outstandingBalanceMinor.coerceAtLeast(0L) }
                val outstandingList = summaries.filter { it.outstandingBalanceMinor > 0L }
                    .sortedByDescending { it.outstandingBalanceMinor }

                if (summaries.isEmpty()) {
                    val msg = makeMsg(
                        title = if (lang == AssistantLanguage.ENGLISH) "Customer Dues" else "Customer Dues (Wasooli)",
                        text = if (lang == AssistantLanguage.ENGLISH) {
                            "No matching customer records found in ${biz.businessName}."
                        } else {
                            "${biz.businessName} mein koi matching customer record mojood nahi hai."
                        },
                        followUps = defaultFollowUps,
                        noData = true,
                    )
                    return AssistantTurnResult(msg, context.copy(lastProfile = AssistantProfileType.BUSINESS, lastBusinessId = biz.businessId, lastIntentKey = "customer_dues", lastLanguage = lang))
                }

                val lines = mutableListOf<AssistantSummaryLine>()
                lines.add(
                    AssistantSummaryLine(
                        if (lang == AssistantLanguage.ENGLISH) "Total Customer Receivable" else "Total Wasooli (Customers Se Lene)",
                        MoneyFormat.format(totalReceivable, cur),
                        if (totalReceivable > 0) AssistantTone.WARNING else AssistantTone.INCOME,
                    )
                )
                lines.add(
                    AssistantSummaryLine(
                        if (lang == AssistantLanguage.ENGLISH) "Customers with Dues" else "Baqi Udhar Wale Customers",
                        "${outstandingList.size} / ${summaries.size}",
                        AssistantTone.NEUTRAL,
                    )
                )
                outstandingList.take(12).forEach { cs ->
                    lines.add(
                        AssistantSummaryLine(
                            "${cs.customer.name} (${cs.unpaidInvoiceCount} unpaid)",
                            MoneyFormat.format(cs.outstandingBalanceMinor, cur),
                            AssistantTone.EXPENSE,
                        )
                    )
                }

                val text = buildString {
                    if (lang == AssistantLanguage.ENGLISH) {
                        append("In ${biz.businessName}, customers owe a total of ${MoneyFormat.format(totalReceivable, cur)}.")
                        if (outstandingList.isEmpty()) {
                            append("\nAll customer invoices are currently settled.")
                        } else {
                            append("\n\nCustomer breakdown (highest due first):")
                            outstandingList.take(5).forEach {
                                append("\n- ${it.customer.name}: ${MoneyFormat.format(it.outstandingBalanceMinor, cur)} (${it.unpaidInvoiceCount} unpaid invoice(s))")
                            }
                        }
                    } else {
                        append("${biz.businessName} mein aapke customers se total ${MoneyFormat.format(totalReceivable, cur)} lene baqi hain.")
                        if (outstandingList.isEmpty()) {
                            append("\nTamam customers ka hisab clear hai.")
                        } else {
                            append("\n\nCustomer breakdown (sab se zyada baqi pehle):")
                            outstandingList.take(5).forEach {
                                append("\n- ${it.customer.name}: ${MoneyFormat.format(it.outstandingBalanceMinor, cur)} (${it.unpaidInvoiceCount} unpaid bill)")
                            }
                        }
                    }
                }

                val msg = makeMsg(
                    title = if (lang == AssistantLanguage.ENGLISH) "Customer Receivables" else "Customer Wasooli Report",
                    text = text,
                    lines = lines,
                    followUps = if (lang == AssistantLanguage.ENGLISH) {
                        listOf("How much is payable to suppliers?", "Total sales this month?", "Business cash and bank balances?")
                    } else {
                        listOf("Suppliers ko kitni payment deni baqi hai?", "Is month total sales kitni hain?", "Mere cash aur bank account mein kitne paise hain?")
                    },
                    note = "Calculated strictly from ${biz.businessName} sales, returns, and customer payments.",
                    viewAll = true,
                )
                AssistantTurnResult(
                    msg,
                    context.copy(
                        lastProfile = AssistantProfileType.BUSINESS,
                        lastBusinessId = biz.businessId,
                        lastIntentKey = "customer_dues",
                        lastCustomerName = parsed.customerName,
                        lastLanguage = lang,
                        lastDetailed = parsed.detailed,
                        turnCount = context.turnCount + 1,
                    )
                )
            }

            is ParsedAssistantQuery.BusinessSupplierPayables -> {
                val summaries = if (parsed.supplierName != null) {
                    biz.supplierSummaries.filter {
                        SmartQueryParser.normalize(it.supplier.name)
                            .contains(SmartQueryParser.normalize(parsed.supplierName))
                    }
                } else {
                    biz.supplierSummaries
                }
                val totalPayable = summaries.sumOf { it.outstandingPayableMinor.coerceAtLeast(0L) }
                val unpaidList = summaries.filter { it.outstandingPayableMinor > 0L }
                    .sortedByDescending { it.outstandingPayableMinor }

                if (summaries.isEmpty()) {
                    val msg = makeMsg(
                        title = "Supplier Payables",
                        text = if (lang == AssistantLanguage.ENGLISH) {
                            "No matching supplier records found in ${biz.businessName}."
                        } else {
                            "${biz.businessName} mein koi matching supplier record mojood nahi hai."
                        },
                        followUps = defaultFollowUps,
                        noData = true,
                    )
                    return AssistantTurnResult(msg, context.copy(lastProfile = AssistantProfileType.BUSINESS, lastBusinessId = biz.businessId, lastIntentKey = "supplier_payables", lastLanguage = lang))
                }

                val lines = mutableListOf<AssistantSummaryLine>()
                lines.add(
                    AssistantSummaryLine(
                        if (lang == AssistantLanguage.ENGLISH) "Total Payable to Suppliers" else "Total Adaigi (Suppliers Ko Deni Baqi)",
                        MoneyFormat.format(totalPayable, cur),
                        if (totalPayable > 0) AssistantTone.EXPENSE else AssistantTone.INCOME,
                    )
                )
                lines.add(
                    AssistantSummaryLine(
                        if (lang == AssistantLanguage.ENGLISH) "Suppliers with Dues" else "Baqi Payment Wale Suppliers",
                        "${unpaidList.size} / ${summaries.size}",
                        AssistantTone.NEUTRAL,
                    )
                )
                unpaidList.take(12).forEach { ss ->
                    lines.add(
                        AssistantSummaryLine(
                            "${ss.supplier.name} (${ss.unpaidPurchaseCount} unpaid)",
                            MoneyFormat.format(ss.outstandingPayableMinor, cur),
                            AssistantTone.EXPENSE,
                        )
                    )
                }

                val text = buildString {
                    if (lang == AssistantLanguage.ENGLISH) {
                        append("In ${biz.businessName}, total payable to suppliers is ${MoneyFormat.format(totalPayable, cur)}.")
                        if (unpaidList.isEmpty()) {
                            append("\nAll supplier bills are settled.")
                        } else {
                            append("\n\nSupplier breakdown:")
                            unpaidList.take(5).forEach {
                                append("\n- ${it.supplier.name}: ${MoneyFormat.format(it.outstandingPayableMinor, cur)} (${it.unpaidPurchaseCount} unpaid bill(s))")
                            }
                        }
                    } else {
                        append("${biz.businessName} mein suppliers ko total ${MoneyFormat.format(totalPayable, cur)} payment deni baqi hai.")
                        if (unpaidList.isEmpty()) {
                            append("\nTamam suppliers ke bills clear hain.")
                        } else {
                            append("\n\nSupplier breakdown:")
                            unpaidList.take(5).forEach {
                                append("\n- ${it.supplier.name}: ${MoneyFormat.format(it.outstandingPayableMinor, cur)} (${it.unpaidPurchaseCount} unpaid bill)")
                            }
                        }
                    }
                }

                val msg = makeMsg(
                    title = if (lang == AssistantLanguage.ENGLISH) "Supplier Payables" else "Supplier Adaigi Report",
                    text = text,
                    lines = lines,
                    followUps = if (lang == AssistantLanguage.ENGLISH) {
                        listOf("Purchases and attached receipts?", "How much do customers owe me?", "Business cash and bank balances?")
                    } else {
                        listOf("Purchases aur attached receipts ka status batao", "Mere customers ke total kitne paise lene hain?", "Mere cash aur bank account mein kitne paise hain?")
                    },
                    note = "Calculated strictly from ${biz.businessName} purchases and supplier payments.",
                    viewAll = true,
                )
                AssistantTurnResult(
                    msg,
                    context.copy(
                        lastProfile = AssistantProfileType.BUSINESS,
                        lastBusinessId = biz.businessId,
                        lastIntentKey = "supplier_payables",
                        lastSupplierName = parsed.supplierName,
                        lastLanguage = lang,
                        lastDetailed = parsed.detailed,
                        turnCount = context.turnCount + 1,
                    )
                )
            }

            is ParsedAssistantQuery.BusinessSalesSummary -> {
                val range = parsed.range
                val filteredSales = activeSales.filter {
                    range == null || it.saleDateMillis in range.startMillis..range.endMillis
                }.sortedByDescending { it.saleDateMillis }
                val totalSales = filteredSales.sumOf { it.totalAmountMinor }
                val totalCollected = filteredSales.sumOf { it.paidMinor }
                val unpaid = (totalSales - totalCollected).coerceAtLeast(0L)
                val rangeLabel = range?.labelRoman ?: "All Time"

                val lines = listOf(
                    AssistantSummaryLine("Total Sales ($rangeLabel)", MoneyFormat.format(totalSales, cur), AssistantTone.INCOME),
                    AssistantSummaryLine("Received / Paid", MoneyFormat.format(totalCollected, cur), AssistantTone.INCOME),
                    AssistantSummaryLine("Remaining Receivable", MoneyFormat.format(unpaid, cur), if (unpaid > 0) AssistantTone.WARNING else AssistantTone.INCOME),
                    AssistantSummaryLine("Invoices Count", filteredSales.size.toString(), AssistantTone.NEUTRAL),
                )
                val related = filteredSales.take(if (parsed.detailed) 15 else 6).map { s ->
                    AssistantRelatedTx(
                        transaction = null,
                        dateLabel = DateFormatUtil.formatDate(s.saleDateMillis, false),
                        description = "${s.invoiceNumber} • ${s.customerNameSnapshot}",
                        accountName = s.paymentMethod,
                        categoryName = s.status.name,
                        amountFormatted = MoneyFormat.format(s.totalAmountMinor, cur),
                        isIncome = true,
                        isTransfer = false,
                        referenceTag = s.invoiceNumber,
                    )
                }
                val text = if (filteredSales.isEmpty()) {
                    "$rangeLabel ke liye ${biz.businessName} mein koi sales invoice mojood nahi hai."
                } else {
                    "$rangeLabel mein total sales ${MoneyFormat.format(totalSales, cur)} hain (${filteredSales.size} invoices). Is mein se ${MoneyFormat.format(totalCollected, cur)} wasool ho chuke hain aur ${MoneyFormat.format(unpaid, cur)} abhi baqi hain."
                }
                val msg = makeMsg(
                    title = "Business Sales • $rangeLabel",
                    text = text,
                    lines = lines,
                    related = related,
                    followUps = listOf("Aur purchases?", "Ab pichle month se compare karo", "Is report ko aur detail se samjhao"),
                    noData = filteredSales.isEmpty(),
                    viewAll = filteredSales.isNotEmpty(),
                )
                AssistantTurnResult(
                    msg,
                    context.copy(
                        lastProfile = AssistantProfileType.BUSINESS,
                        lastBusinessId = biz.businessId,
                        lastIntentKey = "sales_summary",
                        lastFocus = AssistantQueryFocus.INCOME,
                        lastRange = range,
                        lastLanguage = lang,
                        lastDetailed = parsed.detailed,
                        turnCount = context.turnCount + 1,
                    )
                )
            }

            is ParsedAssistantQuery.BusinessPurchasesSummary -> {
                val range = parsed.range
                val inRange = activePurchases.filter {
                    range == null || it.purchaseDateMillis in range.startMillis..range.endMillis
                }.sortedByDescending { it.purchaseDateMillis }
                val withReceipts = inRange.filter { !it.receiptUri.isNullOrBlank() }
                val shown = if (parsed.withReceiptsOnly) withReceipts else inRange
                val totalPur = inRange.sumOf { it.totalAmountMinor }
                val totalPaid = inRange.sumOf { it.paidMinor }
                val remaining = (totalPur - totalPaid).coerceAtLeast(0L)
                val rangeLabel = range?.labelRoman ?: "All Time"

                val lines = listOf(
                    AssistantSummaryLine("Total Purchases ($rangeLabel)", MoneyFormat.format(totalPur, cur), AssistantTone.EXPENSE),
                    AssistantSummaryLine("Paid Amount", MoneyFormat.format(totalPaid, cur), AssistantTone.TRANSFER),
                    AssistantSummaryLine("Remaining Payable", MoneyFormat.format(remaining, cur), if (remaining > 0) AssistantTone.WARNING else AssistantTone.INCOME),
                    AssistantSummaryLine("Attached Receipts", "${withReceipts.size} / ${inRange.size} purchases", AssistantTone.NEUTRAL),
                )
                val related = shown.take(if (parsed.detailed) 15 else 6).map { p ->
                    AssistantRelatedTx(
                        transaction = null,
                        dateLabel = DateFormatUtil.formatDate(p.purchaseDateMillis, false),
                        description = "${p.invoiceNumber} • ${p.supplierNameSnapshot} (${p.description})",
                        accountName = if (!p.receiptUri.isNullOrBlank()) "Receipt Attached" else "No Receipt",
                        categoryName = p.status.name,
                        amountFormatted = MoneyFormat.format(p.totalAmountMinor, cur),
                        isIncome = false,
                        isTransfer = false,
                        referenceTag = p.invoiceNumber,
                    )
                }
                val text = if (inRange.isEmpty()) {
                    "$rangeLabel mein ${biz.businessName} ke liye koi purchase record mojood nahi hai."
                } else if (parsed.withReceiptsOnly) {
                    "$rangeLabel ki ${inRange.size} purchases mein se ${withReceipts.size} ke sath original receipt attached hai (${inRange.size - withReceipts.size} bina receipt ke hain)."
                } else {
                    "$rangeLabel mein total purchases ${MoneyFormat.format(totalPur, cur)} hain (${inRange.size} bills, ${withReceipts.size} attached receipts). Paid: ${MoneyFormat.format(totalPaid, cur)}, Baqi: ${MoneyFormat.format(remaining, cur)}."
                }
                val msg = makeMsg(
                    title = if (parsed.withReceiptsOnly) "Purchase Receipts • $rangeLabel" else "Business Purchases • $rangeLabel",
                    text = text,
                    lines = lines,
                    related = related,
                    followUps = listOf("Suppliers ko kitni payment deni baqi hai?", "Is month total sales kitni hain?", "Is report ko aur detail se samjhao"),
                    noData = shown.isEmpty(),
                    viewAll = shown.isNotEmpty(),
                )
                AssistantTurnResult(
                    msg,
                    context.copy(
                        lastProfile = AssistantProfileType.BUSINESS,
                        lastBusinessId = biz.businessId,
                        lastIntentKey = "purchases_summary",
                        lastRange = range,
                        lastWithReceiptsOnly = parsed.withReceiptsOnly,
                        lastLanguage = lang,
                        lastDetailed = parsed.detailed,
                        turnCount = context.turnCount + 1,
                    )
                )
            }

            is ParsedAssistantQuery.AccountBalance -> {
                val filterTypes = parsed.accountTypes.mapNotNull {
                    when (it) {
                        AccountType.CASH -> BusinessAccountType.CASH
                        AccountType.BANK -> BusinessAccountType.BANK
                        AccountType.JAZZCASH -> BusinessAccountType.JAZZCASH
                        AccountType.EASYPAISA -> BusinessAccountType.EASYPAISA
                        else -> null
                    }
                }.toSet()
                val targets = when {
                    parsed.accountId != null -> activeAccounts.filter { it.id == parsed.accountId }
                    filterTypes.isNotEmpty() -> activeAccounts.filter { it.type in filterTypes }
                    else -> activeAccounts
                }
                val totalBal = targets.sumOf { biz.accountBalances[it.id] ?: 0L }
                val lines = targets.map { acc ->
                    AssistantSummaryLine(
                        "${acc.name} (${acc.type.name})",
                        MoneyFormat.format(biz.accountBalances[acc.id] ?: 0L, cur),
                        if ((biz.accountBalances[acc.id] ?: 0L) >= 0) AssistantTone.BALANCE else AssistantTone.EXPENSE,
                    )
                } + if (targets.size > 1) {
                    listOf(AssistantSummaryLine("Combined Total", MoneyFormat.format(totalBal, cur), AssistantTone.BALANCE))
                } else emptyList()

                val text = if (targets.isEmpty()) {
                    "Requested business account type ${biz.businessName} mein mojood nahi hai."
                } else {
                    "${biz.businessName} ke active accounts ka mojooda balance total ${MoneyFormat.format(totalBal, cur)} hai."
                }
                val msg = makeMsg(
                    title = "Business Account Balances",
                    text = text,
                    lines = lines,
                    followUps = listOf("Is month total sales aur purchases kitni hain?", "Customers se kitne paise lene hain?", "Suppliers ko kitni payment deni baqi hai?"),
                    noData = targets.isEmpty(),
                )
                AssistantTurnResult(
                    msg,
                    context.copy(
                        lastProfile = AssistantProfileType.BUSINESS,
                        lastBusinessId = biz.businessId,
                        lastIntentKey = "account_balance",
                        lastAccountTypes = parsed.accountTypes,
                        lastLanguage = lang,
                        turnCount = context.turnCount + 1,
                    )
                )
            }

            is ParsedAssistantQuery.PeriodComparison -> {
                val curR = parsed.currentRange
                val prevR = parsed.previousRange
                val isExpense = parsed.focus == AssistantQueryFocus.EXPENSE
                val curVal = if (isExpense) {
                    activeLedger.filter { it.type == BusinessLedgerType.BUSINESS_EXPENSE && it.timestamp in curR.startMillis..curR.endMillis }.sumOf { it.amountMinor }
                } else {
                    activeSales.filter { it.saleDateMillis in curR.startMillis..curR.endMillis }.sumOf { it.totalAmountMinor }
                }
                val prevVal = if (isExpense) {
                    activeLedger.filter { it.type == BusinessLedgerType.BUSINESS_EXPENSE && it.timestamp in prevR.startMillis..prevR.endMillis }.sumOf { it.amountMinor }
                } else {
                    activeSales.filter { it.saleDateMillis in prevR.startMillis..prevR.endMillis }.sumOf { it.totalAmountMinor }
                }
                val diff = curVal - prevVal
                val pctStr = if (prevVal > 0L) {
                    val p = BigDecimal(diff).multiply(BigDecimal(100)).divide(BigDecimal(prevVal), 1, RoundingMode.HALF_UP)
                    " (${if (diff > 0) "+" else ""}$p%)"
                } else ""
                val kind = if (isExpense) "Business Expenses" else "Business Sales"
                val lines = listOf(
                    AssistantSummaryLine("${curR.labelRoman} $kind", MoneyFormat.format(curVal, cur), if (isExpense) AssistantTone.EXPENSE else AssistantTone.INCOME),
                    AssistantSummaryLine("${prevR.labelRoman} $kind", MoneyFormat.format(prevVal, cur), AssistantTone.NEUTRAL),
                    AssistantSummaryLine("Difference (Farq)", (if (diff > 0) "+" else "") + MoneyFormat.format(diff, cur) + pctStr, if (diff >= 0 && !isExpense) AssistantTone.INCOME else if (diff <= 0 && isExpense) AssistantTone.INCOME else AssistantTone.EXPENSE),
                )
                val trend = when {
                    diff > 0L -> if (isExpense) "zyada kharch hua hai" else "sales barhi hain"
                    diff < 0L -> if (isExpense) "kam kharch hua hai" else "sales kam hui hain"
                    else -> "bilkul barabar hain"
                }
                val maxVal = maxOf(curVal, prevVal, 1L)
                val compBars = if (curVal > 0L || prevVal > 0L) {
                    listOf(
                        AssistantChartBar(curR.labelRoman, MoneyFormat.format(curVal, cur), curVal.toFloat() / maxVal.toFloat(), if (isExpense) AssistantTone.EXPENSE else AssistantTone.INCOME),
                        AssistantChartBar(prevR.labelRoman, MoneyFormat.format(prevVal, cur), prevVal.toFloat() / maxVal.toFloat(), AssistantTone.NEUTRAL),
                    )
                } else emptyList()
                val msg = makeMsg(
                    title = "$kind • ${curR.labelRoman} vs ${prevR.labelRoman}",
                    text = "${prevR.labelRoman} ke muqable mein ${curR.labelRoman} $trend. Difference: ${(if (diff > 0) "+" else "")}${MoneyFormat.format(diff, cur)}$pctStr.",
                    lines = lines,
                    chartBars = compBars,
                    followUps = listOf("Is report ko aur detail se samjhao", "Is month business expenses ki detail batao"),
                    noData = curVal == 0L && prevVal == 0L,
                )
                AssistantTurnResult(
                    msg,
                    context.copy(
                        lastProfile = AssistantProfileType.BUSINESS,
                        lastBusinessId = biz.businessId,
                        lastIntentKey = "comparison",
                        lastFocus = parsed.focus,
                        lastRange = curR,
                        lastPreviousRange = prevR,
                        lastLanguage = lang,
                        turnCount = context.turnCount + 1,
                    )
                )
            }

            is ParsedAssistantQuery.BusinessCategoryBreakdown -> {
                val range = parsed.range ?: SmartQueryParser.monthRange(biz.nowMillis, 0)
                val targetType = if (parsed.focus == AssistantQueryFocus.INCOME) BusinessLedgerType.OTHER_INCOME else BusinessLedgerType.BUSINESS_EXPENSE
                val entries = activeLedger.filter {
                    it.type == targetType &&
                        it.timestamp in range.startMillis..range.endMillis &&
                        (parsed.categoryId == null || it.categoryId == parsed.categoryId)
                }.sortedByDescending { it.timestamp }
                val total = entries.sumOf { it.amountMinor }
                val grouped = entries.groupBy { it.categoryId }
                    .map { (catId, list) ->
                        val label = catId?.let { categoryMap[it]?.name } ?: "Uncategorized"
                        Triple(catId, label, list.sumOf { it.amountMinor })
                    }.sortedByDescending { it.third }
                val top = grouped.firstOrNull()
                val lines = grouped.map { (_, lbl, sum) ->
                    AssistantSummaryLine(lbl, MoneyFormat.format(sum, cur), if (targetType == BusinessLedgerType.OTHER_INCOME) AssistantTone.INCOME else AssistantTone.EXPENSE)
                } + AssistantSummaryLine("Total", MoneyFormat.format(total, cur), AssistantTone.NEUTRAL)

                val text = if (entries.isEmpty()) {
                    "${range.labelRoman} mein ${biz.businessName} ke liye koi ${if (targetType == BusinessLedgerType.OTHER_INCOME) "other income" else "business expense"} entry mojood nahi hai."
                } else {
                    buildString {
                        append("${range.labelRoman} mein total ${if (targetType == BusinessLedgerType.OTHER_INCOME) "business income" else "business expenses"} ${MoneyFormat.format(total, cur)} hain.")
                        append("\n\nCategory breakdown:")
                        grouped.forEach { (_, lbl, sum) ->
                            append("\n- $lbl: ${MoneyFormat.format(sum, cur)}")
                        }
                        if (top != null && parsed.categoryId == null) {
                            append("\n\nSab se zyada ${if (targetType == BusinessLedgerType.OTHER_INCOME) "income" else "expense"} ${top.second} category mein hai (${MoneyFormat.format(top.third, cur)}).")
                        }
                    }
                }
                val related = entries.take(12).map { e ->
                    AssistantRelatedTx(
                        transaction = null,
                        dateLabel = DateFormatUtil.formatDate(e.timestamp, false),
                        description = e.description.ifBlank { e.type.labelEn },
                        accountName = e.accountId?.let { accountMap[it]?.name } ?: "",
                        categoryName = e.categoryId?.let { categoryMap[it]?.name } ?: "",
                        amountFormatted = MoneyFormat.format(e.amountMinor, cur),
                        isIncome = targetType == BusinessLedgerType.OTHER_INCOME,
                        isTransfer = false,
                    )
                }
                val maxCat = grouped.firstOrNull()?.third ?: 1L
                val catBars = grouped.take(5).map { (_, lbl, sum) ->
                    AssistantChartBar(lbl, MoneyFormat.format(sum, cur), (sum.toFloat() / maxCat.toFloat()).coerceIn(0f, 1f), if (targetType == BusinessLedgerType.OTHER_INCOME) AssistantTone.INCOME else AssistantTone.EXPENSE)
                }
                val msg = makeMsg(
                    title = "${biz.businessName} • ${range.labelRoman}",
                    text = text,
                    lines = lines,
                    chartBars = catBars,
                    related = related,
                    followUps = listOf("Is report ko aur detail se samjhao", "Ab pichle month se compare karo", "Is month total sales aur purchases kitni hain?"),
                    noData = entries.isEmpty(),
                    viewAll = entries.isNotEmpty(),
                )
                AssistantTurnResult(
                    msg,
                    context.copy(
                        lastProfile = AssistantProfileType.BUSINESS,
                        lastBusinessId = biz.businessId,
                        lastIntentKey = "business_category",
                        lastFocus = parsed.focus,
                        lastRange = range,
                        lastTopCategoryId = top?.first,
                        lastTopCategoryName = top?.second,
                        lastLanguage = lang,
                        turnCount = context.turnCount + 1,
                    )
                )
            }

            is ParsedAssistantQuery.KeywordSummary -> {
                val range = parsed.range
                val kws = parsed.keywords
                val matchSales = activeSales.filter { s ->
                    (range == null || s.saleDateMillis in range.startMillis..range.endMillis) &&
                        kws.any { SmartQueryParser.matchesReasonKeyword("${s.description} ${s.invoiceNumber} ${s.customerNameSnapshot}", it) }
                }
                val matchPurchases = activePurchases.filter { p ->
                    (range == null || p.purchaseDateMillis in range.startMillis..range.endMillis) &&
                        kws.any { SmartQueryParser.matchesReasonKeyword("${p.description} ${p.invoiceNumber} ${p.supplierNameSnapshot}", it) }
                }
                val matchLedger = activeLedger.filter { l ->
                    (range == null || l.timestamp in range.startMillis..range.endMillis) &&
                        kws.any { SmartQueryParser.matchesReasonKeyword(l.description, it) }
                }
                val salesSum = matchSales.sumOf { it.totalAmountMinor }
                val purchaseSum = matchPurchases.sumOf { it.totalAmountMinor }
                val expSum = matchLedger.filter { it.type == BusinessLedgerType.BUSINESS_EXPENSE }.sumOf { it.amountMinor }
                val incSum = matchLedger.filter { it.type == BusinessLedgerType.OTHER_INCOME }.sumOf { it.amountMinor }
                val totalCount = matchSales.size + matchPurchases.size + matchLedger.size
                val periodLabel = range?.labelRoman ?: "All Time"

                val lines = buildList {
                    if (salesSum > 0L) add(AssistantSummaryLine("Matching Sales (${matchSales.size})", MoneyFormat.format(salesSum, cur), AssistantTone.INCOME))
                    if (incSum > 0L) add(AssistantSummaryLine("Other Income", MoneyFormat.format(incSum, cur), AssistantTone.INCOME))
                    if (purchaseSum > 0L) add(AssistantSummaryLine("Matching Purchases (${matchPurchases.size})", MoneyFormat.format(purchaseSum, cur), AssistantTone.EXPENSE))
                    if (expSum > 0L) add(AssistantSummaryLine("Matching Expenses", MoneyFormat.format(expSum, cur), AssistantTone.EXPENSE))
                    add(AssistantSummaryLine("Total Entries Found", "$totalCount", AssistantTone.NEUTRAL))
                }
                val maxBar = maxOf(salesSum + incSum, purchaseSum + expSum, 1L)
                val kwBars = buildList {
                    if (salesSum + incSum > 0L) add(AssistantChartBar("Inflow", MoneyFormat.format(salesSum + incSum, cur), (salesSum + incSum).toFloat() / maxBar.toFloat(), AssistantTone.INCOME))
                    if (purchaseSum + expSum > 0L) add(AssistantChartBar("Outflow", MoneyFormat.format(purchaseSum + expSum, cur), (purchaseSum + expSum).toFloat() / maxBar.toFloat(), AssistantTone.EXPENSE))
                }
                val related = buildList {
                    matchSales.forEach { s ->
                        add(AssistantRelatedTx(null, DateFormatUtil.formatDate(s.saleDateMillis, false), "${s.invoiceNumber} • ${s.description.ifBlank { s.customerNameSnapshot }}", s.paymentMethod, "Sale", MoneyFormat.format(s.totalAmountMinor, cur), true, false, s.invoiceNumber))
                    }
                    matchPurchases.forEach { p ->
                        add(AssistantRelatedTx(null, DateFormatUtil.formatDate(p.purchaseDateMillis, false), "${p.invoiceNumber} • ${p.description.ifBlank { p.supplierNameSnapshot }}", p.supplierNameSnapshot, "Purchase", MoneyFormat.format(p.totalAmountMinor, cur), false, false, p.invoiceNumber))
                    }
                    matchLedger.forEach { l ->
                        add(AssistantRelatedTx(null, DateFormatUtil.formatDate(l.timestamp, false), l.description.ifBlank { l.type.labelEn }, l.accountId?.let { accountMap[it]?.name } ?: "", l.categoryId?.let { categoryMap[it]?.name } ?: l.type.labelEn, MoneyFormat.format(l.amountMinor, cur), l.type == BusinessLedgerType.OTHER_INCOME, false))
                    }
                }.take(if (parsed.detailed) 20 else 10)

                val text = if (totalCount == 0) {
                    "${biz.businessName} ($periodLabel) mein \"${parsed.displayLabel}\" keyword ki koi matching sale, purchase, ya ledger entry nahi mili."
                } else {
                    "${biz.businessName} ($periodLabel) mein \"${parsed.displayLabel}\" keyword ki $totalCount entries mili: Sales ${MoneyFormat.format(salesSum, cur)}, Purchases ${MoneyFormat.format(purchaseSum, cur)}, Expenses ${MoneyFormat.format(expSum, cur)}."
                }
                val msg = makeMsg(
                    title = "Business Keyword • ${parsed.displayLabel}",
                    text = text,
                    lines = lines,
                    chartBars = kwBars,
                    related = related,
                    followUps = listOf("Detail se batao", "Is month total sales aur purchases kitni hain?", "Mere customers ke total kitne paise lene hain?"),
                    note = "Sirf ${biz.businessName} ke records se keyword search kiya gaya hai (Personal Finance alag hai).",
                    noData = totalCount == 0,
                    viewAll = totalCount > 0,
                )
                AssistantTurnResult(
                    msg,
                    context.copy(
                        lastProfile = AssistantProfileType.BUSINESS,
                        lastBusinessId = biz.businessId,
                        lastIntentKey = "keyword_summary",
                        lastKeywords = kws,
                        lastKeywordLabel = parsed.displayLabel,
                        lastRange = range,
                        lastLanguage = lang,
                        lastDetailed = parsed.detailed,
                        turnCount = context.turnCount + 1,
                    )
                )
            }

            is ParsedAssistantQuery.FollowUpDetailExpand -> {
                if (context.lastIntentKey == "keyword_summary" && context.lastKeywords.isNotEmpty()) {
                    return handle(
                        parsed = ParsedAssistantQuery.KeywordSummary(
                            keywords = context.lastKeywords,
                            displayLabel = context.lastKeywordLabel ?: context.lastKeywords.joinToString(", "),
                            range = context.lastRange,
                            focus = context.lastFocus,
                            detailed = true,
                        ),
                        biz = biz,
                        lang = lang,
                        context = context,
                        nextId = nextId,
                    )
                }
                val range = context.lastRange ?: SmartQueryParser.monthRange(biz.nowMillis, 0)
                return handle(
                    parsed = ParsedAssistantQuery.BusinessReport(range = range, focus = context.lastFocus, detailed = true),
                    biz = biz,
                    lang = lang,
                    context = context,
                    nextId = nextId,
                )
            }

            else -> {
                // Default rich Business Report for active profile
                val range = when (parsed) {
                    is ParsedAssistantQuery.BusinessReport -> parsed.range ?: SmartQueryParser.monthRange(biz.nowMillis, 0)
                    is ParsedAssistantQuery.PeriodSummary -> parsed.range
                    else -> SmartQueryParser.monthRange(biz.nowMillis, 0)
                }
                val sales = activeSales.filter { it.saleDateMillis in range.startMillis..range.endMillis }.sumOf { it.totalAmountMinor }
                val purchases = activePurchases.filter { it.purchaseDateMillis in range.startMillis..range.endMillis }.sumOf { it.totalAmountMinor }
                val otherInc = activeLedger.filter { it.type == BusinessLedgerType.OTHER_INCOME && it.timestamp in range.startMillis..range.endMillis }.sumOf { it.amountMinor }
                val expenses = activeLedger.filter { it.type == BusinessLedgerType.BUSINESS_EXPENSE && it.timestamp in range.startMillis..range.endMillis }.sumOf { it.amountMinor }
                val totalRec = biz.customerSummaries.sumOf { it.outstandingBalanceMinor.coerceAtLeast(0L) }
                val totalPay = biz.supplierSummaries.sumOf { it.outstandingPayableMinor.coerceAtLeast(0L) }
                val liquid = activeAccounts.sumOf { biz.accountBalances[it.id] ?: 0L }

                val lines = listOf(
                    AssistantSummaryLine("Sales (${range.labelRoman})", MoneyFormat.format(sales, cur), AssistantTone.INCOME),
                    AssistantSummaryLine("Other Income", MoneyFormat.format(otherInc, cur), AssistantTone.INCOME),
                    AssistantSummaryLine("Purchases", MoneyFormat.format(purchases, cur), AssistantTone.EXPENSE),
                    AssistantSummaryLine("Business Expenses", MoneyFormat.format(expenses, cur), AssistantTone.EXPENSE),
                    AssistantSummaryLine("Customer Dues (Lene)", MoneyFormat.format(totalRec, cur), AssistantTone.WARNING),
                    AssistantSummaryLine("Supplier Dues (Dene)", MoneyFormat.format(totalPay, cur), AssistantTone.EXPENSE),
                    AssistantSummaryLine("Total Liquid Balance", MoneyFormat.format(liquid, cur), AssistantTone.BALANCE),
                )
                val netOp = (sales + otherInc) - (purchases + expenses)
                val text = buildString {
                    append("${biz.businessName} (${range.labelRoman}) ka complete summary:")
                    append("\n- Sales + Other Income: ${MoneyFormat.format(sales + otherInc, cur)}")
                    append("\n- Purchases + Expenses: ${MoneyFormat.format(purchases + expenses, cur)}")
                    append("\n- Net Difference: ${MoneyFormat.format(netOp, cur)}")
                    append("\n- Customers Receivable: ${MoneyFormat.format(totalRec, cur)} | Suppliers Payable: ${MoneyFormat.format(totalPay, cur)}")
                    append("\n\nAgar aap chahein to main customers, suppliers, purchases receipts, ya expenses ki category breakdown bhi dikha sakta hoon.")
                }
                val msg = makeMsg(
                    title = "${biz.businessName} Report • ${range.labelRoman}",
                    text = text,
                    lines = lines,
                    followUps = defaultFollowUps,
                    note = "Sirf ${biz.businessName} ka business data dikhaya ja raha hai (Personal Finance alag hai).",
                    viewAll = true,
                )
                AssistantTurnResult(
                    msg,
                    context.copy(
                        lastProfile = AssistantProfileType.BUSINESS,
                        lastBusinessId = biz.businessId,
                        lastIntentKey = "business_report",
                        lastRange = range,
                        lastLanguage = lang,
                        lastDetailed = true,
                        turnCount = context.turnCount + 1,
                    )
                )
            }
        }
    }
}
