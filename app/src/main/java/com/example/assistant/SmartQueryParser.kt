package com.example.assistant

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Pure Kotlin, 100% offline rule-based natural language query parser.
 * Supports Urdu script, Roman Urdu, and English financial questions.
 */
object SmartQueryParser {

    private val incomeKeywords = listOf(
        "جمع", "آمدنی", "آمدن", "وصولی", "وصول", "ملے", "ملی", "آئے", "آئی", "کمائی",
        "jama", "aamdan", "aamdani", "wusool", "vasool", "mile", "aaye", "kamai",
        "income", "received", "receive", "credit", "credited", "earned", "earn", "inflow", "deposit", "salary"
    )

    private val expenseKeywords = listOf(
        "مائنس", "خرچ", "خرچہ", "اخراجات", "ادائیگی", "نکالے", "نکالا", "گئے", "گیا", "دیے", "دیئے", "دیا",
        "kharch", "kharcha", "minus", "nikale", "gaye", "diye", "diya",
        "expense", "expenses", "spent", "spend", "spending", "debit", "debited", "paid", "pay", "outflow", "cost"
    )

    private val balanceKeywords = listOf(
        "باقی", "بچا", "بچی", "بچے", "موجود", "بیلنس", "پاس", "اکاؤنٹ میں", "رقم ہے",
        "baki", "baqi", "bacha", "bachi", "maujood", "balance", "remaining", "left", "available", "net worth"
    )

    private val allAccountsKeywords = listOf(
        "کس اکاؤنٹ", "ہر اکاؤنٹ", "تمام اکاؤنٹ", "سب اکاؤنٹ", "اکاؤنٹس",
        "which account", "each account", "every account", "all accounts", "per account", "kis account"
    )

    private val compareKeywords = listOf(
        "مقابلے", "مقابلہ", "موازنہ", "تبدیلی", "زیادہ یا کم",
        "compare", "comparison", "versus", " vs ", "muqable", "muqabla", "compared to"
    )

    private val receivableKeywords = listOf(
        "واپس ملنے", "ملنا ہے", "لینا ہے", "لینے ہیں", "قرض دیا", "کس سے",
        "owes me", "owe me", "receivable", "receivables", "lent", "wapas milne", "lene hain", "to receive"
    )

    private val payableKeywords = listOf(
        "دینا ہے", "دینے ہیں", "واپس کرنے", "قرض لیا", "کس کو دینے",
        "i owe", "payable", "payables", "borrowed", "dene hain", "wapas karne", "to pay"
    )

    private val personStopWords = setOf(
        "ali", "me", "my", "to", "from", "of", "in", "on", "at", "by", "is", "are", "the", "a", "an",
        "cash", "bank", "account", "other", "income", "expense", "balance", "total", "today", "month",
        "week", "year", "money", "last", "this", "yesterday", "tomorrow", "spent", "paid", "received",
        "جمع", "خرچ", "کل", "آج", "اس", "میں", "سے", "کو", "کی", "کا", "کے", "کتنی", "کتنا", "کتنے", "پیسے",
        "رقم", "بیلنس", "مہینے", "ہفتے", "سال", "اکاؤنٹ", "باقی", "آمدنی"
    )

    private val isoDateRegex = Regex("""(\d{4})-(\d{1,2})-(\d{1,2})""")
    private val dmyDateRegex = Regex("""(\d{1,2})[/-](\d{1,2})[/-](\d{2,4})""")

    private val monthNameMap = mapOf(
        "jan" to 0, "january" to 0, "جنوری" to 0,
        "feb" to 1, "february" to 1, "فروری" to 1,
        "mar" to 2, "march" to 2, "مارچ" to 2,
        "apr" to 3, "april" to 3, "اپریل" to 3,
        "may" to 4, "مئی" to 4,
        "jun" to 5, "june" to 5, "جون" to 5,
        "jul" to 6, "july" to 6, "جولائی" to 6,
        "aug" to 7, "august" to 7, "اگست" to 7,
        "sep" to 8, "sept" to 8, "september" to 8, "ستمبر" to 8,
        "oct" to 9, "october" to 9, "اکتوبر" to 9,
        "nov" to 10, "november" to 10, "نومبر" to 10,
        "dec" to 11, "december" to 11, "دسمبر" to 11,
    )

