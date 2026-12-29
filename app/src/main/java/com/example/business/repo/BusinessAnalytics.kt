package com.example.business.repo

import com.example.business.db.BusinessAccountEntity
import com.example.business.db.BusinessAccountType
import com.example.business.db.BusinessCategoryEntity
import com.example.business.db.BusinessCategoryType
import com.example.business.db.BusinessLedgerEntryEntity
import com.example.business.db.BusinessLedgerType
import com.example.business.db.CustomerEntity
import com.example.business.db.CustomerPaymentEntity
import com.example.business.db.InvoiceStatus
import com.example.business.db.PurchaseEntity
import com.example.business.db.SaleEntity
import com.example.business.db.SaleReturnEntity
import com.example.business.db.SupplierEntity
import com.example.business.db.SupplierPaymentEntity
import com.example.util.DateFormatUtil
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class BusinessDateFilter {
    DAILY, WEEKLY, MONTHLY, YEARLY, CUSTOM_DATE
}

enum class PartyDueStatus(val labelEn: String, val labelUr: String) {
    UNPAID("Unpaid", "باقی / ادھار"),
    PARTIAL("Partially Paid", "جزوی ادا"),
    PAID("Fully Paid", "مکمل ادا"),
    OVERDUE("Overdue", "مدت ختم")
}

data class BusinessDueReminder(
    val isReceivable: Boolean,
    val partyId: Long?,
    val partyName: String,
    val invoiceNumber: String,
    val remainingMinor: Long,
    val dueDateMillis: Long,
    val isOverdue: Boolean,
)

data class CustomerSummary(
    val customer: CustomerEntity,
    val totalSalesMinor: Long,
    val totalReturnsCreditMinor: Long, // amountMinor - refundMinor net reduction on receivable
    val totalPaymentsReceivedMinor: Long,
    val outstandingBalanceMinor: Long, // Positive = customer owes business
    val invoiceCount: Int,
    val unpaidInvoiceCount: Int,
)

data class SupplierSummary(
    val supplier: SupplierEntity,
    val totalPurchasesMinor: Long,
    val totalPaymentsMadeMinor: Long,
    val outstandingPayableMinor: Long, // Positive = business owes supplier
    val purchaseCount: Int,
    val unpaidPurchaseCount: Int,
)

data class PartyStatementRow(
    val timestamp: Long,
    val reference: String,
    val typeLabelEn: String,
    val typeLabelUr: String,
    val description: String,
    val accountName: String,
    val debitMinor: Long,
    val creditMinor: Long,
    val runningBalanceMinor: Long,
)

data class CustomerStatementReport(
    val customer: CustomerEntity,
    val summary: CustomerSummary,
    val startMillis: Long?,
    val endMillis: Long?,
    val openingInRangeMinor: Long,
    val closingInRangeMinor: Long,
    val rows: List<PartyStatementRow>,
    val generatedAtMillis: Long = System.currentTimeMillis(),
)

data class SupplierStatementReport(
    val supplier: SupplierEntity,
    val summary: SupplierSummary,
    val startMillis: Long?,
    val endMillis: Long?,
    val openingInRangeMinor: Long,
    val closingInRangeMinor: Long,
    val rows: List<PartyStatementRow>,
    val generatedAtMillis: Long = System.currentTimeMillis(),
)

data class UnifiedLedgerRow(
    val entry: BusinessLedgerEntryEntity,
    val accountName: String,
    val toAccountName: String?,
    val cashEffectMinor: Long,
    val runningCashBalanceMinor: Long,
)

data class DailySalesRow(
    val dayKey: String,
    val dateLabel: String,
    val invoiceCount: Int,
    val grossSalesMinor: Long,
    val returnsMinor: Long,
    val netSalesMinor: Long,
    val collectedMinor: Long,
)

data class MonthlySalesRow(
    val monthKey: String,
    val monthLabel: String,
    val invoiceCount: Int,
    val grossSalesMinor: Long,
    val returnsMinor: Long,
    val netSalesMinor: Long,
    val collectedMinor: Long,
)

data class ExpenseCategoryBreakdownRow(
    val categoryId: Long?,
    val nameEn: String,
    val nameUr: String,
    val iconKey: String,
    val amountMinor: Long,
    val count: Int,
    val sharePercent: Int,
)

data class AccountAllocationSummary(
    val account: BusinessAccountEntity,
    val currentBalanceMinor: Long,
    val totalReceivedMinor: Long,
    val totalPaidMinor: Long,
    val transfersInMinor: Long,
    val transfersOutMinor: Long,
)

data class AccountHistoryItem(
    val entry: BusinessLedgerEntryEntity,
    val movementLabelEn: String,
    val movementLabelUr: String,
    val sourceOrDestination: String,
    val signedAmountMinor: Long,
    val isTransfer: Boolean,
)

data class BusinessCashFlowReport(
    val customerPaymentsReceivedMinor: Long,
    val otherIncomeReceivedMinor: Long,
    val positiveAdjustmentsMinor: Long,
    val totalCashInflowMinor: Long,
    val supplierPaymentsPaidMinor: Long,
    val operatingExpensesPaidMinor: Long,
    val saleReturnRefundsMinor: Long,
    val negativeAdjustmentsMinor: Long,
    val totalCashOutflowMinor: Long,
    val netCashFlowMinor: Long,
    val internalTransfersVolumeMinor: Long,
)

data class BusinessFinancialReports(
    val periodStartMillis: Long,
    val periodEndMillis: Long,
    val dailySales: List<DailySalesRow>,
    val monthlySales: List<MonthlySalesRow>,
    val grossSalesMinor: Long,
    val salesReturnsMinor: Long,
    val netSalesMinor: Long,
    val otherIncomeMinor: Long,
    val purchaseCount: Int,
    val purchaseGoodsSubtotalMinor: Long,
    val purchaseAdditionalExpensesMinor: Long,
    val purchaseTotalMinor: Long,
    val purchasePaidMinor: Long,
    val purchaseRemainingPayableMinor: Long,
    val periodPurchases: List<PurchaseEntity>,
    val expenseBreakdown: List<ExpenseCategoryBreakdownRow>,
    val totalExpensesMinor: Long,
    val totalInvestedSpentMinor: Long,
    val receivables: List<CustomerSummary>,
    val totalReceivablesMinor: Long,
    val payables: List<SupplierSummary>,
    val totalPayablesMinor: Long,
    val accountAllocations: List<AccountAllocationSummary>,
    val totalAvailableBalanceMinor: Long,
    val cashFlow: BusinessCashFlowReport,
)

