package com.example.assistant

import com.example.data.db.AccountEntity
import com.example.data.db.LoanDirection
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.data.repo.FinanceRepository
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.concurrent.atomic.AtomicLong

/**
 * 100% offline, read-only, decimal-safe financial calculation assistant.
 * Reads directly from the existing Room ledger snapshot and reuses
 * FinanceRepository.computeAccountBalances(...) as the single source of truth.
 */
object BatvioSmartAssistantEngine {
    private val nextId = AtomicLong(1L)

    fun answer(
        rawQuery: String,
        snapshot: AssistantLedgerSnapshot,
        isUrdu: Boolean,
    ): AssistantMessage {
        val parsed = SmartQueryParser.parse(rawQuery, snapshot, isUrdu)
        // Always exclude deleted/cancelled transactions
        val activeTxs = snapshot.transactions.filter { !it.isDeleted }
        val accountMap = snapshot.accounts.associateBy { it.id }
        val categoryMap = snapshot.categories.associateBy { it.id }
        val balancesByAccId = FinanceRepository.computeAccountBalances(
            accounts = snapshot.accounts,
            transactions = activeTxs,
            loans = snapshot.loans,
        )

        val responseIsUrdu = isUrdu || containsUrduScript(rawQuery)

        return when (parsed) {
            is ParsedAssistantQuery.ClarificationNeeded -> AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = if (responseIsUrdu) "وضاحت درکار ہے" else "Please Clarify",
                text = if (responseIsUrdu) parsed.promptUr else parsed.promptEn,
                clarificationOptions = if (responseIsUrdu) parsed.optionsUr else parsed.optionsEn,
            )

            is ParsedAssistantQuery.PeriodSummary -> buildPeriodSummary(
                range = parsed.range,
                focus = parsed.focus,
                activeTxs = activeTxs,
                accountMap = accountMap,
                categoryMap = categoryMap,
                defaultCurrency = snapshot.defaultCurrencyCode,
                isUrdu = responseIsUrdu,
            )

            is ParsedAssistantQuery.AllTimeSummary -> buildAllTimeSummary(
                focus = parsed.focus,
                snapshot = snapshot,
                activeTxs = activeTxs,
                balancesByAccId = balancesByAccId,
                accountMap = accountMap,
                categoryMap = categoryMap,
                isUrdu = responseIsUrdu,
            )

            is ParsedAssistantQuery.AccountBalance -> buildAccountBalanceAnswer(
                accountId = parsed.accountId,
                snapshot = snapshot,
                balancesByAccId = balancesByAccId,
                activeTxs = activeTxs,
                accountMap = accountMap,
                categoryMap = categoryMap,
                isUrdu = responseIsUrdu,
            )

            is ParsedAssistantQuery.PersonLedger -> buildPersonLedgerAnswer(
                personName = parsed.personName,
                memberId = parsed.memberId,
                range = parsed.range,
                snapshot = snapshot,
                activeTxs = activeTxs,
                accountMap = accountMap,
                categoryMap = categoryMap,
                isUrdu = responseIsUrdu,
            )

            is ParsedAssistantQuery.CategorySummary -> buildCategoryAnswer(
                categoryId = parsed.categoryId,
                categoryName = parsed.categoryName,
                range = parsed.range,
                activeTxs = activeTxs,
                accountMap = accountMap,
                categoryMap = categoryMap,
                defaultCurrency = snapshot.defaultCurrencyCode,
                isUrdu = responseIsUrdu,
            )

            is ParsedAssistantQuery.PeriodComparison -> buildComparisonAnswer(
                cur = parsed.currentRange,
                prev = parsed.previousRange,
                focus = parsed.focus,
                activeTxs = activeTxs,
                accountMap = accountMap,
                defaultCurrency = snapshot.defaultCurrencyCode,
                isUrdu = responseIsUrdu,
            )

            is ParsedAssistantQuery.ReceivablesPayables -> buildLoansSummary(
                receivablesOnly = parsed.receivablesOnly,
                snapshot = snapshot,
                accountMap = accountMap,
                isUrdu = responseIsUrdu,
            )

            is ParsedAssistantQuery.Unknown -> AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = if (responseIsUrdu) "سوال واضح نہیں ہوا" else "Could Not Understand Question",
                text = if (responseIsUrdu) {
                    "میں صرف محفوظ شدہ مالی ریکارڈ کے سادہ جمع، مائنس، بیلنس، اکاؤنٹ یا شخص کے حساب کا جواب دے سکتا ہوں۔ براہ کرم درج ذیل میں سے ایک سوال منتخب کریں:"
                } else {
                    "I can only answer offline questions about your saved income, expenses, balances, accounts, loans, and dates. Try one of these:"
                },
                clarificationOptions = if (responseIsUrdu) {
                    listOf("آج کتنی جمع رقم ہوئی؟", "اس مہینے کل کتنا خرچ ہوا؟", "میرے پاس کتنا بیلنس بچا ہے؟")
                } else {
                    listOf("How much income today?", "Total expenses this month?", "What is my remaining balance?")
                },
                noDataFound = true,
            )
        }
    }

    private fun buildPeriodSummary(
        range: AssistantDateRange,
        focus: AssistantQueryFocus,
        activeTxs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, com.example.data.db.CategoryEntity>,
        defaultCurrency: String,
        isUrdu: Boolean,
    ): AssistantMessage {
        val periodTxs = activeTxs.filter { it.timestamp in range.startMillis..range.endMillis }
        // Exclude transfers & opening balances from income/expense totals!
        val incomeTxs = periodTxs.filter { it.type == TransactionType.INCOME }
        val expenseTxs = periodTxs.filter { it.type == TransactionType.EXPENSE }

        if (periodTxs.isEmpty() || (focus == AssistantQueryFocus.INCOME && incomeTxs.isEmpty()) || (focus == AssistantQueryFocus.EXPENSE && expenseTxs.isEmpty())) {
            val lbl = if (isUrdu) range.labelUr else range.labelEn
            val futureHint = if (range.isFuture) {
                if (isUrdu) " یہ مستقبل کی تاریخ ہے اور اس دن کا کوئی اندراج محفوظ نہیں ہے۔" else " That is a future date with no recorded transactions."
            } else ""
            return AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = if (isUrdu) "$lbl کا حساب" else "$lbl Summary",
                text = (if (isUrdu) "$lbl کے لیے کوئی matching ریکارڈ موجود نہیں ہے۔" else "No matching transactions found for $lbl.") + futureHint,
                noDataFound = true,
            )
        }

        val currencies = (incomeTxs + expenseTxs).map { currencyOf(it, accountMap, defaultCurrency) }.distinct()
        val lines = mutableListOf<AssistantSummaryLine>()
        val isMultiCurrency = currencies.size > 1

        if (currencies.isEmpty()) {
            // Only transfers / non-income-expense entries exist in this period
            val txCount = periodTxs.size
            return AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = if (isUrdu) "${range.labelUr} کا خلاصہ" else "${range.labelEn} Summary",
                text = if (isUrdu) {
                    "اس مدت میں صرف $txCount منتقلی/ایڈجسٹمنٹ ٹرانزیکشنز ہیں۔ منتقلی آمدنی یا خرچ میں شمار نہیں ہوتی۔"
                } else {
                    "Only $txCount transfer/adjustment entries exist in this period. Transfers are excluded from income and expenses."
                },
                relatedTransactions = toRelated(periodTxs.take(5), accountMap, categoryMap, defaultCurrency, isUrdu),
                showViewAllAction = true,
            )
        }

        currencies.forEach { cur ->
            val curInc = incomeTxs.filter { currencyOf(it, accountMap, defaultCurrency) == cur }.sumOf { it.amountMinor }
            val curExp = expenseTxs.filter { currencyOf(it, accountMap, defaultCurrency) == cur }.sumOf { it.amountMinor }
            val curNet = curInc - curExp
            val prefix = if (isMultiCurrency) "[$cur] " else ""
            lines.add(AssistantSummaryLine("${prefix}${if (isUrdu) "کل جمع" else "Total Income"}", MoneyFormat.format(curInc, cur), AssistantTone.INCOME))
            lines.add(AssistantSummaryLine("${prefix}${if (isUrdu) "کل مائنس" else "Total Expense"}", MoneyFormat.format(curExp, cur), AssistantTone.EXPENSE))
            lines.add(AssistantSummaryLine("${prefix}${if (isUrdu) "نیٹ فرق" else "Net Cash Flow"}", MoneyFormat.format(curNet, cur), if (curNet >= 0) AssistantTone.INCOME else AssistantTone.EXPENSE))
        }

        val relevantTxs = when (focus) {
            AssistantQueryFocus.INCOME -> incomeTxs
            AssistantQueryFocus.EXPENSE -> expenseTxs
            else -> incomeTxs + expenseTxs
        }.sortedByDescending { it.timestamp }

        lines.add(
            AssistantSummaryLine(
                if (isUrdu) "ٹرانزیکشنز" else "Transactions",
                relevantTxs.size.toString(),
                AssistantTone.NEUTRAL
            )
        )

        // Top expense category (same currency group when single currency)
        if (!isMultiCurrency && expenseTxs.isNotEmpty() && focus != AssistantQueryFocus.INCOME) {
            val topCatEntry = expenseTxs.groupBy { it.categoryId }
                .maxByOrNull { (_, list) -> list.sumOf { it.amountMinor } }
            val topCatName = topCatEntry?.key?.let { categoryMap[it] }?.let {
                if (isUrdu && it.nameUrdu.isNotBlank()) it.nameUrdu else it.name
            }
            if (!topCatName.isNullOrBlank()) {
                val topAmt = topCatEntry.value.sumOf { it.amountMinor }
                lines.add(
                    AssistantSummaryLine(
                        if (isUrdu) "سب سے زیادہ خرچ" else "Top Expense Category",
                        "$topCatName (${MoneyFormat.format(topAmt, currencies.first())})",
                        AssistantTone.EXPENSE
                    )
                )
            }
        }

        val transferCount = periodTxs.count { it.type == TransactionType.TRANSFER }
        val note = buildString {
            if (isMultiCurrency) {
                append(if (isUrdu) "مختلف کرنسیوں کو الگ الگ دکھایا گیا ہے۔ " else "Different currencies are shown separately (never combined). ")
            }
            if (transferCount > 0) {
                append(if (isUrdu) "$transferCount اکاؤنٹ منتقلی آمدنی/خرچ سے خارج رکھی گئیں۔" else "$transferCount internal transfer(s) excluded from income/expense.")
            }
        }.trim()

        return AssistantMessage(
            id = nextId.incrementAndGet(),
            isUser = false,
            title = if (isUrdu) "${range.labelUr} کی مالی تفصیل" else "${range.labelEn} Financial Summary",
            text = if (isUrdu) {
                "یہ اعداد صرف ${range.labelUr} کے اصل محفوظ شدہ ریکارڈ سے حاصل کیے گئے ہیں۔"
            } else {
                "Calculated directly from your saved local records for ${range.labelEn}."
            },
            summaryLines = lines,
            relatedTransactions = toRelated(relevantTxs.take(6), accountMap, categoryMap, defaultCurrency, isUrdu),
            showViewAllAction = relevantTxs.isNotEmpty(),
            note = note,
        )
    }

    private fun buildAllTimeSummary(
        focus: AssistantQueryFocus,
        snapshot: AssistantLedgerSnapshot,
        activeTxs: List<TransactionEntity>,
        balancesByAccId: Map<Long, Long>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, com.example.data.db.CategoryEntity>,
        isUrdu: Boolean,
    ): AssistantMessage {
        val defaultCur = snapshot.defaultCurrencyCode
        val activeAccounts = snapshot.accounts.filter { !it.isArchived }
        val currencies = (activeAccounts.map { it.currency } +
            activeTxs.map { currencyOf(it, accountMap, defaultCur) }).distinct()

        if (activeAccounts.isEmpty() && activeTxs.isEmpty()) {
            return AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = if (isUrdu) "مجموعی مالی خلاصہ" else "Overall Financial Summary",
                text = if (isUrdu) "ابھی تک کوئی اکاؤنٹ یا ٹرانزیکشن محفوظ نہیں ہے۔" else "No accounts or transactions are saved yet.",
                noDataFound = true,
            )
        }

        val isMultiCurrency = currencies.size > 1
        val lines = mutableListOf<AssistantSummaryLine>()
        currencies.forEach { cur ->
            val prefix = if (isMultiCurrency) "[$cur] " else ""
            val curBal = activeAccounts.filter { it.currency == cur }.sumOf { balancesByAccId[it.id] ?: 0L }
            val curInc = activeTxs.filter { it.type == TransactionType.INCOME && currencyOf(it, accountMap, defaultCur) == cur }.sumOf { it.amountMinor }
            val curExp = activeTxs.filter { it.type == TransactionType.EXPENSE && currencyOf(it, accountMap, defaultCur) == cur }.sumOf { it.amountMinor }

            if (focus == AssistantQueryFocus.ALL || focus == AssistantQueryFocus.INCOME) {
                lines.add(AssistantSummaryLine("${prefix}${if (isUrdu) "کل جمع (آمدنی)" else "Total Income"}", MoneyFormat.format(curInc, cur), AssistantTone.INCOME))
            }
            if (focus == AssistantQueryFocus.ALL || focus == AssistantQueryFocus.EXPENSE) {
                lines.add(AssistantSummaryLine("${prefix}${if (isUrdu) "کل مائنس (اخراجات)" else "Total Expenses"}", MoneyFormat.format(curExp, cur), AssistantTone.EXPENSE))
            }
            if (focus == AssistantQueryFocus.ALL || focus == AssistantQueryFocus.BALANCE) {
                lines.add(AssistantSummaryLine("${prefix}${if (isUrdu) "موجودہ بیلنس" else "Remaining Balance"}", MoneyFormat.format(curBal, cur), if (curBal >= 0) AssistantTone.BALANCE else AssistantTone.EXPENSE))
            }
        }

        val related = when (focus) {
            AssistantQueryFocus.INCOME -> activeTxs.filter { it.type == TransactionType.INCOME }
            AssistantQueryFocus.EXPENSE -> activeTxs.filter { it.type == TransactionType.EXPENSE }
            else -> activeTxs.filter { it.type == TransactionType.INCOME || it.type == TransactionType.EXPENSE }
        }.sortedByDescending { it.timestamp }.take(6)

        val note = if (isMultiCurrency) {
            if (isUrdu) "مختلف کرنسیوں کو الگ الگ دکھایا گیا ہے اور جمع نہیں کیا گیا۔" else "Different currencies are never added together."
        } else {
            if (isUrdu) "ابتدائی بیلنس اور اکاؤنٹ منتقلی آمدنی یا خرچ میں شامل نہیں۔" else "Opening balances and internal transfers are excluded from income/expense."
        }

        return AssistantMessage(
            id = nextId.incrementAndGet(),
            isUser = false,
            title = if (isUrdu) "مجموعی مالی تفصیل" else "Overall Financial Summary",
            text = if (isUrdu) "تمام فعال اکاؤنٹس اور اصل لیجر ریکارڈ کے مطابق:" else "Calculated from all active accounts and saved ledger records:",
            summaryLines = lines,
            relatedTransactions = toRelated(related, accountMap, categoryMap, defaultCur, isUrdu),
            showViewAllAction = related.isNotEmpty(),
            note = note,
        )
    }

    private fun buildAccountBalanceAnswer(
        accountId: Long?,
        snapshot: AssistantLedgerSnapshot,
        balancesByAccId: Map<Long, Long>,
        activeTxs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, com.example.data.db.CategoryEntity>,
        isUrdu: Boolean,
    ): AssistantMessage {
        val targetAccounts = if (accountId != null) {
            snapshot.accounts.filter { it.id == accountId }
        } else {
            snapshot.accounts.filter { !it.isArchived }
        }
        if (targetAccounts.isEmpty()) {
            return AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = if (isUrdu) "اکاؤنٹ بیلنس" else "Account Balance",
                text = if (isUrdu) "کوئی فعال اکاؤنٹ نہیں ملا۔" else "No matching active account found.",
                noDataFound = true,
            )
        }

        val lines = targetAccounts.map { acc ->
            val bal = balancesByAccId[acc.id] ?: 0L
            AssistantSummaryLine(
                label = "${acc.name} (${acc.currency})",
                valueText = MoneyFormat.format(bal, acc.currency),
                tone = if (bal >= 0) AssistantTone.BALANCE else AssistantTone.EXPENSE,
            )
        }

        val related = if (accountId != null) {
            activeTxs.filter { it.accountId == accountId || it.toAccountId == accountId }
                .sortedByDescending { it.timestamp }
                .take(6)
        } else emptyList()

        return AssistantMessage(
            id = nextId.incrementAndGet(),
            isUser = false,
            title = if (accountId != null) {
                targetAccounts.first().name
            } else {
                if (isUrdu) "تمام اکاؤنٹس کا بیلنس" else "Account Balances Breakdown"
            },
            text = if (isUrdu) "ہر اکاؤنٹ کا موجودہ اصل بیلنس:" else "Exact current balance for each account:",
            summaryLines = lines,
            relatedTransactions = toRelated(related, accountMap, categoryMap, snapshot.defaultCurrencyCode, isUrdu),
            showViewAllAction = accountId != null && related.isNotEmpty(),
        )
    }

    private fun buildPersonLedgerAnswer(
        personName: String,
        memberId: Long?,
        range: AssistantDateRange?,
        snapshot: AssistantLedgerSnapshot,
        activeTxs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, com.example.data.db.CategoryEntity>,
        isUrdu: Boolean,
    ): AssistantMessage {
        val normTarget = SmartQueryParser.normalize(personName)
        val matchingLoans = snapshot.loans.filter {
            SmartQueryParser.normalize(it.personName).contains(normTarget) || normTarget.contains(SmartQueryParser.normalize(it.personName))
        }

        val splitsByTx = snapshot.splits.groupBy { it.transactionId }
        val matchingTxs = activeTxs.filter { tx ->
            val inRange = range == null || tx.timestamp in range.startMillis..range.endMillis
            if (!inRange) return@filter false
            val matchesMember = memberId != null && (tx.memberId == memberId || splitsByTx[tx.id].orEmpty().any { it.memberId == memberId })
            val matchesNote = SmartQueryParser.normalize(tx.note).contains(normTarget)
            val matchesLoan = matchingLoans.any { it.id == tx.linkedEntityId && (tx.type == TransactionType.LOAN_GIVEN || tx.type == TransactionType.LOAN_RECEIVED || tx.type == TransactionType.LOAN_REPAYMENT) }
            matchesMember || matchesNote || matchesLoan
        }.sortedByDescending { it.timestamp }

        if (matchingLoans.isEmpty() && matchingTxs.isEmpty()) {
            return AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = if (isUrdu) "$personName کا حساب" else "$personName Ledger",
                text = if (isUrdu) {
                    "$personName کے نام پر کوئی ٹرانزیکشن یا قرض کا ریکارڈ محفوظ نہیں ہے۔"
                } else {
                    "No transactions or loan records were found for $personName."
                },
                noDataFound = true,
            )
        }

        val lines = mutableListOf<AssistantSummaryLine>()
        val cur = snapshot.defaultCurrencyCode

        // Loan receivables/payables with exact partial repayments
        val lentLoans = matchingLoans.filter { it.direction == LoanDirection.LENT }
        val borrowedLoans = matchingLoans.filter { it.direction == LoanDirection.BORROWED }
        if (lentLoans.isNotEmpty()) {
            val totalLent = lentLoans.sumOf { it.principalMinor }
            val totalRepaid = lentLoans.sumOf { loan ->
                val repFromTable = snapshot.repayments.filter { it.loanId == loan.id }.sumOf { it.amountMinor }
                maxOf(loan.paidMinor, repFromTable)
            }
            val remaining = (totalLent - totalRepaid).coerceAtLeast(0L)
            lines.add(AssistantSummaryLine(if (isUrdu) "کل دی گئی رقم" else "Total Given / Lent", MoneyFormat.format(totalLent, cur), AssistantTone.EXPENSE))
            lines.add(AssistantSummaryLine(if (isUrdu) "واپس موصول" else "Repaid / Received Back", MoneyFormat.format(totalRepaid, cur), AssistantTone.INCOME))
            lines.add(AssistantSummaryLine(if (isUrdu) "باقی وصول ہونے ہیں" else "Remaining Receivable", MoneyFormat.format(remaining, cur), if (remaining > 0) AssistantTone.WARNING else AssistantTone.INCOME))
        }
        if (borrowedLoans.isNotEmpty()) {
            val totalBorrowed = borrowedLoans.sumOf { it.principalMinor }
            val totalPaid = borrowedLoans.sumOf { loan ->
                val repFromTable = snapshot.repayments.filter { it.loanId == loan.id }.sumOf { it.amountMinor }
                maxOf(loan.paidMinor, repFromTable)
            }
            val remaining = (totalBorrowed - totalPaid).coerceAtLeast(0L)
            lines.add(AssistantSummaryLine(if (isUrdu) "کل لیا گیا قرض" else "Total Borrowed", MoneyFormat.format(totalBorrowed, cur), AssistantTone.INCOME))
            lines.add(AssistantSummaryLine(if (isUrdu) "واپس ادا کیا" else "Paid Back", MoneyFormat.format(totalPaid, cur), AssistantTone.TRANSFER))
            lines.add(AssistantSummaryLine(if (isUrdu) "باقی ادا کرنے ہیں" else "Remaining Payable", MoneyFormat.format(remaining, cur), if (remaining > 0) AssistantTone.EXPENSE else AssistantTone.INCOME))
        }

        // Also show direct income/expense transactions tied to this person if no loans OR if member has spending
        val nonLoanIncome = matchingTxs.filter { it.type == TransactionType.INCOME }.sumOf { tx ->
            if (memberId != null) splitsByTx[tx.id]?.firstOrNull { it.memberId == memberId }?.amountMinor ?: tx.amountMinor else tx.amountMinor
        }
        val nonLoanExpense = matchingTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { tx ->
            if (memberId != null) splitsByTx[tx.id]?.firstOrNull { it.memberId == memberId }?.amountMinor ?: tx.amountMinor else tx.amountMinor
        }
        if (nonLoanIncome > 0L) {
            lines.add(AssistantSummaryLine(if (isUrdu) "دیگر موصول رقم" else "Direct Income", MoneyFormat.format(nonLoanIncome, cur), AssistantTone.INCOME))
        }
        if (nonLoanExpense > 0L) {
            lines.add(AssistantSummaryLine(if (isUrdu) "دیگر ادائیگی / خرچ" else "Direct Expense / Paid", MoneyFormat.format(nonLoanExpense, cur), AssistantTone.EXPENSE))
        }

        return AssistantMessage(
            id = nextId.incrementAndGet(),
            isUser = false,
            title = if (isUrdu) "$personName کا حساب" else "$personName Account Summary",
            text = if (isUrdu) "$personName سے متعلق محفوظ شدہ لین دین اور قرض کا اصل حساب:" else "Calculated from saved loans, repayments, and ledger entries for $personName:",
            summaryLines = lines,
            relatedTransactions = toRelated(matchingTxs.take(6), accountMap, categoryMap, cur, isUrdu),
            showViewAllAction = matchingTxs.isNotEmpty(),
        )
    }

    private fun buildCategoryAnswer(
        categoryId: Long,
        categoryName: String,
        range: AssistantDateRange?,
        activeTxs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, com.example.data.db.CategoryEntity>,
        defaultCurrency: String,
        isUrdu: Boolean,
    ): AssistantMessage {
        val catTxs = activeTxs.filter {
            it.categoryId == categoryId &&
                (it.type == TransactionType.INCOME || it.type == TransactionType.EXPENSE) &&
                (range == null || it.timestamp in range.startMillis..range.endMillis)
        }.sortedByDescending { it.timestamp }

        if (catTxs.isEmpty()) {
            return AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = categoryName,
                text = if (isUrdu) "$categoryName میں کوئی ٹرانزیکشن نہیں ملی۔" else "No transactions found for category $categoryName.",
                noDataFound = true,
            )
        }

        val currencies = catTxs.map { currencyOf(it, accountMap, defaultCurrency) }.distinct()
        val lines = currencies.map { cur ->
            val sum = catTxs.filter { currencyOf(it, accountMap, defaultCurrency) == cur }.sumOf { it.amountMinor }
            AssistantSummaryLine(
                label = if (currencies.size > 1) "$categoryName [$cur]" else (if (isUrdu) "کل رقم" else "Total"),
                valueText = MoneyFormat.format(sum, cur),
                tone = if (catTxs.first().type == TransactionType.INCOME) AssistantTone.INCOME else AssistantTone.EXPENSE,
            )
        } + AssistantSummaryLine(
            if (isUrdu) "ٹرانزیکشنز" else "Transactions",
            catTxs.size.toString(),
            AssistantTone.NEUTRAL
        )

        return AssistantMessage(
            id = nextId.incrementAndGet(),
            isUser = false,
            title = range?.let { "$categoryName • ${if (isUrdu) it.labelUr else it.labelEn}" } ?: categoryName,
            text = if (isUrdu) "$categoryName کا اصل ریکارڈ:" else "Actual ledger totals for $categoryName:",
            summaryLines = lines,
            relatedTransactions = toRelated(catTxs.take(6), accountMap, categoryMap, defaultCurrency, isUrdu),
            showViewAllAction = true,
        )
    }

    private fun buildComparisonAnswer(
        cur: AssistantDateRange,
        prev: AssistantDateRange,
        focus: AssistantQueryFocus,
        activeTxs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        defaultCurrency: String,
        isUrdu: Boolean,
    ): AssistantMessage {
        val targetType = if (focus == AssistantQueryFocus.INCOME) TransactionType.INCOME else TransactionType.EXPENSE
        val curTxs = activeTxs.filter { it.type == targetType && it.timestamp in cur.startMillis..cur.endMillis }
        val prevTxs = activeTxs.filter { it.type == targetType && it.timestamp in prev.startMillis..prev.endMillis }

        val currencies = (curTxs + prevTxs).map { currencyOf(it, accountMap, defaultCurrency) }.distinct()
            .ifEmpty { listOf(defaultCurrency) }

        val lines = mutableListOf<AssistantSummaryLine>()
        currencies.forEach { c ->
            val curVal = curTxs.filter { currencyOf(it, accountMap, defaultCurrency) == c }.sumOf { it.amountMinor }
            val prevVal = prevTxs.filter { currencyOf(it, accountMap, defaultCurrency) == c }.sumOf { it.amountMinor }
            val diff = curVal - prevVal
            val prefix = if (currencies.size > 1) "[$c] " else ""
            lines.add(AssistantSummaryLine("$prefix${if (isUrdu) cur.labelUr else cur.labelEn}", MoneyFormat.format(curVal, c), AssistantTone.EXPENSE))
            lines.add(AssistantSummaryLine("$prefix${if (isUrdu) prev.labelUr else prev.labelEn}", MoneyFormat.format(prevVal, c), AssistantTone.NEUTRAL))
            val pctText = if (prevVal > 0L) {
                val pct = BigDecimal(diff).multiply(BigDecimal(100))
                    .divide(BigDecimal(prevVal), 1, RoundingMode.HALF_UP)
                " (${if (diff > 0) "+" else ""}${pct}%)"
            } else ""
            lines.add(
                AssistantSummaryLine(
                    "$prefix${if (isUrdu) "فرق" else "Difference"}",
                    (if (diff > 0) "+" else "") + MoneyFormat.format(diff, c) + pctText,
                    if (diff <= 0 && targetType == TransactionType.EXPENSE) AssistantTone.INCOME else if (diff >= 0 && targetType == TransactionType.INCOME) AssistantTone.INCOME else AssistantTone.EXPENSE,
                )
            )
        }

        val kindEn = if (targetType == TransactionType.INCOME) "income" else "spending"
        val kindUr = if (targetType == TransactionType.INCOME) "آمدنی" else "خرچ"
        return AssistantMessage(
            id = nextId.incrementAndGet(),
            isUser = false,
            title = if (isUrdu) "${prev.labelUr} بمقابلہ ${cur.labelUr}" else "${cur.labelEn} vs ${prev.labelEn}",
            text = if (isUrdu) "$kindUr کا اصل موازنہ:" else "Direct comparison of your saved $kindEn:",
            summaryLines = lines,
            noDataFound = curTxs.isEmpty() && prevTxs.isEmpty(),
            showViewAllAction = curTxs.isNotEmpty() || prevTxs.isNotEmpty(),
        )
    }

    private fun buildLoansSummary(
        receivablesOnly: Boolean?,
        snapshot: AssistantLedgerSnapshot,
        accountMap: Map<Long, AccountEntity>,
        isUrdu: Boolean,
    ): AssistantMessage {
        val relevant = snapshot.loans.filter { loan ->
            when (receivablesOnly) {
                true -> loan.direction == LoanDirection.LENT
                false -> loan.direction == LoanDirection.BORROWED
                null -> true
            }
        }
        if (relevant.isEmpty()) {
            return AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = if (isUrdu) "قرض / لین دین" else "Receivables & Payables",
                text = if (isUrdu) "کوئی قرض کا ریکارڈ محفوظ نہیں ہے۔" else "No active loan or debt records found.",
                noDataFound = true,
            )
        }

        val lines = mutableListOf<AssistantSummaryLine>()
        relevant.forEach { loan ->
            val cur = accountMap[loan.accountId]?.currency ?: snapshot.defaultCurrencyCode
            val repaid = maxOf(
                loan.paidMinor,
                snapshot.repayments.filter { it.loanId == loan.id }.sumOf { it.amountMinor }
            )
            val remaining = (loan.principalMinor - repaid).coerceAtLeast(0L)
            if (remaining > 0L) {
                val role = if (loan.direction == LoanDirection.LENT) {
                    if (isUrdu) "وصول ہونے ہیں" else "owes you"
                } else {
                    if (isUrdu) "ادا کرنے ہیں" else "you owe"
                }
                lines.add(
                    AssistantSummaryLine(
                        "${loan.personName} ($role)",
                        MoneyFormat.format(remaining, cur),
                        if (loan.direction == LoanDirection.LENT) AssistantTone.INCOME else AssistantTone.EXPENSE,
                    )
                )
            }
        }

        if (lines.isEmpty()) {
            return AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = if (isUrdu) "قرض مکمل ادا ہو چکا" else "All Settled",
                text = if (isUrdu) "تمام قرضے مکمل طور پر واپس/ادا ہو چکے ہیں۔" else "All recorded loans are fully settled.",
            )
        }

        return AssistantMessage(
            id = nextId.incrementAndGet(),
            isUser = false,
            title = if (isUrdu) "باقی وصولی اور ادائیگی" else "Outstanding Receivables & Payables",
            text = if (isUrdu) "قرض اور جزوی ادائیگیوں کا اصل باقی حساب:" else "Calculated after deducting all recorded partial repayments:",
            summaryLines = lines,
        )
    }

    private fun currencyOf(
        tx: TransactionEntity,
        accountMap: Map<Long, AccountEntity>,
        defaultCurrency: String,
    ): String = accountMap[tx.accountId]?.currency ?: defaultCurrency

    private fun toRelated(
        txs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, com.example.data.db.CategoryEntity>,
        defaultCurrency: String,
        isUrdu: Boolean,
    ): List<AssistantRelatedTx> = txs.map { tx ->
        val cur = currencyOf(tx, accountMap, defaultCurrency)
        val cat = tx.categoryId?.let { categoryMap[it] }
        val catLabel = cat?.let { if (isUrdu && it.nameUrdu.isNotBlank()) it.nameUrdu else it.name } ?: ""
        val accLabel = accountMap[tx.accountId]?.name ?: ""
        AssistantRelatedTx(
            transaction = tx,
            dateLabel = DateFormatUtil.formatDate(tx.timestamp, isUrdu),
            description = tx.note.ifBlank { catLabel.ifBlank { tx.type.name } },
            accountName = accLabel,
            categoryName = catLabel,
            amountFormatted = MoneyFormat.format(tx.amountMinor, cur),
            isIncome = tx.type == TransactionType.INCOME || tx.type == TransactionType.LOAN_RECEIVED || tx.type == TransactionType.COMMITTEE_PAYOUT,
            isTransfer = tx.type == TransactionType.TRANSFER,
        )
    }

    private fun containsUrduScript(text: String): Boolean =
        text.any { ch -> ch in '\u0600'..'\u06FF' }
}