    private val dayMonthRegex = Regex(
        """(\d{1,2})\s+(january|jan|february|feb|march|mar|april|apr|may|june|jun|july|jul|august|aug|september|sept|sep|october|oct|november|nov|december|dec|جنوری|فروری|مارچ|اپریل|مئی|جون|جولائی|اگست|ستمبر|اکتوبر|نومبر|دسمبر)(?:\s+(\d{4}))?""",
        RegexOption.IGNORE_CASE
    )

    fun normalize(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                '۰', '٠' -> sb.append('0')
                '۱', '١' -> sb.append('1')
                '۲', '٢' -> sb.append('2')
                '۳', '٣' -> sb.append('3')
                '۴', '٤' -> sb.append('4')
                '۵', '٥' -> sb.append('5')
                '۶', '٦' -> sb.append('6')
                '۷', '٧' -> sb.append('7')
                '۸', '٨' -> sb.append('8')
                '۹', '٩' -> sb.append('9')
                'ي', 'ى' -> sb.append('ی')
                'ك' -> sb.append('ک')
                '؟', '?', '!', '۔', ',', '،', ';', ':' -> sb.append(' ')
                else -> sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString().replace(Regex("""\s+"""), " ").trim()
    }

    fun parse(
        rawQuery: String,
        snapshot: AssistantLedgerSnapshot,
        isUrduPreferred: Boolean,
    ): ParsedAssistantQuery {
        val q = normalize(rawQuery)
        if (q.isBlank()) return ParsedAssistantQuery.Unknown(rawQuery)
        val padded = " $q "
        val now = snapshot.nowMillis

        // 1. Disambiguate ambiguous Urdu "کل" (meaning BOTH "yesterday/tomorrow" AND "total")
        val hasKal = Regex("""(?<!\S)کل(?!\S)""").containsMatchIn(q)
        val hasExplicitYesterday = q.contains("گزشتہ کل") || q.contains("پچھلے کل") || q.contains("yesterday")
        val hasExplicitTomorrow = q.contains("آنے والا کل") || q.contains("آنے والے کل") || q.contains("tomorrow")
        val hasOtherPeriodWord = q.contains("مہین") || q.contains("ماہ") || q.contains("ہفت") ||
            q.contains("سال") || q.contains("آج") || q.contains("today") || q.contains("month") ||
            q.contains("week") || q.contains("year") || q.contains("تاریخ")

        val kalLooksLikeTotal = q.contains("میری کل") || q.contains("میرا کل") || q.contains("مجموعی کل") ||
            q.contains("کل کتنی") || q.contains("کل کتنے") || q.contains("کل جمع") ||
            q.contains("کل مائنس") || q.contains("کل اخراجات") || q.contains("کل آمدنی") ||
            q.contains("کل بیلنس") || q.contains("کل رقم") || hasOtherPeriodWord

        val hasPastContext = q.contains("ہوئی") || q.contains("ہوا") || q.contains("ہوئے") ||
            q.contains("گئے") || q.contains("آئے") || q.contains("تھا") || q.contains("تھے") ||
            q.contains("کئے") || q.contains("کیا") || q.contains("ملے") || q.contains("دیے")
        val hasFutureContext = q.contains("آنے والا") || q.contains("ہوگا") || q.contains("ہوگی") ||
            q.contains("ہوں گے") || q.contains("دینا ہوگا") || q.contains("کرنا ہے") || q.contains("tomorrow")

        if (hasKal && !kalLooksLikeTotal && !hasExplicitYesterday && !hasExplicitTomorrow && !hasPastContext && !hasFutureContext) {
            return ParsedAssistantQuery.ClarificationNeeded(
                promptEn = "Did you mean yesterday, tomorrow, or the overall total?",
                promptUr = "آپ کا مطلب گزشتہ کل ہے، آنے والا کل، یا مجموعی (Total) حساب؟",
                optionsEn = listOf("Yesterday summary", "Overall total"),
                optionsUr = listOf("گزشتہ کل کا حساب", "مجموعی کل حساب"),
            )
        }

        // 2. Determine focus (income / expense / balance / all)
        val hasIncome = containsAny(q, incomeKeywords)
        val hasExpense = containsAny(q, expenseKeywords)
        val hasBalance = containsAny(q, balanceKeywords)
        val focus = when {
            hasIncome && !hasExpense -> AssistantQueryFocus.INCOME
            hasExpense && !hasIncome -> AssistantQueryFocus.EXPENSE
            hasBalance && !hasIncome && !hasExpense -> AssistantQueryFocus.BALANCE
            else -> AssistantQueryFocus.ALL
        }

        // 3. Detect date range (explicit dates / custom ranges / relative)
        val dateRange = extractDateRange(q, now, hasExplicitYesterday, hasExplicitTomorrow, hasKal && !kalLooksLikeTotal, hasFutureContext)

        // 4. Period comparison ("گزشتہ مہینے کے مقابلے میں اس مہینے...")
        if (containsAny(padded, compareKeywords)) {
            val isYear = q.contains("سال") || q.contains("year")
            val isWeek = q.contains("ہفت") || q.contains("week")
            val (cur, prev) = when {
                isYear -> yearRange(now, 0) to yearRange(now, -1)
                isWeek -> weekRange(now, 0) to weekRange(now, -1)
                else -> monthRange(now, 0) to monthRange(now, -1)
            }
            return ParsedAssistantQuery.PeriodComparison(
                currentRange = cur,
                previousRange = prev,
                focus = if (focus == AssistantQueryFocus.ALL) AssistantQueryFocus.EXPENSE else focus
            )
        }

        // 5. All accounts breakdown ("کس اکاؤنٹ میں کتنی رقم ہے؟")
        if (containsAny(q, allAccountsKeywords)) {
            return ParsedAssistantQuery.AccountBalance(accountId = null)
        }

        // 6. Specific account balance check
        val matchedAccount = findMatchingAccount(q, snapshot)
        if (matchedAccount != null && (hasBalance || (!hasIncome && !hasExpense && dateRange == null))) {
            return ParsedAssistantQuery.AccountBalance(accountId = matchedAccount.id)
        }

        // 7. Receivables / payables summary ("مجھے کس سے کتنے پیسے واپس ملنے ہیں؟")
        val wantsReceivables = containsAny(q, receivableKeywords)
        val wantsPayables = containsAny(q, payableKeywords)
        val matchedPerson = findMatchingPerson(q, snapshot)
        if (matchedPerson != null) {
            return ParsedAssistantQuery.PersonLedger(
                personName = matchedPerson.first,
                memberId = matchedPerson.second,
                focus = focus,
                range = dateRange,
            )
        }
        if (wantsReceivables || wantsPayables) {
            val recOnly = when {
                wantsReceivables && !wantsPayables -> true
                wantsPayables && !wantsReceivables -> false
                else -> null
            }
            return ParsedAssistantQuery.ReceivablesPayables(receivablesOnly = recOnly)
        }

        // 8. Category-specific query
        val matchedCategory = findMatchingCategory(q, snapshot)
        if (matchedCategory != null) {
            return ParsedAssistantQuery.CategorySummary(
                categoryId = matchedCategory.id,
                categoryName = if (isUrduPreferred && matchedCategory.nameUrdu.isNotBlank()) matchedCategory.nameUrdu else matchedCategory.name,
                range = dateRange,
            )
        }

        // 9. Date-range summary
        if (dateRange != null) {
            return ParsedAssistantQuery.PeriodSummary(
                range = dateRange,
                focus = if (focus == AssistantQueryFocus.BALANCE) AssistantQueryFocus.ALL else focus,
            )
        }

        // 10. Overall balance / all-time income or expense
        if (hasBalance || hasIncome || hasExpense || q.contains("total") || q.contains("summary") || q.contains("خلاصہ") || q.contains("حساب")) {
            return ParsedAssistantQuery.AllTimeSummary(focus = focus)
        }

        // 11. Detect ambiguous "How much?" / bare number / person inquiry without known record
        if (q.contains("علی") || Regex("""(?<!\S)ali(?!\S)""").containsMatchIn(q)) {
            return ParsedAssistantQuery.PersonLedger(
                personName = if (isUrduPreferred) "علی" else "Ali",
                memberId = null,
                focus = focus,
                range = dateRange,
            )
        }

        // Ambiguous short word like "کتنے" / "kitne" / "money"
        if (q.contains("کتن") || q.contains("kitn") || q.contains("how much") || q.contains("پیسے")) {
            return ParsedAssistantQuery.ClarificationNeeded(
                promptEn = "Could you specify what you'd like to check?",
                promptUr = "براہ کرم وضاحت کریں کہ آپ کیا معلوم کرنا چاہتے ہیں؟",
                optionsEn = listOf("Today's summary", "This month expenses", "Remaining balance"),
                optionsUr = listOf("آج کتنی جمع رقم ہوئی؟", "اس مہینے کل کتنا خرچ ہوا؟", "میرے پاس کتنا بیلنس بچا ہے؟"),
            )
        }

        return ParsedAssistantQuery.Unknown(rawQuery)
    }