data class BusinessDashboardMetrics(
    val todaySalesMinor: Long,
    val monthlySalesMinor: Long,
    val periodSalesMinor: Long,
    val periodOtherIncomeMinor: Long,
    val periodTotalIncomeMinor: Long,
    val periodPurchasesMinor: Long,
    val periodExpensesMinor: Long,
    val totalInvestedSpentMinor: Long,
    val totalMoneyReceivedMinor: Long,
    val totalMoneyPaidMinor: Long,
    val periodCashFlowMinor: Long,
    val customerReceivablesMinor: Long,
    val supplierPayablesMinor: Long,
    val cashBalanceMinor: Long,
    val bankBalanceMinor: Long,
    val digitalWalletBalanceMinor: Long,
    val totalLiquidBalanceMinor: Long,
    val openingBalanceTotalMinor: Long = 0L,
    val totalCashInAllTimeMinor: Long = 0L,
    val totalCashOutAllTimeMinor: Long = 0L,
    val todayCashInMinor: Long = 0L,
    val todayCashOutMinor: Long = 0L,
    val weekCashInMinor: Long = 0L,
    val weekCashOutMinor: Long = 0L,
    val monthCashInMinor: Long = 0L,
    val monthCashOutMinor: Long = 0L,
    val overdueReceivablesCount: Int = 0,
    val overduePayablesCount: Int = 0,
)

object BusinessAnalytics {

    fun periodBounds(
        filter: BusinessDateFilter,
        customStartMillis: Long? = null,
        customEndMillis: Long? = null,
        nowMillis: Long = System.currentTimeMillis(),
    ): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        fun startOfDay(c: Calendar): Calendar = (c.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        fun endOfDay(c: Calendar): Calendar = (c.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }

        return when (filter) {
            BusinessDateFilter.DAILY -> {
                startOfDay(cal).timeInMillis to endOfDay(cal).timeInMillis
            }
            BusinessDateFilter.WEEKLY -> {
                val end = endOfDay(cal).timeInMillis
                val startCal = startOfDay(cal).apply { add(Calendar.DAY_OF_YEAR, -6) }
                startCal.timeInMillis to end
            }
            BusinessDateFilter.MONTHLY -> {
                val startCal = startOfDay(cal).apply { set(Calendar.DAY_OF_MONTH, 1) }
                val endCal = endOfDay(cal).apply {
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                }
                startCal.timeInMillis to endCal.timeInMillis
            }
            BusinessDateFilter.YEARLY -> {
                val startCal = startOfDay(cal).apply { set(Calendar.DAY_OF_YEAR, 1) }
                val endCal = endOfDay(cal).apply {
                    set(Calendar.MONTH, Calendar.DECEMBER)
                    set(Calendar.DAY_OF_MONTH, 31)
                }
                startCal.timeInMillis to endCal.timeInMillis
            }
            BusinessDateFilter.CUSTOM_DATE -> {
                val s = customStartMillis?.let {
                    startOfDay(Calendar.getInstance().apply { timeInMillis = it }).timeInMillis
                } ?: startOfDay(cal).apply { set(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
                val e = customEndMillis?.let {
                    endOfDay(Calendar.getInstance().apply { timeInMillis = it }).timeInMillis
                } ?: endOfDay(cal).timeInMillis
                if (s <= e) s to e else e to s
            }
        }
    }

    fun computeAccountBalances(
        accounts: List<BusinessAccountEntity>,
        ledgerEntries: List<BusinessLedgerEntryEntity>,
    ): Map<Long, Long> {
        val map = accounts.associate { it.id to it.openingBalanceMinor }.toMutableMap()
        val sorted = ledgerEntries
            .filter { !it.isVoided }
            .sortedWith(compareBy<BusinessLedgerEntryEntity> { it.timestamp }.thenBy { it.id })

        for (entry in sorted) {
            when (entry.type) {
                BusinessLedgerType.CUSTOMER_PAYMENT,
                BusinessLedgerType.OTHER_INCOME,
                BusinessLedgerType.BALANCE_ADJUSTMENT -> {
                    entry.accountId?.let { acc ->
                        map[acc] = (map[acc] ?: 0L) + entry.amountMinor
                    }
                }
                BusinessLedgerType.SUPPLIER_PAYMENT,
                BusinessLedgerType.BUSINESS_EXPENSE -> {
                    entry.accountId?.let { acc ->
                        map[acc] = (map[acc] ?: 0L) - entry.amountMinor
                    }
                }
                BusinessLedgerType.SALE_RETURN -> {
                    // debitMinor holds cash/bank refund paid back to customer (if any)
                    if (entry.accountId != null && entry.debitMinor > 0L) {
                        map[entry.accountId] = (map[entry.accountId] ?: 0L) - entry.debitMinor
                    }
                }
                BusinessLedgerType.ACCOUNT_TRANSFER -> {
                    entry.accountId?.let { src ->
                        map[src] = (map[src] ?: 0L) - entry.amountMinor
                    }
                    entry.toAccountId?.let { dst ->
                        map[dst] = (map[dst] ?: 0L) + entry.amountMinor
                    }
                }
                BusinessLedgerType.SALE_INVOICE,
                BusinessLedgerType.PURCHASE_INVOICE -> Unit // Non-cash accrual docs; paid portion posts CUSTOMER/SUPPLIER_PAYMENT
            }
        }
        return map
    }

    fun computeAccountAllocations(
        accounts: List<BusinessAccountEntity>,
        ledgerEntries: List<BusinessLedgerEntryEntity>,
        balances: Map<Long, Long> = computeAccountBalances(accounts, ledgerEntries),
    ): List<AccountAllocationSummary> {
        val activeEntries = ledgerEntries.filter { !it.isVoided }
        return accounts.map { acc ->
            var received = 0L
            var paid = 0L
            var xferIn = 0L
            var xferOut = 0L

            for (entry in activeEntries) {
                when (entry.type) {
                    BusinessLedgerType.CUSTOMER_PAYMENT,
                    BusinessLedgerType.OTHER_INCOME -> {
                        if (entry.accountId == acc.id) received += entry.amountMinor
                    }
                    BusinessLedgerType.BALANCE_ADJUSTMENT -> {
                        if (entry.accountId == acc.id) {
                            if (entry.amountMinor >= 0L) received += entry.amountMinor
                            else paid += -entry.amountMinor
                        }
                    }
                    BusinessLedgerType.SUPPLIER_PAYMENT,
                    BusinessLedgerType.BUSINESS_EXPENSE -> {
                        if (entry.accountId == acc.id) paid += entry.amountMinor
                    }
                    BusinessLedgerType.SALE_RETURN -> {
                        if (entry.accountId == acc.id && entry.debitMinor > 0L) {
                            paid += entry.debitMinor
                        }
                    }
                    BusinessLedgerType.ACCOUNT_TRANSFER -> {
                        if (entry.accountId == acc.id) xferOut += entry.amountMinor
                        if (entry.toAccountId == acc.id) xferIn += entry.amountMinor
                    }
                    BusinessLedgerType.SALE_INVOICE,
                    BusinessLedgerType.PURCHASE_INVOICE -> Unit
                }
            }

            AccountAllocationSummary(
                account = acc,
                currentBalanceMinor = balances[acc.id] ?: acc.openingBalanceMinor,
                totalReceivedMinor = received,
                totalPaidMinor = paid,
                transfersInMinor = xferIn,
                transfersOutMinor = xferOut,
            )
        }
    }

    fun computeAccountHistory(
        accountId: Long,
        accounts: List<BusinessAccountEntity>,
        categories: List<BusinessCategoryEntity>,
        ledgerEntries: List<BusinessLedgerEntryEntity>,
    ): List<AccountHistoryItem> {
        val accMap = accounts.associateBy { it.id }
        val catMap = categories.associateBy { it.id }
        return ledgerEntries
            .filter { !it.isVoided && (it.accountId == accountId || it.toAccountId == accountId) }
            .sortedWith(compareByDescending<BusinessLedgerEntryEntity> { it.timestamp }.thenByDescending { it.id })
            .mapNotNull { entry ->
                when (entry.type) {
                    BusinessLedgerType.CUSTOMER_PAYMENT -> AccountHistoryItem(
                        entry = entry,
                        movementLabelEn = "Money Received",
                        movementLabelUr = "رقم موصول",
                        sourceOrDestination = entry.partyName.ifBlank { entry.description },
                        signedAmountMinor = entry.amountMinor,
                        isTransfer = false,
                    )
                    BusinessLedgerType.OTHER_INCOME -> {
                        val cat = entry.categoryId?.let { catMap[it]?.name } ?: "Business Income"
                        AccountHistoryItem(
                            entry = entry,
                            movementLabelEn = "Money Received ($cat)",
                            movementLabelUr = "آمدنی ($cat)",
                            sourceOrDestination = entry.description,
                            signedAmountMinor = entry.amountMinor,
                            isTransfer = false,
                        )
                    }
                    BusinessLedgerType.SUPPLIER_PAYMENT -> AccountHistoryItem(
                        entry = entry,
                        movementLabelEn = "Paid to Supplier",
                        movementLabelUr = "سپلائر ادائیگی",
                        sourceOrDestination = entry.partyName.ifBlank { entry.description },
                        signedAmountMinor = -entry.amountMinor,
                        isTransfer = false,
                    )
                    BusinessLedgerType.BUSINESS_EXPENSE -> {
                        val cat = entry.categoryId?.let { catMap[it]?.name } ?: "Expense"
                        AccountHistoryItem(
                            entry = entry,
                            movementLabelEn = "Spent ($cat)",
                            movementLabelUr = "خرچ ($cat)",
                            sourceOrDestination = entry.description,
                            signedAmountMinor = -entry.amountMinor,
                            isTransfer = false,
                        )
                    }
                    BusinessLedgerType.SALE_RETURN -> {
                        if (entry.debitMinor <= 0L) null
                        else AccountHistoryItem(
                            entry = entry,
                            movementLabelEn = "Cash Refund",
                            movementLabelUr = "نقد واپسی",
                            sourceOrDestination = entry.partyName.ifBlank { entry.description },
                            signedAmountMinor = -entry.debitMinor,
                            isTransfer = false,
                        )
                    }
                    BusinessLedgerType.ACCOUNT_TRANSFER -> {
                        val isIncoming = entry.toAccountId == accountId
                        val otherName = if (isIncoming) {
                            accMap[entry.accountId]?.name ?: "Another Account"
                        } else {
                            accMap[entry.toAccountId]?.name ?: "Another Account"
                        }
                        AccountHistoryItem(
                            entry = entry,
                            movementLabelEn = if (isIncoming) "Transferred In" else "Transferred Out",
                            movementLabelUr = if (isIncoming) "منتقلی موصول" else "منتقلی باہر",
                            sourceOrDestination = if (isIncoming) "From $otherName" else "To $otherName",
                            signedAmountMinor = if (isIncoming) entry.amountMinor else -entry.amountMinor,
                            isTransfer = true,
                        )
                    }
                    BusinessLedgerType.BALANCE_ADJUSTMENT -> AccountHistoryItem(
                        entry = entry,
                        movementLabelEn = if (entry.amountMinor >= 0L) "Balance Added" else "Withdrawn / Deducted",
                        movementLabelUr = if (entry.amountMinor >= 0L) "بیلنس اضافہ" else "نقد نکلوایا / کٹوتی",
                        sourceOrDestination = entry.description,
                        signedAmountMinor = entry.amountMinor,
                        isTransfer = false,
                    )
                    BusinessLedgerType.SALE_INVOICE,
                    BusinessLedgerType.PURCHASE_INVOICE -> null
                }
            }
    }

    fun computeUnifiedLedgerRows(
        accounts: List<BusinessAccountEntity>,
        ledgerEntries: List<BusinessLedgerEntryEntity>,
    ): List<UnifiedLedgerRow> {
        val accountMap = accounts.associateBy { it.id }
        var runningTotalCash = accounts.sumOf { it.openingBalanceMinor }

        val chronological = ledgerEntries
            .sortedWith(compareBy<BusinessLedgerEntryEntity> { it.timestamp }.thenBy { it.id })

        val rowsAsc = chronological.map { entry ->
            val cashDelta = if (entry.isVoided) 0L else when (entry.type) {
                BusinessLedgerType.CUSTOMER_PAYMENT,
                BusinessLedgerType.OTHER_INCOME,
                BusinessLedgerType.BALANCE_ADJUSTMENT -> entry.amountMinor
                BusinessLedgerType.SUPPLIER_PAYMENT,
                BusinessLedgerType.BUSINESS_EXPENSE -> -entry.amountMinor
                BusinessLedgerType.SALE_RETURN -> if (entry.accountId != null) -entry.debitMinor else 0L
                BusinessLedgerType.ACCOUNT_TRANSFER,
                BusinessLedgerType.SALE_INVOICE,
                BusinessLedgerType.PURCHASE_INVOICE -> 0L
            }
            runningTotalCash += cashDelta
            val accName = entry.accountId?.let { accountMap[it]?.name } ?: if (entry.type == BusinessLedgerType.SALE_INVOICE || entry.type == BusinessLedgerType.PURCHASE_INVOICE) "Credit / Accrual" else "-"
            val toAccName = entry.toAccountId?.let { accountMap[it]?.name }
            UnifiedLedgerRow(
                entry = entry,
                accountName = accName,
                toAccountName = toAccName,
                cashEffectMinor = cashDelta,
                runningCashBalanceMinor = runningTotalCash,
            )
        }
        return rowsAsc.reversed()
    }

    fun computeCustomerSummaries(
        customers: List<CustomerEntity>,
        sales: List<SaleEntity>,
        saleReturns: List<SaleReturnEntity>,
        payments: List<CustomerPaymentEntity>,
    ): List<CustomerSummary> {
        val activeSales = sales.filter { !it.isVoided }
        val activePayments = payments.filter { !it.isVoided }

        return customers.map { c ->
            val cSales = activeSales.filter { it.customerId == c.id }
            val cReturns = saleReturns.filter { it.customerId == c.id }
            val cPayments = activePayments.filter { it.customerId == c.id }

            val totalSales = cSales.sumOf { it.totalAmountMinor }
            // Net credit against customer receivable: full return amount minus any cash refunded back
            val netReturnCredit = cReturns.sumOf { (it.amountMinor - it.refundMinor).coerceAtLeast(0L) }
            val totalPaid = cPayments.sumOf { it.amountMinor }
            val outstanding = c.openingBalanceMinor + totalSales - totalPaid - netReturnCredit

            CustomerSummary(
                customer = c,
                totalSalesMinor = totalSales,
                totalReturnsCreditMinor = netReturnCredit,
                totalPaymentsReceivedMinor = totalPaid,
                outstandingBalanceMinor = outstanding,
                invoiceCount = cSales.size,
                unpaidInvoiceCount = cSales.count { it.status != InvoiceStatus.PAID },
            )
        }
    }

    fun computeTotalReceivablesMinor(
        customerSummaries: List<CustomerSummary>,
        sales: List<SaleEntity>,
    ): Long {
        val customerBalances = customerSummaries.sumOf { it.outstandingBalanceMinor.coerceAtLeast(0L) }
        val walkInUnpaid = sales
            .filter { !it.isVoided && it.customerId == null }
            .sumOf { (it.totalAmountMinor - it.paidMinor).coerceAtLeast(0L) }
        return customerBalances + walkInUnpaid
    }

    fun computeSupplierSummaries(
        suppliers: List<SupplierEntity>,
        purchases: List<PurchaseEntity>,
        payments: List<SupplierPaymentEntity>,
    ): List<SupplierSummary> {
        val activePurchases = purchases.filter { !it.isVoided }
        val activePayments = payments.filter { !it.isVoided }

        return suppliers.map { s ->
            val sPurchases = activePurchases.filter { it.supplierId == s.id }
            val sPayments = activePayments.filter { it.supplierId == s.id }

            val totalPurchases = sPurchases.sumOf { it.totalAmountMinor }
            val totalPaid = sPayments.sumOf { it.amountMinor }
            val outstanding = s.openingPayableMinor + totalPurchases - totalPaid

            SupplierSummary(
                supplier = s,
                totalPurchasesMinor = totalPurchases,
                totalPaymentsMadeMinor = totalPaid,
                outstandingPayableMinor = outstanding,
                purchaseCount = sPurchases.size,
                unpaidPurchaseCount = sPurchases.count { it.status != InvoiceStatus.PAID },
            )
        }
    }

    fun computeCustomerStatement(
        customer: CustomerEntity,
        summary: CustomerSummary,
        sales: List<SaleEntity>,
        saleReturns: List<SaleReturnEntity>,
        payments: List<CustomerPaymentEntity>,
        accounts: List<BusinessAccountEntity>,
        startMillis: Long? = null,
        endMillis: Long? = null,
    ): CustomerStatementReport {
        val accountMap = accounts.associateBy { it.id }

        data class RawItem(
            val timestamp: Long,
            val order: Int,
            val ref: String,
            val typeEn: String,
            val typeUr: String,
            val desc: String,
            val accName: String,
            val debit: Long,
            val credit: Long,
        )

        val raw = mutableListOf<RawItem>()
        sales.filter { !it.isVoided && it.customerId == customer.id }.forEach { s ->
            raw.add(
                RawItem(
                    timestamp = s.saleDateMillis,
                    order = 1,
                    ref = s.invoiceNumber,
                    typeEn = "Sale Invoice",
                    typeUr = "فروخت بل",
                    desc = s.description,
                    accName = "Receivable",
                    debit = s.totalAmountMinor,
                    credit = 0L,
                )
            )
        }
        payments.filter { !it.isVoided && it.customerId == customer.id }.forEach { p ->
            raw.add(
                RawItem(
                    timestamp = p.paymentDateMillis,
                    order = 2,
                    ref = p.reference.ifBlank { "PAY-${p.id}" },
                    typeEn = "Payment Received",
                    typeUr = "وصول شدہ ادائیگی",
                    desc = p.note.ifBlank { p.paymentMethod },
                    accName = accountMap[p.accountId]?.name ?: "Account",
                    debit = 0L,
                    credit = p.amountMinor,
                )
            )
        }
        saleReturns.filter { it.customerId == customer.id }.forEach { r ->
            raw.add(
                RawItem(
                    timestamp = r.returnDateMillis,
                    order = 3,
                    ref = "RET-${r.id}",
                    typeEn = if (r.refundMinor > 0L) "Sale Return (Refund)" else "Sale Return (Credit)",
                    typeUr = "فروخت واپسی",
                    desc = r.reason,
                    accName = r.accountId?.let { accountMap[it]?.name } ?: "Credit Note",
                    debit = r.refundMinor,
                    credit = r.amountMinor,
                )
            )
        }

        val sorted = raw.sortedWith(compareBy<RawItem> { it.timestamp }.thenBy { it.order })
        var running = customer.openingBalanceMinor
        var openingInRange = customer.openingBalanceMinor
        val rows = mutableListOf<PartyStatementRow>()

        for (item in sorted) {
            val delta = item.debit - item.credit
            if (startMillis != null && item.timestamp < startMillis) {
                running += delta
                openingInRange = running
                continue
            }
            if (endMillis != null && item.timestamp > endMillis) {
                continue
            }
            running += delta
            rows.add(
                PartyStatementRow(
                    timestamp = item.timestamp,
                    reference = item.ref,
                    typeLabelEn = item.typeEn,
                    typeLabelUr = item.typeUr,
                    description = item.desc,
                    accountName = item.accName,
                    debitMinor = item.debit,
                    creditMinor = item.credit,
                    runningBalanceMinor = running,
                )
            )
        }

        return CustomerStatementReport(
            customer = customer,
            summary = summary,
            startMillis = startMillis,
            endMillis = endMillis,
            openingInRangeMinor = openingInRange,
            closingInRangeMinor = running,
            rows = rows,
        )
    }

    fun computeSupplierStatement(
        supplier: SupplierEntity,
        summary: SupplierSummary,
        purchases: List<PurchaseEntity>,
        payments: List<SupplierPaymentEntity>,
        accounts: List<BusinessAccountEntity>,
        startMillis: Long? = null,
        endMillis: Long? = null,
    ): SupplierStatementReport {
        val accountMap = accounts.associateBy { it.id }

        data class RawItem(
            val timestamp: Long,
            val order: Int,
            val ref: String,
            val typeEn: String,
            val typeUr: String,
            val desc: String,
            val accName: String,
            val debit: Long,
            val credit: Long,
        )

        val raw = mutableListOf<RawItem>()
        purchases.filter { !it.isVoided && it.supplierId == supplier.id }.forEach { p ->
            raw.add(
                RawItem(
                    timestamp = p.purchaseDateMillis,
                    order = 1,
                    ref = p.invoiceNumber,
                    typeEn = "Purchase Invoice",
                    typeUr = "خریداری بل",
                    desc = p.description,
                    accName = "Payable",
                    debit = 0L,
                    credit = p.totalAmountMinor,
                )
            )
        }
        payments.filter { !it.isVoided && it.supplierId == supplier.id }.forEach { pay ->
            raw.add(
                RawItem(
                    timestamp = pay.paymentDateMillis,
                    order = 2,
                    ref = pay.reference.ifBlank { "SPAY-${pay.id}" },
                    typeEn = "Supplier Payment",
                    typeUr = "سپلائر ادائیگی",
                    desc = pay.note.ifBlank { pay.paymentMethod },
                    accName = accountMap[pay.accountId]?.name ?: "Account",
                    debit = pay.amountMinor,
                    credit = 0L,
                )
            )
        }

        val sorted = raw.sortedWith(compareBy<RawItem> { it.timestamp }.thenBy { it.order })
        var running = supplier.openingPayableMinor
        var openingInRange = supplier.openingPayableMinor
        val rows = mutableListOf<PartyStatementRow>()

        for (item in sorted) {
            // For supplier payable: Purchase (Credit) increases payable, Payment (Debit) decreases payable
            val delta = item.credit - item.debit
            if (startMillis != null && item.timestamp < startMillis) {
                running += delta
                openingInRange = running
                continue
            }
            if (endMillis != null && item.timestamp > endMillis) {
                continue
            }
            running += delta
            rows.add(
                PartyStatementRow(
                    timestamp = item.timestamp,
                    reference = item.ref,
                    typeLabelEn = item.typeEn,
                    typeLabelUr = item.typeUr,
                    description = item.desc,
                    accountName = item.accName,
                    debitMinor = item.debit,
                    creditMinor = item.credit,
                    runningBalanceMinor = running,
                )
            )
        }

        return SupplierStatementReport(
            supplier = supplier,
            summary = summary,
            startMillis = startMillis,
            endMillis = endMillis,
            openingInRangeMinor = openingInRange,
            closingInRangeMinor = running,
            rows = rows,
        )
    }

    fun computeFinancialReports(
        periodStartMillis: Long,
        periodEndMillis: Long,
        accounts: List<BusinessAccountEntity>,
        customers: List<CustomerEntity>,
        suppliers: List<SupplierEntity>,
        categories: List<BusinessCategoryEntity>,
        sales: List<SaleEntity>,
        saleReturns: List<SaleReturnEntity>,
        purchases: List<PurchaseEntity>,
        customerPayments: List<CustomerPaymentEntity>,
        supplierPayments: List<SupplierPaymentEntity>,
        ledgerEntries: List<BusinessLedgerEntryEntity>,
        isUrdu: Boolean = false,
    ): BusinessFinancialReports {
        val activeSales = sales.filter { !it.isVoided }
        val activePurchases = purchases.filter { !it.isVoided }
        val activeEntries = ledgerEntries.filter { !it.isVoided }

        val periodSales = activeSales.filter { it.saleDateMillis in periodStartMillis..periodEndMillis }
        val periodReturns = saleReturns.filter { it.returnDateMillis in periodStartMillis..periodEndMillis }
        val periodPurchases = activePurchases.filter { it.purchaseDateMillis in periodStartMillis..periodEndMillis }
        val periodEntries = activeEntries.filter { it.timestamp in periodStartMillis..periodEndMillis }

        // 1. Daily Sales Report
        val dayKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayLabelFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)

        val salesByDay = periodSales.groupBy { dayKeyFmt.format(Date(it.saleDateMillis)) }
        val returnsByDay = periodReturns.groupBy { dayKeyFmt.format(Date(it.returnDateMillis)) }
        val allDayKeys = (salesByDay.keys + returnsByDay.keys).distinct().sortedDescending()

        val dailyRows = allDayKeys.map { dk ->
            val dSales = salesByDay[dk].orEmpty()
            val dRets = returnsByDay[dk].orEmpty()
            val gross = dSales.sumOf { it.totalAmountMinor }
            val rets = dRets.sumOf { it.amountMinor }
            val sampleTs = dSales.firstOrNull()?.saleDateMillis ?: dRets.first().returnDateMillis
            DailySalesRow(
                dayKey = dk,
                dateLabel = dayLabelFmt.format(Date(sampleTs)),
                invoiceCount = dSales.size,
                grossSalesMinor = gross,
                returnsMinor = rets,
                netSalesMinor = gross - rets,
                collectedMinor = dSales.sumOf { it.paidMinor },
            )
        }

        // 2. Monthly Sales Report
        val salesByMonth = periodSales.groupBy { DateFormatUtil.monthKey(it.saleDateMillis) }
        val returnsByMonth = periodReturns.groupBy { DateFormatUtil.monthKey(it.returnDateMillis) }
        val allMonthKeys = (salesByMonth.keys + returnsByMonth.keys).distinct().sortedDescending()

        val monthlyRows = allMonthKeys.map { mk ->
            val mSales = salesByMonth[mk].orEmpty()
            val mRets = returnsByMonth[mk].orEmpty()
            val gross = mSales.sumOf { it.totalAmountMinor }
            val rets = mRets.sumOf { it.amountMinor }
            MonthlySalesRow(
                monthKey = mk,
                monthLabel = DateFormatUtil.formatMonthLabel(mk, isUrdu),
                invoiceCount = mSales.size,
                grossSalesMinor = gross,
                returnsMinor = rets,
                netSalesMinor = gross - rets,
                collectedMinor = mSales.sumOf { it.paidMinor },
            )
        }

        // 3. Purchase Report
        val purchaseTotal = periodPurchases.sumOf { it.totalAmountMinor }
        val purchaseExtra = periodPurchases.sumOf { it.additionalExpenseMinor }
        val purchaseSubtotal = (purchaseTotal - purchaseExtra).coerceAtLeast(0L)
        val purchasePaid = periodPurchases.sumOf { it.paidMinor }
        val purchaseRemaining = (purchaseTotal - purchasePaid).coerceAtLeast(0L)

        // 4. Expense Report
        val categoryMap = categories.associateBy { it.id }
        val expenseEntries = periodEntries.filter { it.type == BusinessLedgerType.BUSINESS_EXPENSE }
        val totalExpenses = expenseEntries.sumOf { it.amountMinor }
        val expenseBreakdown = expenseEntries
            .groupBy { it.categoryId }
            .map { (catId, list) ->
                val cat = catId?.let { categoryMap[it] }
                val amt = list.sumOf { it.amountMinor }
                val pct = if (totalExpenses > 0L) ((amt * 100L) / totalExpenses).toInt() else 0
                ExpenseCategoryBreakdownRow(
                    categoryId = catId,
                    nameEn = cat?.name ?: "Other Expenses",
                    nameUr = cat?.nameUrdu ?: "دیگر اخراجات",
                    iconKey = cat?.iconKey ?: "other",
                    amountMinor = amt,
                    count = list.size,
                    sharePercent = pct,
                )
            }
            .sortedByDescending { it.amountMinor }

        // 5 & 6. Customer Receivables & Supplier Payables Reports (current balances)
        val customerSummaries = computeCustomerSummaries(customers, activeSales, saleReturns, customerPayments)
        val totalReceivables = computeTotalReceivablesMinor(customerSummaries, activeSales)
        val supplierSummaries = computeSupplierSummaries(suppliers, activePurchases, supplierPayments)
        val totalPayables = supplierSummaries.sumOf { it.outstandingPayableMinor.coerceAtLeast(0L) }

        // 7. Cash Flow Report (Actual Money In vs Money Out in Period; internal transfers excluded)
        val customerCashIn = periodEntries
            .filter { it.type == BusinessLedgerType.CUSTOMER_PAYMENT }
            .sumOf { it.amountMinor }
        val otherIncomeCashIn = periodEntries
            .filter { it.type == BusinessLedgerType.OTHER_INCOME }
            .sumOf { it.amountMinor }
        val posAdjustments = periodEntries
            .filter { it.type == BusinessLedgerType.BALANCE_ADJUSTMENT && it.amountMinor > 0L }
            .sumOf { it.amountMinor }
        val negAdjustments = periodEntries
            .filter { it.type == BusinessLedgerType.BALANCE_ADJUSTMENT && it.amountMinor < 0L }
            .sumOf { abs(it.amountMinor) }
        val supplierCashOut = periodEntries
            .filter { it.type == BusinessLedgerType.SUPPLIER_PAYMENT }
            .sumOf { it.amountMinor }
        val returnRefundsOut = periodEntries
            .filter { it.type == BusinessLedgerType.SALE_RETURN }
            .sumOf { it.debitMinor }
        val transferVolume = periodEntries
            .filter { it.type == BusinessLedgerType.ACCOUNT_TRANSFER }
            .sumOf { it.amountMinor }

        val totalCashIn = customerCashIn + otherIncomeCashIn
        val totalCashOut = supplierCashOut + totalExpenses + returnRefundsOut
        val netCashFlow = totalCashIn - totalCashOut

        val cashFlowReport = BusinessCashFlowReport(
            customerPaymentsReceivedMinor = customerCashIn,
            otherIncomeReceivedMinor = otherIncomeCashIn,
            positiveAdjustmentsMinor = posAdjustments,
            totalCashInflowMinor = totalCashIn,
            supplierPaymentsPaidMinor = supplierCashOut,
            operatingExpensesPaidMinor = totalExpenses,
            saleReturnRefundsMinor = returnRefundsOut,
            negativeAdjustmentsMinor = negAdjustments,
            totalCashOutflowMinor = totalCashOut,
            netCashFlowMinor = netCashFlow,
            internalTransfersVolumeMinor = transferVolume,
        )

        val grossSales = periodSales.sumOf { it.totalAmountMinor }
        val returnsTotal = periodReturns.sumOf { it.amountMinor }
        val netSales = grossSales - returnsTotal

        val balances = computeAccountBalances(accounts, activeEntries)
        val accountAllocations = computeAccountAllocations(accounts, activeEntries, balances)
        val totalAvailable = accountAllocations.filter { !it.account.isArchived }.sumOf { it.currentBalanceMinor }

        return BusinessFinancialReports(
            periodStartMillis = periodStartMillis,
            periodEndMillis = periodEndMillis,
            dailySales = dailyRows,
            monthlySales = monthlyRows,
            grossSalesMinor = grossSales,
            salesReturnsMinor = returnsTotal,
            netSalesMinor = netSales,
            otherIncomeMinor = otherIncomeCashIn,
            purchaseCount = periodPurchases.size,
            purchaseGoodsSubtotalMinor = purchaseSubtotal,
            purchaseAdditionalExpensesMinor = purchaseExtra,
            purchaseTotalMinor = purchaseTotal,
            purchasePaidMinor = purchasePaid,
            purchaseRemainingPayableMinor = purchaseRemaining,
            periodPurchases = periodPurchases,
            expenseBreakdown = expenseBreakdown,
            totalExpensesMinor = totalExpenses,
            totalInvestedSpentMinor = purchaseTotal + totalExpenses,
            receivables = customerSummaries.filter { it.outstandingBalanceMinor != 0L }.sortedByDescending { it.outstandingBalanceMinor },
            totalReceivablesMinor = totalReceivables,
            payables = supplierSummaries.filter { it.outstandingPayableMinor != 0L }.sortedByDescending { it.outstandingPayableMinor },
            totalPayablesMinor = totalPayables,
            accountAllocations = accountAllocations,
            totalAvailableBalanceMinor = totalAvailable,
            cashFlow = cashFlowReport,
        )
    }

    fun computeDashboardMetrics(
        accounts: List<BusinessAccountEntity>,
        accountBalances: Map<Long, Long>,
        reports: BusinessFinancialReports,
        sales: List<SaleEntity>,
        saleReturns: List<SaleReturnEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        ledgerEntries: List<BusinessLedgerEntryEntity> = emptyList(),
        purchases: List<PurchaseEntity> = emptyList(),
    ): BusinessDashboardMetrics {
        val (todayStart, todayEnd) = periodBounds(BusinessDateFilter.DAILY, nowMillis = nowMillis)
        val (weekStart, weekEnd) = periodBounds(BusinessDateFilter.WEEKLY, nowMillis = nowMillis)
        val (monthStart, monthEnd) = periodBounds(BusinessDateFilter.MONTHLY, nowMillis = nowMillis)

        val activeSales = sales.filter { !it.isVoided }
        val activePurchases = purchases.filter { !it.isVoided }
        val todayGross = activeSales.filter { it.saleDateMillis in todayStart..todayEnd }.sumOf { it.totalAmountMinor }
        val todayRet = saleReturns.filter { it.returnDateMillis in todayStart..todayEnd }.sumOf { it.amountMinor }

        val monthGross = activeSales.filter { it.saleDateMillis in monthStart..monthEnd }.sumOf { it.totalAmountMinor }
        val monthRet = saleReturns.filter { it.returnDateMillis in monthStart..monthEnd }.sumOf { it.amountMinor }

        val activeAccounts = accounts.filter { !it.isArchived }
        val cashBal = activeAccounts.filter { it.type == BusinessAccountType.CASH }.sumOf { accountBalances[it.id] ?: 0L }
        val bankBal = activeAccounts.filter { it.type == BusinessAccountType.BANK }.sumOf { accountBalances[it.id] ?: 0L }
        val digitalBal = activeAccounts
            .filter { it.type != BusinessAccountType.CASH && it.type != BusinessAccountType.BANK }
            .sumOf { accountBalances[it.id] ?: 0L }
        val openingTotal = activeAccounts.sumOf { it.openingBalanceMinor }

        // Strictly Cash In / Cash Out from actual cash ledger entries (transfers excluded)
        fun cashInOf(entries: List<BusinessLedgerEntryEntity>): Long = entries.sumOf { e ->
            when (e.type) {
                BusinessLedgerType.CUSTOMER_PAYMENT,
                BusinessLedgerType.OTHER_INCOME -> e.amountMinor
                BusinessLedgerType.BALANCE_ADJUSTMENT -> if (e.amountMinor > 0L) e.amountMinor else 0L
                else -> 0L
            }
        }

        fun cashOutOf(entries: List<BusinessLedgerEntryEntity>): Long = entries.sumOf { e ->
            when (e.type) {
                BusinessLedgerType.SUPPLIER_PAYMENT,
                BusinessLedgerType.BUSINESS_EXPENSE -> e.amountMinor
                BusinessLedgerType.SALE_RETURN -> e.debitMinor.coerceAtLeast(0L)
                BusinessLedgerType.BALANCE_ADJUSTMENT -> if (e.amountMinor < 0L) -e.amountMinor else 0L
                else -> 0L
            }
        }

        val activeLedger = ledgerEntries.filter { !it.isVoided }
        val allTimeIn = if (activeLedger.isNotEmpty()) cashInOf(activeLedger) else reports.cashFlow.totalCashInflowMinor
        val allTimeOut = if (activeLedger.isNotEmpty()) cashOutOf(activeLedger) else reports.cashFlow.totalCashOutflowMinor
        val todayEntries = activeLedger.filter { it.timestamp in todayStart..todayEnd }
        val weekEntries = activeLedger.filter { it.timestamp in weekStart..weekEnd }
        val monthEntries = activeLedger.filter { it.timestamp in monthStart..monthEnd }

        val overdueRec = activeSales.count {
            computePartyDueStatus(it.totalAmountMinor, it.paidMinor, it.dueDateMillis, nowMillis) == PartyDueStatus.OVERDUE
        }
        val overduePay = activePurchases.count {
            computePartyDueStatus(it.totalAmountMinor, it.paidMinor, it.dueDateMillis, nowMillis) == PartyDueStatus.OVERDUE
        }

        return BusinessDashboardMetrics(
            todaySalesMinor = todayGross - todayRet,
            monthlySalesMinor = monthGross - monthRet,
            periodSalesMinor = reports.netSalesMinor,
            periodOtherIncomeMinor = reports.otherIncomeMinor,
            periodTotalIncomeMinor = reports.netSalesMinor + reports.otherIncomeMinor,
            periodPurchasesMinor = reports.purchaseTotalMinor,
            periodExpensesMinor = reports.totalExpensesMinor,
            totalInvestedSpentMinor = reports.totalInvestedSpentMinor,
            totalMoneyReceivedMinor = reports.cashFlow.totalCashInflowMinor,
            totalMoneyPaidMinor = reports.cashFlow.totalCashOutflowMinor,
            periodCashFlowMinor = reports.cashFlow.netCashFlowMinor,
            customerReceivablesMinor = reports.totalReceivablesMinor,
            supplierPayablesMinor = reports.totalPayablesMinor,
            cashBalanceMinor = cashBal,
            bankBalanceMinor = bankBal,
            digitalWalletBalanceMinor = digitalBal,
            totalLiquidBalanceMinor = cashBal + bankBal + digitalBal,
            openingBalanceTotalMinor = openingTotal,
            totalCashInAllTimeMinor = allTimeIn,
            totalCashOutAllTimeMinor = allTimeOut,
            todayCashInMinor = cashInOf(todayEntries),
            todayCashOutMinor = cashOutOf(todayEntries),
            weekCashInMinor = cashInOf(weekEntries),
            weekCashOutMinor = cashOutOf(weekEntries),
            monthCashInMinor = cashInOf(monthEntries),
            monthCashOutMinor = cashOutOf(monthEntries),
            overdueReceivablesCount = overdueRec,
            overduePayablesCount = overduePay,
        )
    }

    fun computePartyDueStatus(
        totalMinor: Long,
        paidMinor: Long,
        dueDateMillis: Long?,
        nowMillis: Long = System.currentTimeMillis(),
    ): PartyDueStatus {
        if (totalMinor <= 0L || paidMinor >= totalMinor) return PartyDueStatus.PAID
        if (dueDateMillis != null && dueDateMillis > 0L && dueDateMillis < nowMillis) return PartyDueStatus.OVERDUE
        return if (paidMinor > 0L) PartyDueStatus.PARTIAL else PartyDueStatus.UNPAID
    }

    fun computeDueReminders(
        sales: List<SaleEntity>,
        purchases: List<PurchaseEntity>,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<BusinessDueReminder> {
        val list = mutableListOf<BusinessDueReminder>()
        sales.filter { !it.isVoided && it.dueDateMillis != null && it.totalAmountMinor > it.paidMinor }.forEach { s ->
            val due = s.dueDateMillis ?: return@forEach
            list += BusinessDueReminder(
                isReceivable = true,
                partyId = s.customerId,
                partyName = s.customerNameSnapshot,
                invoiceNumber = s.invoiceNumber,
                remainingMinor = (s.totalAmountMinor - s.paidMinor).coerceAtLeast(0L),
                dueDateMillis = due,
                isOverdue = due < nowMillis,
            )
        }
        purchases.filter { !it.isVoided && it.dueDateMillis != null && it.totalAmountMinor > it.paidMinor }.forEach { p ->
            val due = p.dueDateMillis ?: return@forEach
            list += BusinessDueReminder(
                isReceivable = false,
                partyId = p.supplierId,
                partyName = p.supplierNameSnapshot,
                invoiceNumber = p.invoiceNumber,
                remainingMinor = (p.totalAmountMinor - p.paidMinor).coerceAtLeast(0L),
                dueDateMillis = due,
                isOverdue = due < nowMillis,
            )
        }
        return list.sortedWith(compareByDescending<BusinessDueReminder> { it.isOverdue }.thenBy { it.dueDateMillis })
    }

    fun computeInvoiceStatus(totalMinor: Long, paidMinor: Long): InvoiceStatus {
        return when {
            totalMinor <= 0L || paidMinor >= totalMinor -> InvoiceStatus.PAID
            paidMinor > 0L -> InvoiceStatus.PARTIAL
            else -> InvoiceStatus.UNPAID
        }
    }
}