    private fun containsAny(text: String, keywords: List<String>): Boolean =
        keywords.any { text.contains(it) }

    private fun findMatchingAccount(q: String, snapshot: AssistantLedgerSnapshot) =
        snapshot.accounts
            .filter { !it.isArchived }
            .sortedByDescending { it.name.length }
            .firstOrNull { acc ->
                val name = normalize(acc.name)
                if (name.length >= 2 && q.contains(name)) return@firstOrNull true
                when (acc.type.name) {
                    "CASH" -> q.contains("کیش") || q.contains("نقد") || Regex("""\bcash\b""").containsMatchIn(q)
                    "JAZZCASH" -> q.contains("جاز کیش") || q.contains("جازکیش") || q.contains("jazzcash") || q.contains("jazz cash")
                    "EASYPAISA" -> q.contains("ایزی پیسہ") || q.contains("ایزی پیسا") || q.contains("easypaisa") || q.contains("easy paisa")
                    else -> false
                }
            }

    private fun findMatchingCategory(q: String, snapshot: AssistantLedgerSnapshot) =
        snapshot.categories
            .sortedByDescending { maxOf(it.name.length, it.nameUrdu.length) }
            .firstOrNull { cat ->
                val en = normalize(cat.name)
                val ur = normalize(cat.nameUrdu)
                val matchEn = en.length >= 3 && en !in setOf("other", "food") && Regex("""\b${Regex.escape(en)}\b""").containsMatchIn(q)
                val matchFood = en == "food" && (q.contains("food") || q.contains("کھانا"))
                val matchUr = ur.length >= 3 && !ur.startsWith("دیگر") && q.contains(ur)
                matchEn || matchFood || matchUr
            }

    private fun findMatchingPerson(q: String, snapshot: AssistantLedgerSnapshot): Pair<String, Long?>? {
        // 1. Check active family members first
        val member = snapshot.members
            .filter { !it.isDeleted && it.name.trim().length >= 2 }
            .sortedByDescending { it.name.length }
            .firstOrNull { m ->
                val norm = normalize(m.name)
                norm.length >= 2 && norm !in personStopWords && containsWord(q, norm)
            }
        if (member != null) return member.name to member.id

        // 2. Check distinct loan person names
        val loanPerson = snapshot.loans
            .map { it.personName.trim() }
            .filter { it.length >= 2 }
            .distinctBy { normalize(it) }
            .sortedByDescending { it.length }
            .firstOrNull { name ->
                val norm = normalize(name)
                norm.length >= 2 && norm !in personStopWords && containsWord(q, norm)
            }
        if (loanPerson != null) return loanPerson to null

        // 3. Common Urdu/English pattern: "علی کو کتنے..." / "علی سے کتنے..." / "paid to <Name>"
        val urduToMatch = Regex("""(\S{2,20})\s+(?:کو|سے)\s+(?:کتنے|کتنی|پیسے|رقم|واپس|دیے|ملنے|لینے|دینے)""").find(q)
        if (urduToMatch != null) {
            val candidate = urduToMatch.groupValues[1].trim()
            if (candidate.length >= 2 && candidate !in personStopWords && candidate != "کس" && candidate != "مجھ" && candidate != "مجھے") {
                return candidate to null
            }
        }
        val enMatch = Regex("""(?:to|from|for)\s+([a-z]{3,20})""").find(q)
        if (enMatch != null) {
            val candidate = enMatch.groupValues[1].trim()
            if (candidate !in personStopWords) {
                // Only match if it looks like a person appearing in loans/members/tx notes
                val existsInNotes = snapshot.transactions.any { !it.isDeleted && normalize(it.note).contains(candidate) }
                if (existsInNotes) return candidate.replaceFirstChar { it.uppercaseChar() } to null
            }
        }
        return null
    }

    private fun containsWord(text: String, word: String): Boolean {
        val pattern = Regex("""(?<!\S)${Regex.escape(word)}(?!\S)""")
        return pattern.containsMatchIn(text) || (word.length >= 4 && text.contains(word))
    }

    private fun extractDateRange(
        q: String,
        nowMillis: Long,
        explicitYesterday: Boolean,
        explicitTomorrow: Boolean,
        contextualKal: Boolean,
        hasFutureContext: Boolean,
    ): AssistantDateRange? {
        // Check explicit ISO date range (two dates)
        val isoMatches = isoDateRegex.findAll(q).toList()
        if (isoMatches.size >= 2) {
            val d1 = parseIso(isoMatches[0].value)
            val d2 = parseIso(isoMatches[1].value)
            if (d1 != null && d2 != null) {
                val start = startOfDay(minOf(d1, d2))
                val end = endOfDay(maxOf(d1, d2))
                return AssistantDateRange(start, end, formatShortDate(start) + " – " + formatShortDate(end), formatShortDate(start) + " تا " + formatShortDate(end))
            }
        }
        if (isoMatches.size == 1) {
            val d = parseIso(isoMatches[0].value)
            if (d != null) {
                val label = formatShortDate(d)
                return AssistantDateRange(startOfDay(d), endOfDay(d), label, label)
            }
        }

        // Check d/m/yyyy range or single date
        val dmyMatches = dmyDateRegex.findAll(q).toList()
        if (dmyMatches.size >= 2) {
            val d1 = parseDmy(dmyMatches[0].groupValues)
            val d2 = parseDmy(dmyMatches[1].groupValues)
            if (d1 != null && d2 != null) {
                val start = startOfDay(minOf(d1, d2))
                val end = endOfDay(maxOf(d1, d2))
                val label = formatShortDate(start) + " – " + formatShortDate(end)
                return AssistantDateRange(start, end, label, label)
            }
        }
        if (dmyMatches.size == 1) {
            val d = parseDmy(dmyMatches[0].groupValues)
            if (d != null) {
                val label = formatShortDate(d)
                return AssistantDateRange(startOfDay(d), endOfDay(d), label, label)
            }
        }

        // Check "20 Dec" / "20 دسمبر"
        val dmMatches = dayMonthRegex.findAll(q).toList()
        if (dmMatches.isNotEmpty()) {
            val parsedDates = dmMatches.mapNotNull { m ->
                val day = m.groupValues[1].toIntOrNull() ?: return@mapNotNull null
                val month = monthNameMap[m.groupValues[2].lowercase(Locale.US)] ?: return@mapNotNull null
                val year = m.groupValues[3].toIntOrNull() ?: Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.YEAR)
                Calendar.getInstance().apply {
                    set(year, month, day, 12, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            }
            if (parsedDates.size >= 2) {
                val s = startOfDay(minOf(parsedDates[0], parsedDates[1]))
                val e = endOfDay(maxOf(parsedDates[0], parsedDates[1]))
                return AssistantDateRange(s, e, "${formatShortDate(s)} – ${formatShortDate(e)}", "${formatShortDate(s)} تا ${formatShortDate(e)}")
            } else if (parsedDates.size == 1) {
                val s = startOfDay(parsedDates[0])
                val e = endOfDay(parsedDates[0])
                return AssistantDateRange(s, e, formatShortDate(s), formatShortDate(s))
            }
        }

        return when {
            q.contains("آج") || Regex("""\btoday\b""").containsMatchIn(q) || Regex("""\baaj\b""").containsMatchIn(q) -> {
                dayRange(nowMillis, 0, "Today", "آج")
            }
            explicitTomorrow || (contextualKal && hasFutureContext) -> {
                dayRange(nowMillis, +1, "Tomorrow", "آنے والا کل", isFuture = true)
            }
            explicitYesterday || (contextualKal && !hasFutureContext) -> {
                dayRange(nowMillis, -1, "Yesterday", "گزشتہ کل")
            }
            q.contains("گزشتہ ہفت") || q.contains("پچھلے ہفت") || q.contains("پچھلا ہفت") || q.contains("last week") || q.contains("pichle hafte") -> {
                weekRange(nowMillis, -1)
            }
            q.contains("اس ہفت") || q.contains("this week") || q.contains("is hafte") -> {
                weekRange(nowMillis, 0)
            }
            q.contains("گزشتہ مہین") || q.contains("پچھلے مہین") || q.contains("پچھلا مہین") || q.contains("پچھلے ماہ") || q.contains("last month") || q.contains("pichle mahine") -> {
                monthRange(nowMillis, -1)
            }
            q.contains("اس مہین") || q.contains("اس ماہ") || q.contains("this month") || q.contains("is mahine") -> {
                monthRange(nowMillis, 0)
            }
            q.contains("گزشتہ سال") || q.contains("پچھلے سال") || q.contains("last year") || q.contains("pichle saal") -> {
                yearRange(nowMillis, -1)
            }
            q.contains("اس سال") || q.contains("this year") || q.contains("is saal") -> {
                yearRange(nowMillis, 0)
            }
            else -> null
        }
    }

    private fun parseIso(str: String): Long? {
        val parts = str.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = (parts[1].toIntOrNull() ?: return null) - 1
        val d = parts[2].toIntOrNull() ?: return null
        if (m !in 0..11 || d !in 1..31) return null
        return Calendar.getInstance().apply {
            set(y, m, d, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun parseDmy(groups: List<String>): Long? {
        val d = groups.getOrNull(1)?.toIntOrNull() ?: return null
        val m = (groups.getOrNull(2)?.toIntOrNull() ?: return null) - 1
        var y = groups.getOrNull(3)?.toIntOrNull() ?: return null
        if (y < 100) y += 2000
        if (m !in 0..11 || d !in 1..31) return null
        return Calendar.getInstance().apply {
            set(y, m, d, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun formatShortDate(millis: Long): String =
        SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(millis)

    fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun endOfDay(millis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis

    fun dayRange(nowMillis: Long, dayOffset: Int, labelEn: String, labelUr: String, isFuture: Boolean = false): AssistantDateRange {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }
        return AssistantDateRange(
            startMillis = startOfDay(cal.timeInMillis),
            endMillis = endOfDay(cal.timeInMillis),
            labelEn = labelEn,
            labelUr = labelUr,
            isFuture = isFuture,
        )
    }

    fun weekRange(nowMillis: Long, weekOffset: Int): AssistantDateRange {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            firstDayOfWeek = Calendar.MONDAY
            add(Calendar.WEEK_OF_YEAR, weekOffset)
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        }
        val start = startOfDay(cal.timeInMillis)
        cal.add(Calendar.DAY_OF_YEAR, 6)
        val end = endOfDay(cal.timeInMillis)
        val en = if (weekOffset == 0) "This Week" else "Last Week"
        val ur = if (weekOffset == 0) "اس ہفتے" else "گزشتہ ہفتے"
        return AssistantDateRange(start, end, en, ur)
    }

    fun monthRange(nowMillis: Long, monthOffset: Int): AssistantDateRange {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
        val start = startOfDay(cal.timeInMillis)
        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
        val end = endOfDay(cal.timeInMillis)
        val en = if (monthOffset == 0) "This Month" else "Last Month"
        val ur = if (monthOffset == 0) "اس مہینے" else "گزشتہ مہینے"
        return AssistantDateRange(start, end, en, ur)
    }

    fun yearRange(nowMillis: Long, yearOffset: Int): AssistantDateRange {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.YEAR, yearOffset)
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val start = startOfDay(cal.timeInMillis)
        cal.set(Calendar.MONTH, Calendar.DECEMBER)
        cal.set(Calendar.DAY_OF_MONTH, 31)
        val end = endOfDay(cal.timeInMillis)
        val en = if (yearOffset == 0) "This Year" else "Last Year"
        val ur = if (yearOffset == 0) "اس سال" else "گزشتہ سال"
        return AssistantDateRange(start, end, en, ur)
    }
}
