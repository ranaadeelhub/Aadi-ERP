package com.example.assistant

import com.example.data.db.AccountType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * 100% offline hybrid natural-language parser supporting:
 * - Roman Urdu / Roman English (primary conversational style)
 * - Standard English
 * - Mixed Roman Urdu & English
 * - Urdu script
 * - Spelling mistakes / typos / incomplete sentences
 * - Multi-turn follow-up resolution via [AssistantConversationContext]
 * - Strict profile awareness (Personal Finance vs Business)
 */
object SmartQueryParser {

    // Canonical typo/variant normalization table applied token-by-token
    private val typoNormalization = mapOf(
        // Today / yesterday / time
        "aj" to "aaj", "aajj" to "aaj", "tday" to "today", "tody" to "today", "toady" to "today",
        "ystrday" to "yesterday", "yestrday" to "yesterday", "yestarday" to "yesterday",
        "pichlay" to "pichle", "pechle" to "pichle", "pchle" to "pichle", "pichla" to "pichle",
        "pichli" to "pichle", "pichly" to "pichle", "guzishta" to "pichle", "prev" to "last", "previous" to "last",
        "mahinay" to "month", "mahine" to "month", "maheene" to "month", "maheena" to "month",
        "mahina" to "month", "mheene" to "month", "moth" to "month", "mnth" to "month", "mont" to "month", "maah" to "month",
        "haftay" to "week", "hafte" to "week", "hafta" to "week", "hfte" to "week", "wk" to "week", "wek" to "week",
        "saal" to "year", "sal" to "year", "yr" to "year", "yar" to "year",
        "abhi" to "current", "abh" to "current", "filhal" to "current",
        "iss" to "is", "isme" to "is",
        // Income
        "incom" to "income", "incme" to "income", "incomme" to "income", "incoe" to "income", "icome" to "income",
        "aamdni" to "income", "amdani" to "income", "amdan" to "income", "aamdani" to "income",
        "aamdn" to "income", "kamai" to "income", "kamaai" to "income", "kamaye" to "income",
        "jama" to "income", "jmaa" to "income", "wusool" to "received", "vasool" to "received",
        "wasool" to "received", "recv" to "received", "recieved" to "received", "recived" to "received",
        "salry" to "salary", "tankhwa" to "salary", "tankhwah" to "salary",
        // Expense
        "expenes" to "expense", "expnse" to "expense", "expences" to "expense", "expence" to "expense",
        "expenss" to "expense", "expnses" to "expense", "expens" to "expense", "epense" to "expense",
        "kharch" to "expense", "kharcha" to "expense", "kharchay" to "expense", "kharchoon" to "expense",
        "khrch" to "expense", "khrcha" to "expense", "karch" to "expense", "karcha" to "expense",
        "kharchon" to "expense", "khrche" to "expense", "kharche" to "expense", "ekhrajat" to "expense",
        "ikhrajat" to "expense", "spnd" to "spend", "spnt" to "spent", "spendng" to "spending",
        // Balance
        "balnce" to "balance", "blnce" to "balance", "balans" to "balance", "balace" to "balance",
        "bal" to "balance", "blnc" to "balance", "baqya" to "remaining", "baki" to "remaining",
        "baqi" to "remaining", "baqee" to "remaining", "bache" to "remaining", "bacha" to "remaining",
        "bachi" to "remaining", "bcha" to "remaining", "bchi" to "remaining", "remianing" to "remaining",
        "remaning" to "remaining", "rmaining" to "remaining", "mojood" to "available", "maujood" to "available",
        // Money / question words
        "paisay" to "paise", "pesay" to "paise", "pese" to "paise", "paisa" to "paise",
        "rupay" to "rupees", "rupee" to "rupees", "rupaye" to "rupees", "rp" to "rs",
        "ktni" to "kitni", "ktna" to "kitna", "ktne" to "kitne", "kitny" to "kitne",
        // Comparison / difference
        "compair" to "compare", "comapre" to "compare", "copare" to "compare", "cmpre" to "compare",
        "muqabla" to "compare", "muqable" to "compare", "mukable" to "compare", "mukabla" to "compare",
        "mowazna" to "compare", "muwazna" to "compare",
        "farq" to "difference", "fark" to "difference", "frq" to "difference", "diff" to "difference",
        "diference" to "difference", "differnce" to "difference",
        // Highest / breakdown / details
        "zyada" to "highest", "ziada" to "highest", "zyda" to "highest", "zyadah" to "highest",
        "ziyada" to "highest", "sbse" to "sabse", "sbsy" to "sabse",
        "detal" to "detail", "detial" to "detail", "detaill" to "detail", "dtail" to "detail",
        "detais" to "details", "detials" to "details", "tafseel" to "detail", "tafsil" to "detail",
        "samjhao" to "explain", "smjhao" to "explain", "samjao" to "explain", "explian" to "explain",
        "btao" to "batao", "btaao" to "batao", "bta" to "batao", "dikhao" to "show", "dikha" to "show",
        "dekhao" to "show", "cheez" to "category", "chiz" to "category", "catgry" to "category",
        "catogory" to "category", "catagory" to "category", "categry" to "category",
        // Budget
        "budgt" to "budget", "bujet" to "budget", "budjet" to "budget", "buget" to "budget",
        "badget" to "budget", "limt" to "limit",
        // Accounts
        "acount" to "account", "accnt" to "account", "acc" to "account", "acct" to "account",
        "accts" to "accounts", "accunts" to "accounts", "acounts" to "accounts",
        "jc" to "jazzcash", "jazz" to "jazzcash", "ep" to "easypaisa", "easy" to "easypaisa",
        "kash" to "cash", "naqad" to "cash", "naqd" to "cash",
        // Business
        "custmer" to "customer", "costumer" to "customer", "custmr" to "customer", "customr" to "customer",
        "customers" to "customer", "custmers" to "customer", "costumers" to "customer",
        "suplier" to "supplier", "supplir" to "supplier", "suppler" to "supplier", "suplir" to "supplier",
        "suppliers" to "supplier", "supliers" to "supplier", "vendor" to "supplier", "vendors" to "supplier",
        "purchse" to "purchase", "purchas" to "purchase", "puchase" to "purchase", "khareedari" to "purchase",
        "kharidari" to "purchase", "kharid" to "purchase", "purchasing" to "purchase", "purchases" to "purchase",
        "sels" to "sales", "sall" to "sale", "saless" to "sales", "farokht" to "sales", "bikri" to "sales",
        "receit" to "receipt", "recipt" to "receipt", "reciept" to "receipt", "raseed" to "receipt",
        "rasid" to "receipt", "receipts" to "receipt", "recipts" to "receipt", "attched" to "attached",
        "repot" to "report", "reprt" to "report", "reprot" to "report", "reports" to "report",
        "busines" to "business", "bussiness" to "business", "biz" to "business", "karobar" to "business",
        "hisab" to "summary", "hisaab" to "summary",
        // Loans / family
        "udhar" to "loan", "udhaar" to "loan", "qarz" to "loan", "karza" to "loan",
        "famly" to "family", "khandan" to "family", "membr" to "member", "members" to "member",
        // Transactions
        "trnsaction" to "transaction", "transacton" to "transaction", "trnsactions" to "transactions",
        "txns" to "transactions", "txn" to "transaction", "entries" to "transactions", "records" to "transactions",
        "histroy" to "history", "histry" to "history",
    )

    private val fuzzyTargetWords = listOf(
        "income", "expense", "balance", "remaining", "compare", "difference",
        "budget", "category", "account", "customer", "supplier", "purchase",
        "sales", "receipt", "report", "business", "transaction", "transactions",
        "detail", "explain", "highest", "summary", "month", "week", "yesterday",
        "today", "salary", "grocery", "shopping", "transport", "electricity",
        "medical", "education", "family", "member",
    )

    private val romanUrduMarkers = setOf(
        "aj", "aaj", "mera", "meri", "mere", "mujhe", "mujh", "hum", "hamara", "humara",
        "kitni", "kitna", "kitne", "ktni", "ktna", "ktne", "kharch", "kharcha", "kharche",
        "khrch", "khrcha", "paisa", "paise", "paisay", "pesay", "pichle", "pichlay", "pichla",
        "batao", "btao", "bta", "samjhao", "smjhao", "muqable", "muqabla", "mukable",
        "farq", "fark", "zyada", "ziada", "zyda", "kahan", "kaha", "dono", "uski", "uska",
        "uske", "hain", "hai", "hua", "hui", "hue", "baqi", "baki", "lene", "deni", "dene",
        "aya", "aaya", "gaya", "gaye", "abhi", "cheez", "hisab", "hisaab", "aur", "is",
        "mein", "me", "se", "ka", "ki", "ke", "ko", "par", "pe", "karo", "karen", "karni",
        "chahta", "chahti", "puri", "poori", "sari", "saari", "tafseel", "sabse", "sbse",
        "jama", "aamdani", "amdani", "aamdni", "kamai", "udhar", "qarz", "karobar",
    )

    private val incomeKeywords = listOf(
        "جمع", "آمدنی", "آمدن", "وصولی", "وصول", "ملے", "ملی", "آئے", "آئی", "کمائی",
        "income", "received", "receive", "credit", "credited", "earned", "earn", "inflow",
        "deposit", "salary", "aya", "aaya", "aaye", "mile", "mili", "milne",
    )

    private val expenseKeywords = listOf(
        "مائنس", "خرچ", "خرچہ", "اخراجات", "ادائیگی", "نکالے", "نکالا", "گئے", "گیا", "دیے", "دیئے", "دیا",
        "expense", "expenses", "spent", "spend", "spending", "debit", "debited", "paid", "pay",
        "outflow", "cost", "minus", "nikale", "gaye", "diye", "diya",
    )

    private val balanceKeywords = listOf(
        "باقی", "بچا", "بچی", "بچے", "موجود", "بیلنس", "پاس", "اکاؤنٹ میں", "رقم ہے",
        "balance", "remaining", "left", "available", "net worth", "paise hain", "amount hai",
        "kitne paise", "kitni raqam", "raqam",
    )

    private val allAccountsKeywords = listOf(
        "کس اکاؤنٹ", "ہر اکاؤنٹ", "تمام اکاؤنٹ", "سب اکاؤنٹ", "اکاؤنٹس",
        "which account", "each account", "every account", "all accounts", "per account", "kis account",
        "accounts mein", "accounts ka",
    )

    private val compareKeywords = listOf(
        "مقابلے", "مقابلہ", "موازنہ", "تبدیلی", "زیادہ یا کم",
        "compare", "comparison", "versus", " vs ", "compared to",
    )

    private val differenceKeywords = listOf(
        "فرق", "difference", "dono ka", "both", "net cash flow", "bachat kitni", "kitna bacha", "farq hai",
    )

    private val detailKeywords = listOf(
        "تفصیل", "مکمل", "پوری", "ساری", "سمجھاؤ", "کیوں", "کس طرح",
        "detail", "details", "detailed", "complete", "full", "breakdown", "explain",
        "puri", "poori", "sari", "saari", "aur detail", "more detail", "elaborate",
        "individual", "dates", "list",
    )

    private val highestKeywords = listOf(
        "سب سے زیادہ", "زیادہ کس", "زیادہ کہاں", "سب سے بڑا",
        "highest", "sabse", "sab se", "top expense", "top category", "most spent",
        "biggest", "largest", "zyada kis", "zyada kahan", "where did i spend",
        "where most", "max expense", "maximum",
    )

    private val budgetKeywords = listOf(
        "بجٹ", "budget", "monthly limit", "spending limit",
    )

    private val insightKeywords = listOf(
        "forecast", "prediction", "predict", "trend", "trends", "spike", "spikes",
        "anomaly", "anomalies", "unusual", "burn rate", "insight", "insights",
        "analysis", "mahine ke end", "month end", "agle month", "next month",
        "average daily", "daily average", "roz ka", "rozana", "projection", "tips",
        "رجحان", "تخمینہ", "تجزیہ",
    )

    private val goalKeywords = listOf(
        "goal", "goals", "savings goal", "saving goal", "target", "bachat target",
        "kab save", "kab tak save", "kab tak jama", "when can i save", "save honge",
        "save hoga", "save kar sakta", "save kar sakti", "savings plan", "emergency fund",
        "ہدف", "بچت کا ہدف",
    )

    private val billKeywords = listOf(
        "bill", "bills", "upcoming bill", "due bill", "overdue", "pending bill",
        "unpaid bill", "due date", "bills status", "upcoming payment", "upcoming payments",
        "بل", "واجب الادا",
    )

    private val receivableKeywords = listOf(
        "واپس ملنے", "ملنا ہے", "لینا ہے", "لینے ہیں", "قرض دیا", "کس سے",
        "owes me", "owe me", "receivable", "receivables", "lent", "wapas milne",
        "lene hain", "lene hai", "to receive", "kis se", "leney",
    )

    private val payableKeywords = listOf(
        "دینا ہے", "دینے ہیں", "واپس کرنے", "قرض لیا", "کس کو دینے",
        "i owe", "payable", "payables", "borrowed", "dene hain", "deni baqi",
        "deni hai", "wapas karne", "to pay", "kis ko dene", "dena hai",
    )

    private val customerKeywords = listOf("کسٹمر", "گاہک", "customer")
    private val supplierKeywords = listOf("سپلائر", "وینڈر", "supplier")
    private val salesKeywords = listOf("فروخت", "سیل", "سیلز", "sale", "sales")
    private val purchaseKeywords = listOf("خریداری", "خرید", "purchase")
    private val receiptKeywords = listOf("رسید", "receipt", "attached")
    private val familyKeywords = listOf("فیملی", "خاندان", "ممبر", "family", "member")
    private val reportKeywords = listOf("رپورٹ", "report", "summary")
    private val txHistoryKeywords = listOf("ٹرانزیکشن", "انٹری", "تاریخچہ", "transaction", "transactions", "history", "ledger")

    private val reasonStopWords = setOf(
        // English grammar & filler
        "the", "and", "for", "with", "that", "this", "from", "into", "about", "what", "when",
        "where", "which", "who", "how", "much", "many", "did", "does", "done", "was", "were",
        "are", "have", "has", "had", "been", "being", "will", "would", "can", "could", "should",
        "may", "might", "show", "give", "tell", "list", "find", "check", "view", "see", "get",
        "all", "any", "some", "more", "most", "less", "total", "sum", "count", "average", "avg",
        "detail", "details", "detailed", "complete", "full", "breakdown", "explain", "summary",
        "report", "compare", "comparison", "versus", "difference", "diff", "only", "also", "please",
        "spent", "spend", "spending", "paid", "pay", "payment", "received", "receive", "earned",
        "earn", "cost", "money", "amount", "price", "value", "total", "net", "gross", "status",
        // Time & dates
        "today", "aaj", "aj", "yesterday", "tomorrow", "kal", "parso", "week", "weeks", "weekly",
        "month", "months", "monthly", "year", "years", "yearly", "day", "days", "daily", "date",
        "dates", "time", "last", "previous", "prev", "current", "next", "pichle", "pichla",
        "pichli", "pichlay", "guzishta", "abhi", "filhal", "is", "iss", "us", "in", "on", "at",
        "jan", "january", "feb", "february", "mar", "march", "apr", "april", "june", "jun",
        "july", "jul", "aug", "august", "sep", "sept", "september", "oct", "october", "nov",
        "november", "dec", "december", "mahina", "mahine", "mahinay", "hafta", "hafte", "saal",
        // Roman Urdu grammar & financial terms
        "mera", "meri", "mere", "mujhe", "mujh", "hum", "hamara", "humara", "aap", "aapka",
        "aapki", "aapke", "kitna", "kitni", "kitne", "ktni", "ktna", "ktne", "batao", "btao",
        "bta", "dikhao", "dikha", "samjhao", "karo", "karen", "karni", "karna", "kiya", "kiye",
        "hua", "hui", "hue", "hain", "hai", "tha", "thi", "the", "hoga", "hogi", "honge",
        "mein", "me", "se", "ka", "ki", "ke", "ko", "pe", "par", "tak", "aur", "ya", "or",
        "nahi", "nhi", "bhi", "sab", "sabse", "zyada", "ziada", "kam", "barabar", "dono",
        "wala", "wali", "wale", "cheez", "chiz", "type", "item", "items", "reason", "note",
        "notes", "under", "andar", "ke", "kiya", "gaya", "gaye", "gayi", "aya", "aaya", "aaye",
        "raha", "rahi", "rahe", "paisa", "paise", "paisay", "rupay", "rupees", "pkr", "rs",
        "usd", "sar", "aed", "eur", "gbp", "raqam", "hisab", "hisaab", "kharch", "kharcha",
        "kharche", "expense", "expenses", "income", "aamdani", "amdani", "kamai", "salary",
        "balance", "remaining", "left", "baqi", "baki", "bacha", "bachi", "bache", "bachat",
        "account", "accounts", "cash", "bank", "jazzcash", "easypaisa", "budget", "limit",
        "category", "categories", "transaction", "transactions", "entry", "entries", "record",
        "records", "history", "ledger", "old", "new", "atm", "withdraw", "transfer", "loan",
        "loans", "udhar", "qarz", "family", "member", "members", "customer", "customers",
        "supplier", "suppliers", "sale", "sales", "purchase", "purchases", "receipt", "receipts",
        "business", "karobar", "goal", "goals", "bill", "bills", "due", "overdue", "pending",
        "unpaid", "trend", "forecast", "spike", "insight", "insights", "analysis",
        // Urdu script stop words
        "میں", "سے", "کو", "کی", "کا", "کے", "پر", "پہ", "اور", "یا", "آج", "کل", "اس", "یہ",
        "وہ", "کتنا", "کتنی", "کتنے", "بتائیں", "بتاؤ", "دکھائیں", "خرچ", "آمدنی", "جمع", "مائنس",
        "پیسے", "رقم", "بیلنس", "مہینے", "ہفتے", "سال", "پچھلے", "کل", "حساب", "تفصیل", "مکمل",
        "مقابلہ", "موازنہ", "فرق", "کیٹگری", "اکاؤنٹ", "بجٹ", "رپورٹ", "ہوا", "ہوئی", "ہوئے",
    )

    private val personStopWords = setOf(
        "me", "my", "to", "from", "of", "in", "on", "at", "by", "is", "are", "the", "a", "an",
        "cash", "bank", "account", "accounts", "other", "income", "expense", "expenses", "balance",
        "total", "today", "aaj", "month", "week", "year", "money", "paise", "last", "this", "pichle",
        "yesterday", "tomorrow", "spent", "paid", "received", "remaining", "budget", "detail",
        "explain", "compare", "difference", "category", "customer", "supplier", "sales", "purchase",
        "receipt", "report", "business", "family", "member", "all", "sab", "kitna", "kitni", "kitne",
        "meri", "mera", "mere", "mein", "batao", "karo", "hain", "hai", "hua", "hui", "hue",
        "جمع", "خرچ", "کل", "آج", "اس", "میں", "سے", "کو", "کی", "کا", "کے", "کتنی", "کتنا", "کتنے", "پیسے",
        "رقم", "بیلنس", "مہینے", "ہفتے", "سال", "اکاؤنٹ", "باقی", "آمدنی",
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

    fun detectLanguage(rawQuery: String, isUrduApp: Boolean): AssistantLanguage {
        val hasUrduScript = rawQuery.any { it in '\u0600'..'\u06FF' }
        if (hasUrduScript) return AssistantLanguage.URDU_SCRIPT
        val tokens = rawQuery.lowercase(Locale.ENGLISH)
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() }
        val romanHits = tokens.count { it in romanUrduMarkers }
        // Even a single clear Roman Urdu marker means user prefers Roman English/Urdu!
        if (romanHits >= 1) return AssistantLanguage.ROMAN_URDU
        // Default to Roman English / English based on user prompt requirement
        return if (isUrduApp) AssistantLanguage.ROMAN_URDU else AssistantLanguage.ENGLISH
    }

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
                '؟', '?', '!', '۔', ',', '،', ';', ':', '.', '(', ')', '"' -> sb.append(' ')
                else -> sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString().replace(Regex("""\s+"""), " ").trim()
    }

    /**
     * Normalizes typos & common Roman Urdu/English variants while keeping Urdu script intact.
     */
    fun normalizeWithTypoCorrection(raw: String): String {
        val base = normalize(raw)
        if (base.isBlank()) return ""
        val tokens = base.split(" ")
        val corrected = tokens.map { tok ->
            if (tok.any { it in '\u0600'..'\u06FF' } || tok.any { it.isDigit() }) {
                tok
            } else {
                typoNormalization[tok] ?: fuzzyMatchToken(tok) ?: tok
            }
        }
        return corrected.joinToString(" ")
    }

    private fun fuzzyMatchToken(token: String): String? {
        if (token.length < 4 || token in personStopWords) return null
        if (token in fuzzyTargetWords) return token
        var bestWord: String? = null
        var bestDist = Int.MAX_VALUE
        for (target in fuzzyTargetWords) {
            if (abs(target.length - token.length) > 2) continue
            val maxAllowed = if (target.length >= 7) 2 else 1
            val dist = levenshtein(token, target)
            if (dist <= maxAllowed && dist < bestDist) {
                bestDist = dist
                bestWord = target
            }
        }
        return bestWord
    }

    private fun levenshtein(a: String, b: String): Int {
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    curr[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost
                )
            }
            for (j in prev.indices) prev[j] = curr[j]
        }
        return prev[b.length]
    }

    fun parse(
        rawQuery: String,
        snapshot: AssistantLedgerSnapshot,
        isUrduPreferred: Boolean,
        context: AssistantConversationContext = AssistantConversationContext(),
        activeProfile: AssistantProfileType = AssistantProfileType.PERSONAL,
    ): ParsedAssistantQuery {
        val baseQ = normalize(rawQuery)
        if (baseQ.isBlank()) return ParsedAssistantQuery.Unknown(rawQuery)
        val q = normalizeWithTypoCorrection(rawQuery)
        val padded = " $q "
        val now = snapshot.nowMillis

        // 1. Disambiguate ambiguous Urdu script "کل" (yesterday/tomorrow vs total)
        val hasKal = Regex("""(?<!\S)کل(?!\S)""").containsMatchIn(baseQ)
        val hasExplicitYesterday = baseQ.contains("گزشتہ کل") || baseQ.contains("پچھلے کل") || q.contains("yesterday")
        val hasExplicitTomorrow = baseQ.contains("آنے والا کل") || baseQ.contains("آنے والے کل") || q.contains("tomorrow")
        val hasOtherPeriodWord = baseQ.contains("مہین") || baseQ.contains("ماہ") || baseQ.contains("ہفت") ||
            baseQ.contains("سال") || baseQ.contains("آج") || q.contains("today") || q.contains("aaj") ||
            q.contains("month") || q.contains("week") || q.contains("year") || baseQ.contains("تاریخ")

        val kalLooksLikeTotal = baseQ.contains("میری کل") || baseQ.contains("میرا کل") || baseQ.contains("مجموعی کل") ||
            baseQ.contains("کل کتنی") || baseQ.contains("کل کتنے") || baseQ.contains("کل جمع") ||
            baseQ.contains("کل مائنس") || baseQ.contains("کل اخراجات") || baseQ.contains("کل آمدنی") ||
            baseQ.contains("کل بیلنس") || baseQ.contains("کل رقم") || hasOtherPeriodWord

        val hasPastContext = baseQ.contains("ہوئی") || baseQ.contains("ہوا") || baseQ.contains("ہوئے") ||
            baseQ.contains("گئے") || baseQ.contains("آئے") || baseQ.contains("تھا") || baseQ.contains("تھے") ||
            baseQ.contains("کئے") || baseQ.contains("کیا") || baseQ.contains("ملے") || baseQ.contains("دیے")
        val hasFutureContext = baseQ.contains("آنے والا") || baseQ.contains("ہوگا") || baseQ.contains("ہوگی") ||
            baseQ.contains("ہوں گے") || baseQ.contains("دینا ہوگا") || baseQ.contains("کرنا ہے") || q.contains("tomorrow")

        if (hasKal && !kalLooksLikeTotal && !hasExplicitYesterday && !hasExplicitTomorrow && !hasPastContext && !hasFutureContext) {
            return ParsedAssistantQuery.ClarificationNeeded(
                promptEn = "Did you mean yesterday, tomorrow, or the overall total?",
                promptUr = "آپ کا مطلب گزشتہ کل ہے، آنے والا کل، یا مجموعی (Total) حساب؟",
                promptRoman = "Kya aapka matlab kal (yesterday) hai ya overall total hisab?",
                optionsEn = listOf("Yesterday summary", "Overall total"),
                optionsUr = listOf("گزشتہ کل کا حساب", "مجموعی کل حساب"),
                optionsRoman = listOf("Yesterday summary", "Overall total"),
            )
        }

        // 2. Signals
        val hasIncome = containsAny(q, incomeKeywords)
        val hasExpense = containsAny(q, expenseKeywords)
        val hasBalance = containsAny(q, balanceKeywords)
        val hasCompare = containsAny(padded, compareKeywords)
        val hasDifference = containsAny(q, differenceKeywords)
        val wantsDetail = containsAny(q, detailKeywords)
        val wantsHighest = containsAny(q, highestKeywords) ||
            (q.contains("highest") && (q.contains("category") || q.contains("expense") || q.contains("kis") || q.contains("kahan")))
        val wantsBudget = containsAny(q, budgetKeywords)
        val wantsInsights = containsAny(q, insightKeywords)
        val wantsGoals = containsAny(q, goalKeywords)
        val wantsBills = containsAny(q, billKeywords)
        val wantsSales = containsAny(q, salesKeywords)
        val wantsPurchases = containsAny(q, purchaseKeywords)
        val wantsReceipts = containsAny(q, receiptKeywords)
        val wantsCustomers = containsAny(q, customerKeywords)
        val wantsSuppliers = containsAny(q, supplierKeywords)
        val wantsFamily = containsAny(q, familyKeywords)
        val wantsReport = containsAny(q, reportKeywords)
        val wantsTxHistory = containsAny(q, txHistoryKeywords)
        val isPronounRef = q.contains("uski") || q.contains("uska") || q.contains("uske") ||
            q.contains("us category") || q.contains("that category") || q.contains("this category") ||
            q.contains("this report") || q.contains("is report") || q.contains("iski") || q.contains("iska") ||
            q.contains("it") || q.contains("same") || q.contains("ye ") || q.contains("wo ") ||
            baseQ.contains("اس کی") || baseQ.contains("اس کا") || baseQ.contains("اس رپورٹ")
        val isShortFollowUp = q.startsWith("aur ") || q.startsWith("and ") || q.startsWith("or ") ||
            q.startsWith("ab ") || q.startsWith("phir ") || q.split(" ").size <= 5

        val focus = when {
            hasIncome && !hasExpense -> AssistantQueryFocus.INCOME
            hasExpense && !hasIncome -> AssistantQueryFocus.EXPENSE
            hasBalance && !hasIncome && !hasExpense -> AssistantQueryFocus.BALANCE
            else -> AssistantQueryFocus.ALL
        }

        val explicitRange = extractDateRange(
            q = q,
            baseQ = baseQ,
            nowMillis = now,
            explicitYesterday = hasExplicitYesterday,
            explicitTomorrow = hasExplicitTomorrow,
            contextualKal = hasKal && !kalLooksLikeTotal,
            hasFutureContext = hasFutureContext,
        )

        // 3. FOLLOW-UP: "Aur detail se samjhao." / "Is report ko aur detail se samjhao."
        if (wantsDetail && context.lastIntentKey != null && isPronounRef &&
            !hasCompare && explicitRange == null && !wantsSales && !wantsPurchases && !wantsCustomers && !wantsSuppliers
        ) {
            if (context.lastIntentKey == "keyword_summary" && context.lastKeywords.isNotEmpty()) {
                return ParsedAssistantQuery.KeywordSummary(
                    keywords = context.lastKeywords,
                    displayLabel = context.lastKeywordLabel ?: context.lastKeywords.joinToString(" / "),
                    range = context.lastRange,
                    focus = context.lastFocus,
                    detailed = true,
                )
            }
            // If user specifically asks for category detail after a top-category/category answer:
            val catId = if (q.contains("category") || q.contains("uski") || q.contains("uske") || q.contains("transactions")) {
                context.lastTopCategoryId ?: context.lastCategoryId
            } else {
                null
            }
            if (catId != null && (q.contains("category") || q.contains("uski") || q.contains("transactions") || context.lastIntentKey == "top_expense" || context.lastIntentKey == "category_summary")) {
                return ParsedAssistantQuery.CategorySummary(
                    categoryId = catId,
                    categoryName = context.lastTopCategoryName ?: context.lastCategoryName ?: "Category",
                    range = context.lastRange,
                    detailed = true,
                )
            }
            return ParsedAssistantQuery.FollowUpDetailExpand(rawQuery)
        }

        // Also handle bare "Aur detail se samjhao" / "Explain more" / "More detail"
        if (wantsDetail && context.lastIntentKey != null && !hasIncome && !hasExpense && !hasBalance &&
            !hasCompare && !wantsHighest && !wantsBudget && explicitRange == null &&
            !wantsSales && !wantsPurchases && !wantsCustomers && !wantsSuppliers && isShortFollowUp
        ) {
            if (context.lastIntentKey == "keyword_summary" && context.lastKeywords.isNotEmpty()) {
                return ParsedAssistantQuery.KeywordSummary(
                    keywords = context.lastKeywords,
                    displayLabel = context.lastKeywordLabel ?: context.lastKeywords.joinToString(" / "),
                    range = context.lastRange,
                    focus = context.lastFocus,
                    detailed = true,
                )
            }
            val targetTopOrLastCatId = context.lastTopCategoryId ?: context.lastCategoryId
            if (context.lastIntentKey == "top_expense" && targetTopOrLastCatId != null) {
                return ParsedAssistantQuery.CategorySummary(
                    categoryId = targetTopOrLastCatId,
                    categoryName = context.lastTopCategoryName ?: context.lastCategoryName ?: "Category",
                    range = context.lastRange,
                    detailed = true,
                )
            }
            return ParsedAssistantQuery.FollowUpDetailExpand(rawQuery)
        }

        // 4. FOLLOW-UP: "Dono ka difference batao" / "Difference?" / "Farq?"
        if (hasDifference && !hasCompare && context.lastIntentKey != null &&
            !wantsSales && !wantsPurchases && !wantsCustomers && !wantsSuppliers
        ) {
            return ParsedAssistantQuery.FollowUpDifference(range = explicitRange ?: context.lastRange)
        }

        // 5. Period comparison ("Pichle month ke muqable mein is month kitna farq hai?", "Ab pichle month se compare karo")
        if (hasCompare || (hasDifference && (q.contains("last month") || q.contains("pichle month") || q.contains("pichle")))) {
            val isYear = q.contains("year") || baseQ.contains("سال")
            val isWeek = q.contains("week") || baseQ.contains("ہفت")
            val (cur, prev) = when {
                isYear -> yearRange(now, 0) to yearRange(now, -1)
                isWeek -> weekRange(now, 0) to weekRange(now, -1)
                else -> monthRange(now, 0) to monthRange(now, -1)
            }
            val effectiveFocus = when {
                focus != AssistantQueryFocus.ALL -> focus
                context.lastFocus == AssistantQueryFocus.INCOME -> AssistantQueryFocus.INCOME
                context.lastFocus == AssistantQueryFocus.EXPENSE -> AssistantQueryFocus.EXPENSE
                wantsSales -> AssistantQueryFocus.INCOME
                else -> AssistantQueryFocus.EXPENSE
            }
            return ParsedAssistantQuery.PeriodComparison(
                currentRange = cur,
                previousRange = prev,
                focus = effectiveFocus,
                detailed = wantsDetail,
            )
        }

        // 6. Highest / Top Expense Category ("Sab se zyada kis cheez par hua?", "Mere expenses zyada kahan hue hain?")
        if (wantsHighest && (hasExpense || !hasIncome)) {
            val range = explicitRange ?: context.lastRange ?: monthRange(now, 0)
            if (activeProfile == AssistantProfileType.BUSINESS && snapshot.businessSnapshot != null) {
                return ParsedAssistantQuery.BusinessCategoryBreakdown(
                    range = range,
                    focus = AssistantQueryFocus.EXPENSE,
                    detailed = true,
                )
            }
            return ParsedAssistantQuery.TopExpenseCategory(range = range, focus = AssistantQueryFocus.EXPENSE)
        }

        // 7. Follow-up category transactions ("Us category ki complete transaction detail batao", "Uski detail batao")
        val pronounCatId = context.lastTopCategoryId ?: context.lastCategoryId
        if (isPronounRef && (q.contains("category") || wantsTxHistory || wantsDetail) &&
            pronounCatId != null &&
            activeProfile == AssistantProfileType.PERSONAL
        ) {
            return ParsedAssistantQuery.CategorySummary(
                categoryId = pronounCatId,
                categoryName = context.lastTopCategoryName ?: context.lastCategoryName ?: "Category",
                range = explicitRange ?: context.lastRange,
                detailed = true,
            )
        }

        // 7b. ACTIONABLE COMMANDS (Personal Finance only — ALWAYS returns a Confirm/Cancel preview card!)
        if (activeProfile == AssistantProfileType.PERSONAL) {
            parseActionCommand(rawQuery, baseQ, q, snapshot, hasIncome, hasExpense)?.let { return it }
        }

        // 8. BUSINESS MODULE INTENTS (strictly isolated to Business profile!)
        if (activeProfile == AssistantProfileType.BUSINESS && snapshot.businessSnapshot != null) {
            val biz = snapshot.businessSnapshot
            if (wantsCustomers || (containsAny(q, receivableKeywords) && !wantsSuppliers)) {
                val matchedCustomer = biz.customers.firstOrNull { c ->
                    val norm = normalize(c.name)
                    norm.length >= 2 && containsWord(baseQ, norm)
                }?.name
                return ParsedAssistantQuery.BusinessCustomerDues(
                    customerName = matchedCustomer,
                    detailed = true,
                )
            }
            if (wantsSuppliers || (containsAny(q, payableKeywords) && !wantsCustomers)) {
                val matchedSupplier = biz.suppliers.firstOrNull { s ->
                    val norm = normalize(s.name)
                    norm.length >= 2 && containsWord(baseQ, norm)
                }?.name
                return ParsedAssistantQuery.BusinessSupplierPayables(
                    supplierName = matchedSupplier,
                    detailed = true,
                )
            }
            if (wantsPurchases || wantsReceipts) {
                return ParsedAssistantQuery.BusinessPurchasesSummary(
                    range = explicitRange ?: context.lastRange,
                    withReceiptsOnly = wantsReceipts,
                    detailed = wantsDetail || wantsReceipts,
                )
            }
            if (wantsSales && !hasExpense) {
                return ParsedAssistantQuery.BusinessSalesSummary(
                    range = explicitRange ?: context.lastRange,
                    detailed = wantsDetail,
                )
            }
            val accountTypes = detectAccountTypeGroup(q, baseQ)
            if (containsAny(q, allAccountsKeywords) || accountTypes.isNotEmpty() || (hasBalance && !wantsReport)) {
                val matchedBizAcc = biz.accounts.firstOrNull { !it.isArchived && q.contains(normalize(it.name)) }
                if (matchedBizAcc != null && accountTypes.isEmpty()) {
                    return ParsedAssistantQuery.AccountBalance(accountId = matchedBizAcc.id)
                }
                return ParsedAssistantQuery.AccountBalance(accountId = null, accountTypes = accountTypes)
            }
            val matchedBizCat = biz.categories.sortedByDescending { it.name.length }.firstOrNull { cat ->
                val en = normalize(cat.name)
                en.length >= 3 && en != "other" && containsWord(q, en)
            }
            if (matchedBizCat != null) {
                val bizKeywords = findMatchingBusinessKeywords(baseQ, q, biz)
                if (bizKeywords != null) {
                    return ParsedAssistantQuery.KeywordSummary(
                        keywords = bizKeywords.first,
                        displayLabel = bizKeywords.second,
                        range = explicitRange,
                        focus = focus,
                        detailed = wantsDetail || wantsTxHistory,
                    )
                }
                return ParsedAssistantQuery.BusinessCategoryBreakdown(
                    range = explicitRange ?: context.lastRange,
                    focus = if (matchedBizCat.type.name == "INCOME") AssistantQueryFocus.INCOME else AssistantQueryFocus.EXPENSE,
                    categoryId = matchedBizCat.id,
                    categoryName = matchedBizCat.name,
                    detailed = true,
                )
            }
            val bizKeywords = findMatchingBusinessKeywords(baseQ, q, biz)
            if (bizKeywords != null && !wantsReport) {
                return ParsedAssistantQuery.KeywordSummary(
                    keywords = bizKeywords.first,
                    displayLabel = bizKeywords.second,
                    range = explicitRange,
                    focus = focus,
                    detailed = wantsDetail || wantsTxHistory,
                )
            }
            if (wantsSales || wantsReport || hasIncome || hasExpense || explicitRange != null) {
                return ParsedAssistantQuery.BusinessReport(
                    range = explicitRange ?: if (hasIncome || hasExpense) context.lastRange ?: monthRange(now, 0) else monthRange(now, 0),
                    focus = focus,
                    detailed = wantsDetail || (hasExpense && !hasIncome),
                )
            }
        }

        // 8b. OPEN-ENDED ADVISORY / STRATEGY QUESTIONS (best handled by Gemini AI in hybrid mode!)
        if (isOpenEndedAdvisorQuestion(baseQ, q)) {
            return ParsedAssistantQuery.OpenEndedAdvisor(rawQuery)
        }

        // 8c. DEEP MULTI-FILTER QUERY ("pichle 3 mahine mein sirf Cash account se Food aur Fuel ka total")
        val deepFilter = parseDeepFilterQuery(baseQ, q, snapshot, explicitRange, focus, hasBalance)
        if (deepFilter != null) {
            return deepFilter
        }

        // 9. Personal Budget query ("Meri monthly budget ki remaining amount kitni hai?")
        if (wantsBudget) {
            val matchedCat = findMatchingCategory(q, baseQ, snapshot)
            return ParsedAssistantQuery.BudgetSummary(categoryId = matchedCat?.id, detailed = true)
        }

        // 9b. Financial Insights / Forecast / Spending Spikes
        if (wantsInsights) {
            return ParsedAssistantQuery.FinancialInsights(range = explicitRange ?: monthRange(now, 0))
        }

        // 9c. Savings Goals & Upcoming Bills (and "50k kab save honge?")
        val asksUpcomingOrDueBill = q.contains("upcoming") || q.contains("due") || q.contains("overdue") ||
            q.contains("pending") || q.contains("unpaid") || q.contains("bills") || baseQ.contains("واجب")
        val hasNamedBillCategory = wantsBills && !wantsGoals && findMatchingCategory(q, baseQ, snapshot) != null
        if (wantsGoals || (wantsBills && (asksUpcomingOrDueBill || !hasNamedBillCategory))) {
            val targetMinor = extractTargetAmountMinor(baseQ)
            return ParsedAssistantQuery.GoalsAndBillsSummary(
                focusBillsOnly = wantsBills && !wantsGoals,
                focusGoalsOnly = wantsGoals && !wantsBills,
                targetAmountMinor = targetMinor,
            )
        }

        // 10. Multi-account group or all accounts ("Mere cash aur bank account mein kitne paise hain?")
        val requestedAccountTypes = detectAccountTypeGroup(q, baseQ)
        if (requestedAccountTypes.size >= 2 || (requestedAccountTypes.isNotEmpty() && (hasBalance || !hasIncome && !hasExpense))) {
            if (requestedAccountTypes.size == 1 && !containsAny(q, allAccountsKeywords)) {
                val singleAcc = snapshot.accounts.firstOrNull {
                    !it.isArchived && it.type == requestedAccountTypes.first()
                }
                val countOfType = snapshot.accounts.count { !it.isArchived && it.type == requestedAccountTypes.first() }
                if (singleAcc != null && countOfType == 1) {
                    return ParsedAssistantQuery.AccountBalance(accountId = singleAcc.id)
                }
            }
            return ParsedAssistantQuery.AccountBalance(accountId = null, accountTypes = requestedAccountTypes)
        }
        if (containsAny(q, allAccountsKeywords)) {
            return ParsedAssistantQuery.AccountBalance(accountId = null)
        }

        // 11. Specific account balance OR account transactions
        val matchedAccount = findMatchingAccount(q, baseQ, snapshot)
        if (matchedAccount != null) {
            if (wantsTxHistory || (wantsDetail && !hasBalance)) {
                return ParsedAssistantQuery.AccountTransactions(accountId = matchedAccount.id, range = explicitRange)
            }
            if (hasBalance || (!hasIncome && !hasExpense && explicitRange == null)) {
                return ParsedAssistantQuery.AccountBalance(accountId = matchedAccount.id)
            }
        }

        // 12. Business keywords asked while inside Personal Finance -> still check politely via Personal/Business hint
        if (activeProfile == AssistantProfileType.PERSONAL && (wantsCustomers || wantsSuppliers || wantsSales || wantsPurchases)) {
            if (wantsCustomers || wantsSuppliers) {
                return ParsedAssistantQuery.ReceivablesPayables(
                    receivablesOnly = if (wantsCustomers && !wantsSuppliers) true else if (wantsSuppliers && !wantsCustomers) false else null
                )
            }
        }

        // 13. Receivables / payables / person ledger
        val wantsReceivables = containsAny(q, receivableKeywords)
        val wantsPayables = containsAny(q, payableKeywords)
        val matchedPerson = findMatchingPerson(q, baseQ, snapshot)
        if (matchedPerson != null) {
            return ParsedAssistantQuery.PersonLedger(
                personName = matchedPerson.first,
                memberId = matchedPerson.second,
                focus = focus,
                range = explicitRange,
            )
        }
        if (wantsFamily) {
            return ParsedAssistantQuery.FamilyMembersOverview(range = explicitRange ?: monthRange(now, 0))
        }
        if (wantsReceivables || wantsPayables) {
            val recOnly = when {
                wantsReceivables && !wantsPayables -> true
                wantsPayables && !wantsReceivables -> false
                else -> null
            }
            return ParsedAssistantQuery.ReceivablesPayables(receivablesOnly = recOnly)
        }

        // 14. Specific Category OR Reason/Note Keyword Sub-Type query
        val matchedCategory = findMatchingCategory(q, baseQ, snapshot)
        val matchedKeywords = findMatchingTransactionKeywords(baseQ, q, snapshot)
        // Prefer specific reason/note keyword sub-type when user explicitly names one
        // (e.g. "Is month chai pe kitna kharch hua?" or "Food mein biryani kitni hui?")
        if (matchedKeywords != null) {
            return ParsedAssistantQuery.KeywordSummary(
                keywords = matchedKeywords.first,
                displayLabel = matchedKeywords.second,
                range = explicitRange,
                focus = focus,
                detailed = wantsDetail || wantsTxHistory,
            )
        }
        if (matchedCategory != null) {
            return ParsedAssistantQuery.CategorySummary(
                categoryId = matchedCategory.id,
                categoryName = if (isUrduPreferred && matchedCategory.nameUrdu.isNotBlank() && q.any { it in '\u0600'..'\u06FF' }) {
                    matchedCategory.nameUrdu
                } else {
                    matchedCategory.name
                },
                range = explicitRange ?: context.lastRange,
                detailed = wantsDetail || wantsTxHistory,
            )
        }

        // 15. Detailed Expense Breakdown ("Mujhe detail se batao ke mera paisa kahan kharch hua", "Mere is month ke expenses ki complete detail batao")
        if ((wantsDetail || q.contains("kahan") || q.contains("where")) && hasExpense) {
            val range = explicitRange ?: context.lastRange ?: monthRange(now, 0)
            return ParsedAssistantQuery.ExpenseBreakdown(range = range, detailed = true)
        }

        // 16. Follow-up short question inheriting previous period ("Aur expenses?", "Aur income?")
        if (explicitRange == null && context.lastRange != null && isShortFollowUp && (hasIncome || hasExpense)) {
            return ParsedAssistantQuery.PeriodSummary(
                range = context.lastRange,
                focus = focus,
                detailed = wantsDetail,
            )
        }

        // 17. Date-range summary
        if (explicitRange != null) {
            return ParsedAssistantQuery.PeriodSummary(
                range = explicitRange,
                focus = if (focus == AssistantQueryFocus.BALANCE) AssistantQueryFocus.ALL else focus,
                detailed = wantsDetail,
            )
        }

        // 18. Overall balance / all-time income or expense / general summary / report
        if (hasBalance || hasIncome || hasExpense || q.contains("total") || q.contains("summary") ||
            wantsReport || baseQ.contains("خلاصہ") || baseQ.contains("حساب")
        ) {
            return ParsedAssistantQuery.AllTimeSummary(focus = focus, detailed = wantsDetail)
        }

        // 19. Transaction history request
        if (wantsTxHistory) {
            val range = explicitRange ?: context.lastRange ?: monthRange(now, 0)
            return ParsedAssistantQuery.PeriodSummary(
                range = range,
                focus = focus,
                detailed = true,
            )
        }

        // 20. Common Urdu/Roman person alias "Ali"
        if (baseQ.contains("علی") || Regex("""(?<!\S)ali(?!\S)""").containsMatchIn(baseQ)) {
            return ParsedAssistantQuery.PersonLedger(
                personName = if (isUrduPreferred && baseQ.any { it in '\u0600'..'\u06FF' }) "علی" else "Ali",
                memberId = null,
                focus = focus,
                range = explicitRange,
            )
        }

        // 21. Ambiguous short word -> warm clarification question
        if (baseQ.contains("کتن") || q.contains("kitn") || q.contains("how much") || q.contains("paise") || baseQ.contains("پیسے")) {
            return ParsedAssistantQuery.ClarificationNeeded(
                promptEn = "Could you clarify what you'd like to check—income, expenses, balance, or budget?",
                promptUr = "براہ کرم وضاحت کریں کہ آپ کیا معلوم کرنا چاہتے ہیں؟",
                promptRoman = "Aap kya dekhna chahte hain—aaj ki income, is month ke expenses, account balance, ya monthly budget?",
                optionsEn = listOf("Today income", "Expenses this month", "Cash and bank balance", "Remaining monthly budget"),
                optionsUr = listOf("آج کتنی جمع رقم ہوئی؟", "اس مہینے کل کتنا خرچ ہوا؟", "میرے پاس کتنا بیلنس بچا ہے؟"),
                optionsRoman = listOf("Aj meri kitni income hui?", "Is month mere total expenses kitne hain?", "Mere cash aur bank account mein kitne paise hain?", "Meri monthly budget ki remaining amount kitni hai?"),
            )
        }

        return ParsedAssistantQuery.Unknown(rawQuery)
    }

    private fun containsAny(text: String, keywords: List<String>): Boolean =
        keywords.any { text.contains(it) }

    private fun detectAccountTypeGroup(q: String, baseQ: String): Set<AccountType> {
        val types = mutableSetOf<AccountType>()
        if (Regex("""\bcash\b""").containsMatchIn(q) || baseQ.contains("کیش") || baseQ.contains("نقد")) {
            types.add(AccountType.CASH)
        }
        if (Regex("""\bbank\b""").containsMatchIn(q) || baseQ.contains("بینک")) {
            types.add(AccountType.BANK)
        }
        if (q.contains("jazzcash") || q.contains("jazz cash") || baseQ.contains("جاز کیش") || baseQ.contains("جازکیش")) {
            types.add(AccountType.JAZZCASH)
        }
        if (q.contains("easypaisa") || q.contains("easy paisa") || baseQ.contains("ایزی پیسہ") || baseQ.contains("ایزی پیسا")) {
            types.add(AccountType.EASYPAISA)
        }
        return types
    }

    private fun findMatchingAccount(q: String, baseQ: String, snapshot: AssistantLedgerSnapshot) =
        snapshot.accounts
            .filter { !it.isArchived }
            .sortedByDescending { it.name.length }
            .firstOrNull { acc ->
                val name = normalize(acc.name)
                if (name.length >= 2 && (q.contains(name) || baseQ.contains(name))) return@firstOrNull true
                when (acc.type) {
                    AccountType.CASH -> baseQ.contains("کیش") || baseQ.contains("نقد") || Regex("""\bcash\b""").containsMatchIn(q)
                    AccountType.JAZZCASH -> baseQ.contains("جاز کیش") || baseQ.contains("جازکیش") || q.contains("jazzcash") || q.contains("jazz cash")
                    AccountType.EASYPAISA -> baseQ.contains("ایزی پیسہ") || baseQ.contains("ایزی پیسا") || q.contains("easypaisa") || q.contains("easy paisa")
                    else -> false
                }
            }

    private fun findMatchingCategory(q: String, baseQ: String, snapshot: AssistantLedgerSnapshot) =
        snapshot.categories
            .sortedByDescending { maxOf(it.name.length, it.nameUrdu.length) }
            .firstOrNull { cat ->
                val en = normalize(cat.name)
                val ur = normalize(cat.nameUrdu)
                val matchEn = en.length >= 3 && en !in setOf("other", "food") && Regex("""\b${Regex.escape(en)}\b""").containsMatchIn(q)
                val matchFood = en == "food" && (q.contains("food") || q.contains("khana") || q.contains("khane") || baseQ.contains("کھانا"))
                val matchGrocery = en == "grocery" && (q.contains("grocery") || q.contains("ration") || q.contains("rashan") || q.contains("kiryana"))
                val matchElectric = en == "electricity" && (q.contains("electricity") || q.contains("bijli") || q.contains("electric"))
                val matchTransport = en.startsWith("transport") && (q.contains("transport") || q.contains("kiraya") || q.contains("safar"))
                val matchFuel = en == "fuel" && (q.contains("fuel") || q.contains("petrol") || q.contains("diesel"))
                val matchMedical = en == "medical" && (q.contains("medical") || q.contains("medicine") || q.contains("dawai") || q.contains("doctor"))
                val matchEducation = en == "education" && (q.contains("education") || q.contains("fees") || q.contains("fee") || q.contains("school"))
                val matchUr = ur.length >= 3 && !ur.startsWith("دیگر") && baseQ.contains(ur)
                matchEn || matchFood || matchGrocery || matchElectric || matchTransport || matchFuel || matchMedical || matchEducation || matchUr
            }

    private fun findMatchingPerson(q: String, baseQ: String, snapshot: AssistantLedgerSnapshot): Pair<String, Long?>? {
        val member = snapshot.members
            .filter { !it.isDeleted && it.name.trim().length >= 2 }
            .sortedByDescending { it.name.length }
            .firstOrNull { m ->
                val norm = normalize(m.name)
                norm.length >= 2 && norm !in personStopWords && containsWord(baseQ, norm)
            }
        if (member != null) return member.name to member.id

        val loanPerson = snapshot.loans
            .map { it.personName.trim() }
            .filter { it.length >= 2 }
            .distinctBy { normalize(it) }
            .sortedByDescending { it.length }
            .firstOrNull { name ->
                val norm = normalize(name)
                norm.length >= 2 && norm !in personStopWords && containsWord(baseQ, norm)
            }
        if (loanPerson != null) return loanPerson to null

        val urduToMatch = Regex("""(\S{2,20})\s+(?:کو|سے)\s+(?:کتنے|کتنی|پیسے|رقم|واپس|دیے|ملنے|لینے|دینے)""").find(baseQ)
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

    /**
     * Checks whether a transaction text (note / reference / description) matches a keyword
     * or multi-word phrase sub-type. Also allows 1-edit fuzzy typo tolerance on tokens >= 5 chars.
     */
    fun matchesReasonKeyword(haystackRaw: String, keywordRaw: String): Boolean {
        val haystack = normalize(haystackRaw)
        val kw = normalize(keywordRaw)
        if (haystack.isBlank() || kw.isBlank()) return false
        if (kw.contains(' ')) {
            return haystack.contains(kw)
        }
        val haystackTokens = tokenizeReason(haystack)
        if (kw in haystackTokens) return true
        // Substring fallback for longer compound words (e.g. "petrol" in "petrolpump")
        if (kw.length >= 5 && haystack.contains(kw)) return true
        // 1-edit fuzzy typo match for longer keywords (e.g. "biriyani" <-> "biryani")
        if (kw.length >= 5) {
            for (tok in haystackTokens) {
                if (tok.length >= 5 && abs(tok.length - kw.length) <= 1 && levenshtein(tok, kw) <= 1) {
                    return true
                }
            }
        }
        return false
    }

    private fun tokenizeReason(normalizedText: String): List<String> =
        normalizedText
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() }

    private val categorySynonymIgnoreSet = setOf(
        "food", "khana", "khane", "grocery", "ration", "rashan", "kiryana",
        "electricity", "bijli", "electric", "transport", "kiraya", "safar",
        "fuel", "petrol", "diesel", "medical", "medicine", "dawai", "doctor",
        "education", "fees", "fee", "school", "other", "shopping", "rent", "mobile",
    )

    private fun extractCandidateKeywordTokens(
        baseQ: String,
        q: String,
        categoryNamesToSkip: Set<String>,
    ): List<String> {
        val skip = reasonStopWords + categoryNamesToSkip
        val rawTokens = tokenizeReason(baseQ)
        // Use original (non-typo-corrected) tokens for reason keywords so words like "chai" or "doodh"
        // aren't accidentally altered, while also allowing typo-corrected tokens if different.
        val filtered = mutableListOf<String>()
        for (tok in rawTokens) {
            if (tok.length < 3 && tok.none { it in '\u0600'..'\u06FF' }) continue
            if (tok.all { it.isDigit() }) continue
            if (tok in skip) continue
            filtered.add(tok)
        }
        // Keep order unique
        return filtered.distinct()
    }

    private fun findMatchingTransactionKeywords(
        baseQ: String,
        q: String,
        snapshot: AssistantLedgerSnapshot,
    ): Pair<List<String>, String>? {
        val catNames = snapshot.categories
            .flatMap { listOf(normalize(it.name), normalize(it.nameUrdu)) }
            .flatMap { tokenizeReason(it) }
            .toSet()
        val hasMatchedCat = findMatchingCategory(q, baseQ, snapshot) != null
        val skipCats = if (hasMatchedCat) catNames + categorySynonymIgnoreSet else catNames
        // Note: allow "petrol"/"diesel" inside multi-word phrases (e.g. "bike petrol"),
        // and keep lone category synonyms routed to CategorySummary when that category exists.
        val candidates = extractCandidateKeywordTokens(baseQ, q, skipCats)
        if (candidates.isEmpty()) return null

        val activeDocs = snapshot.transactions
            .filter { !it.isDeleted }
            .map { "${it.note} ${it.reference}" }
            .filter { it.isNotBlank() }
        if (activeDocs.isEmpty()) return null

        // Check multi-word phrase match first (e.g. "bike petrol" appearing together in note)
        val rawAll = tokenizeReason(baseQ).filter { it !in reasonStopWords && it.length >= 2 && !it.all(Char::isDigit) }
        val matchedPhrases = mutableListOf<String>()
        if (rawAll.size >= 2) {
            for (i in 0 until rawAll.size - 1) {
                val phrase = "${rawAll[i]} ${rawAll[i + 1]}"
                // Only treat as phrase if at least one word is a specific non-category token
                if (rawAll[i] !in skipCats || rawAll[i + 1] !in skipCats) {
                    if (activeDocs.any { matchesReasonKeyword(it, phrase) }) {
                        matchedPhrases.add(phrase)
                    }
                }
            }
        }
        if (matchedPhrases.isNotEmpty()) {
            val uniq = matchedPhrases.distinct()
            val label = uniq.joinToString(", ") { formatKeywordLabel(it) }
            return uniq to label
        }

        // Single-token matches (supports multi-keyword queries like "biryani aur pizza")
        val matched = mutableListOf<String>()
        for (cand in candidates) {
            if (activeDocs.any { matchesReasonKeyword(it, cand) }) {
                matched.add(cand)
            }
        }
        if (matched.isEmpty()) return null
        val label = matched.joinToString(", ") { formatKeywordLabel(it) }
        return matched to label
    }

    private fun findMatchingBusinessKeywords(
        baseQ: String,
        q: String,
        biz: AssistantBusinessSnapshot,
    ): Pair<List<String>, String>? {
        val catNames = biz.categories
            .flatMap { tokenizeReason(normalize(it.name)) }
            .toSet()
        val candidates = extractCandidateKeywordTokens(baseQ, q, catNames)
        if (candidates.isEmpty()) return null

        val activeDocs = buildList {
            biz.sales.filter { !it.isVoided }.forEach { add("${it.description} ${it.invoiceNumber} ${it.customerNameSnapshot}") }
            biz.purchases.filter { !it.isVoided }.forEach { add("${it.description} ${it.invoiceNumber} ${it.supplierNameSnapshot}") }
            biz.ledgerEntries.filter { !it.isVoided }.forEach { add(it.description) }
        }.filter { it.isNotBlank() }
        if (activeDocs.isEmpty()) return null

        val matched = candidates.filter { cand -> activeDocs.any { matchesReasonKeyword(it, cand) } }
        if (matched.isEmpty()) return null
        val label = matched.joinToString(", ") { formatKeywordLabel(it) }
        return matched to label
    }

    private fun formatKeywordLabel(kw: String): String =
        kw.split(" ").joinToString(" ") { part ->
            part.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ENGLISH) else it.toString() }
        }

    private fun extractTargetAmountMinor(baseQ: String): Long? {
        val lacRegex = Regex("""(\d+(?:\.\d+)?)\s*(?:lac|lakh|lakhs|lacs|لاکھ)""")
        lacRegex.find(baseQ)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let
            return (v * 100_000.0 * 100.0).toLong()
        }
        val kRegex = Regex("""(\d+(?:\.\d+)?)\s*k\b""")
        kRegex.find(baseQ)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let
            return (v * 1_000.0 * 100.0).toLong()
        }
        val numRegex = Regex("""\b(\d{4,9})\b""")
        numRegex.find(baseQ)?.let { m ->
            val v = m.groupValues[1].toLongOrNull() ?: return@let
            return v * 100L
        }
        return null
    }

    private fun extractDateRange(
        q: String,
        baseQ: String,
        nowMillis: Long,
        explicitYesterday: Boolean,
        explicitTomorrow: Boolean,
        contextualKal: Boolean,
        hasFutureContext: Boolean,
    ): AssistantDateRange? {
        val isoMatches = isoDateRegex.findAll(baseQ).toList()
        if (isoMatches.size >= 2) {
            val d1 = parseIso(isoMatches[0].value)
            val d2 = parseIso(isoMatches[1].value)
            if (d1 != null && d2 != null) {
                val start = startOfDay(minOf(d1, d2))
                val end = endOfDay(maxOf(d1, d2))
                val lbl = "${formatShortDate(start)} – ${formatShortDate(end)}"
                return AssistantDateRange(start, end, lbl, "${formatShortDate(start)} تا ${formatShortDate(end)}", lbl)
            }
        }
        if (isoMatches.size == 1) {
            val d = parseIso(isoMatches[0].value)
            if (d != null) {
                val label = formatShortDate(d)
                return AssistantDateRange(startOfDay(d), endOfDay(d), label, label, label)
            }
        }

        val dmyMatches = dmyDateRegex.findAll(baseQ).toList()
        if (dmyMatches.size >= 2) {
            val d1 = parseDmy(dmyMatches[0].groupValues)
            val d2 = parseDmy(dmyMatches[1].groupValues)
            if (d1 != null && d2 != null) {
                val start = startOfDay(minOf(d1, d2))
                val end = endOfDay(maxOf(d1, d2))
                val label = "${formatShortDate(start)} – ${formatShortDate(end)}"
                return AssistantDateRange(start, end, label, label, label)
            }
        }
        if (dmyMatches.size == 1) {
            val d = parseDmy(dmyMatches[0].groupValues)
            if (d != null) {
                val label = formatShortDate(d)
                return AssistantDateRange(startOfDay(d), endOfDay(d), label, label, label)
            }
        }

        val dmMatches = dayMonthRegex.findAll(baseQ).toList()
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
                val lbl = "${formatShortDate(s)} – ${formatShortDate(e)}"
                return AssistantDateRange(s, e, lbl, "${formatShortDate(s)} تا ${formatShortDate(e)}", lbl)
            } else if (parsedDates.size == 1) {
                val s = startOfDay(parsedDates[0])
                val e = endOfDay(parsedDates[0])
                val lbl = formatShortDate(s)
                return AssistantDateRange(s, e, lbl, lbl, lbl)
            }
        }

        return when {
            baseQ.contains("آج") || Regex("""\btoday\b""").containsMatchIn(q) || Regex("""\baaj\b""").containsMatchIn(q) -> {
                dayRange(nowMillis, 0, "Today", "آج", "Aaj (Today)")
            }
            explicitTomorrow || (contextualKal && hasFutureContext) -> {
                dayRange(nowMillis, +1, "Tomorrow", "آنے والا کل", "Aane wala kal (Tomorrow)", isFuture = true)
            }
            explicitYesterday || (contextualKal && !hasFutureContext) -> {
                dayRange(nowMillis, -1, "Yesterday", "گزشتہ کل", "Kal (Yesterday)")
            }
            baseQ.contains("گزشتہ ہفت") || baseQ.contains("پچھلے ہفت") || baseQ.contains("پچھلا ہفت") ||
                q.contains("last week") || q.contains("pichle week") -> {
                weekRange(nowMillis, -1)
            }
            baseQ.contains("اس ہفت") || q.contains("this week") || q.contains("is week") -> {
                weekRange(nowMillis, 0)
            }
            baseQ.contains("گزشتہ مہین") || baseQ.contains("پچھلے مہین") || baseQ.contains("پچھلا مہین") ||
                baseQ.contains("پچھلے ماہ") || q.contains("last month") || q.contains("pichle month") -> {
                monthRange(nowMillis, -1)
            }
            baseQ.contains("اس مہین") || baseQ.contains("اس ماہ") || q.contains("this month") ||
                q.contains("is month") || q.contains("current month") -> {
                monthRange(nowMillis, 0)
            }
            baseQ.contains("گزشتہ سال") || baseQ.contains("پچھلے سال") || q.contains("last year") || q.contains("pichle year") -> {
                yearRange(nowMillis, -1)
            }
            baseQ.contains("اس سال") || q.contains("this year") || q.contains("is year") -> {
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

    fun dayRange(
        nowMillis: Long,
        dayOffset: Int,
        labelEn: String,
        labelUr: String,
        labelRoman: String = labelEn,
        isFuture: Boolean = false,
    ): AssistantDateRange {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }
        return AssistantDateRange(
            startMillis = startOfDay(cal.timeInMillis),
            endMillis = endOfDay(cal.timeInMillis),
            labelEn = labelEn,
            labelUr = labelUr,
            labelRoman = labelRoman,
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
        val roman = if (weekOffset == 0) "Is Week" else "Pichle Week"
        return AssistantDateRange(start, end, en, ur, roman)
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
        val roman = if (monthOffset == 0) "Is Month" else "Pichle Month"
        return AssistantDateRange(start, end, en, ur, roman)
    }

    /**
     * Inclusive range covering the last [months] calendar months ending today
     * (e.g. months = 3 => start of 2 months ago through end of today).
     */
    fun multiMonthRange(nowMillis: Long, months: Int): AssistantDateRange {
        val safeMonths = months.coerceIn(1, 24)
        val startCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -(safeMonths - 1))
        }
        val start = startOfDay(startCal.timeInMillis)
        val end = endOfDay(nowMillis)
        return AssistantDateRange(
            startMillis = start,
            endMillis = end,
            labelEn = "Last $safeMonths Months",
            labelUr = "گزشتہ $safeMonths مہینے",
            labelRoman = "Pichle $safeMonths Mahine",
        )
    }

    private fun extractMultiPeriodRange(baseQ: String, q: String, nowMillis: Long): AssistantDateRange? {
        val monthRegex = Regex("""(?:last|past|pichle|pichlay|guzishta)\s+(\d{1,2})\s*(?:months?|month|mahine|mahinay|maah)""")
        monthRegex.find(baseQ)?.let { m ->
            val n = m.groupValues[1].toIntOrNull() ?: return@let
            if (n in 2..24) return multiMonthRange(nowMillis, n)
        }
        val monthRegexQ = Regex("""(?:last|past|pichle)\s+(\d{1,2})\s*month""")
        monthRegexQ.find(q)?.let { m ->
            val n = m.groupValues[1].toIntOrNull() ?: return@let
            if (n in 2..24) return multiMonthRange(nowMillis, n)
        }
        val daysRegex = Regex("""(?:last|past|pichle|pichlay)\s+(\d{1,3})\s*(?:days?|din)""")
        daysRegex.find(baseQ)?.let { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return@let
            if (d in 2..365) {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, -(d - 1))
                }
                return AssistantDateRange(
                    startMillis = startOfDay(cal.timeInMillis),
                    endMillis = endOfDay(nowMillis),
                    labelEn = "Last $d Days",
                    labelUr = "گزشتہ $d دن",
                    labelRoman = "Pichle $d Din",
                )
            }
        }
        val weeksRegex = Regex("""(?:last|past|pichle|pichlay)\s+(\d{1,2})\s*(?:weeks?|haftay|hafte)""")
        weeksRegex.find(baseQ)?.let { m ->
            val w = m.groupValues[1].toIntOrNull() ?: return@let
            if (w in 2..52) {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, -(w * 7 - 1))
                }
                return AssistantDateRange(
                    startMillis = startOfDay(cal.timeInMillis),
                    endMillis = endOfDay(nowMillis),
                    labelEn = "Last $w Weeks",
                    labelUr = "گزشتہ $w ہفتے",
                    labelRoman = "Pichle $w Hafte",
                )
            }
        }
        return null
    }

    private fun findAllMatchingAccounts(q: String, baseQ: String, snapshot: AssistantLedgerSnapshot) =
        snapshot.accounts.filter { !it.isArchived }.filter { acc ->
            val name = normalize(acc.name)
            val nameMatch = name.length >= 2 && containsWord(baseQ, name)
            val typeMatch = when (acc.type) {
                AccountType.CASH -> Regex("""\bcash\b""").containsMatchIn(q) || baseQ.contains("کیش") || baseQ.contains("نقد")
                AccountType.BANK -> Regex("""\bbank\b""").containsMatchIn(q) || baseQ.contains("بینک")
                AccountType.JAZZCASH -> q.contains("jazzcash") || q.contains("jazz cash") || baseQ.contains("جازکیش")
                AccountType.EASYPAISA -> q.contains("easypaisa") || q.contains("easy paisa") || baseQ.contains("ایزی پیسہ")
                else -> false
            }
            nameMatch || typeMatch
        }

    private fun findAllMatchingCategories(q: String, baseQ: String, snapshot: AssistantLedgerSnapshot) =
        snapshot.categories.filter { cat ->
            val en = normalize(cat.name)
            val ur = normalize(cat.nameUrdu)
            val matchEn = en.length >= 3 && en !in setOf("other", "food") && Regex("""\b${Regex.escape(en)}\b""").containsMatchIn(q)
            val matchFood = en == "food" && (Regex("""\bfood\b""").containsMatchIn(q) || q.contains("khana") || q.contains("khane") || baseQ.contains("کھانا"))
            val matchGrocery = en == "grocery" && (q.contains("grocery") || q.contains("ration") || q.contains("rashan") || q.contains("kiryana"))
            val matchElectric = en == "electricity" && (q.contains("electricity") || q.contains("bijli") || q.contains("electric"))
            val matchTransport = en.startsWith("transport") && (q.contains("transport") || q.contains("kiraya") || q.contains("safar"))
            val matchFuel = en == "fuel" && (q.contains("fuel") || q.contains("petrol") || q.contains("diesel"))
            val matchMedical = en == "medical" && (q.contains("medical") || q.contains("medicine") || q.contains("dawai") || q.contains("doctor"))
            val matchEducation = en == "education" && (q.contains("education") || q.contains("fees") || q.contains("fee") || q.contains("school"))
            val matchUr = ur.length >= 3 && !ur.startsWith("دیگر") && baseQ.contains(ur)
            matchEn || matchFood || matchGrocery || matchElectric || matchTransport || matchFuel || matchMedical || matchEducation || matchUr
        }

    private fun parseDeepFilterQuery(
        baseQ: String,
        q: String,
        snapshot: AssistantLedgerSnapshot,
        explicitRange: AssistantDateRange?,
        focus: AssistantQueryFocus,
        hasBalance: Boolean,
    ): ParsedAssistantQuery.DeepFilterSummary? {
        val multiRange = extractMultiPeriodRange(baseQ, q, snapshot.nowMillis)
        val matchedAccounts = findAllMatchingAccounts(q, baseQ, snapshot)
        val matchedCategories = findAllMatchingCategories(q, baseQ, snapshot)

        // Never hijack pure account balance checks ("Mere cash aur bank account mein kitne paise hain?")
        if (hasBalance && matchedCategories.isEmpty() && multiRange == null) return null

        val dimensions = (if (multiRange != null) 1 else 0) +
            (if (matchedAccounts.isNotEmpty()) 1 else 0) +
            (if (matchedCategories.size >= 2) 2 else if (matchedCategories.size == 1) 1 else 0)

        // Trigger DeepFilterSummary only for true multi-condition combinations:
        // - multi-month/week/day range with at least one account/category OR alone
        // - account + category combination
        // - 2+ categories combined together
        val shouldTrigger = multiRange != null ||
            (matchedAccounts.isNotEmpty() && matchedCategories.isNotEmpty()) ||
            matchedCategories.size >= 2 ||
            dimensions >= 3

        if (!shouldTrigger) return null

        val effectiveRange = multiRange ?: explicitRange ?: monthRange(snapshot.nowMillis, 0)
        val effectiveFocus = when (focus) {
            AssistantQueryFocus.INCOME -> AssistantQueryFocus.INCOME
            AssistantQueryFocus.EXPENSE -> AssistantQueryFocus.EXPENSE
            else -> {
                val allIncCats = matchedCategories.isNotEmpty() && matchedCategories.all { it.type.name == "INCOME" }
                if (allIncCats) AssistantQueryFocus.INCOME else AssistantQueryFocus.EXPENSE
            }
        }
        val extraKeywords = if (matchedCategories.isEmpty()) {
            findMatchingTransactionKeywords(baseQ, q, snapshot)?.first.orEmpty()
        } else {
            emptyList()
        }
        return ParsedAssistantQuery.DeepFilterSummary(
            range = effectiveRange,
            accountIds = matchedAccounts.map { it.id }.toSet(),
            accountLabels = matchedAccounts.map { it.name }.distinct(),
            categoryIds = matchedCategories.map { it.id }.toSet(),
            categoryLabels = matchedCategories.map { it.name }.distinct(),
            keywords = extraKeywords,
            focus = effectiveFocus,
        )
    }

    private fun isOpenEndedAdvisorQuestion(baseQ: String, q: String): Boolean {
        val advisorSignals = listOf(
            "what should i cut", "where should i cut", "how to save", "how can i save",
            "kya cut kar", "kya kam kar", "kaise bachao", "kaise save", "paise kaise",
            "budget tight", "tight budget", "advice", "mashwara", "suggest", "suggestion",
            "recommend", "recommendation", "strategy", "financial plan", "save plan",
            "agle 2 mahine", "agle 3 mahine", "next 2 months", "next 3 months",
            "kya behtar", "why am i spending", "kyun zyada",
        )
        return advisorSignals.any { baseQ.contains(it) || q.contains(it) }
    }

    private fun parseActionCommand(
        rawQuery: String,
        baseQ: String,
        q: String,
        snapshot: AssistantLedgerSnapshot,
        hasIncome: Boolean,
        hasExpense: Boolean,
    ): ParsedAssistantQuery? {
        // Strict safety guard: never treat questions or advisory prompts as write commands
        val isQuestionOrAdvice = rawQuery.contains("?") ||
            baseQ.contains("kitna") || baseQ.contains("kitne") || baseQ.contains("kitni") ||
            baseQ.contains("how much") || baseQ.contains("batao") || baseQ.contains("compare") ||
            baseQ.contains("dikhao") || baseQ.contains("total") ||
            baseQ.contains("kab") || baseQ.contains("when") ||
            baseQ.contains("kaise") || baseQ.contains("kyun") ||
            containsWord(baseQ, "kya") || containsWord(baseQ, "what") ||
            containsWord(baseQ, "how") || containsWord(baseQ, "why") ||
            containsWord(baseQ, "should") || containsWord(baseQ, "cut") ||
            containsWord(baseQ, "karoon") || containsWord(baseQ, "karu") ||
            containsWord(baseQ, "tight") || containsWord(baseQ, "advice") ||
            containsWord(baseQ, "suggest") || containsWord(baseQ, "show")
        if (isQuestionOrAdvice) return null

        val hasReminderVerb = containsWord(baseQ, "remind") || containsWord(baseQ, "reminder") || baseQ.contains("yaad dila")
        val hasBudgetVerb = containsWord(baseQ, "budget") && (
            containsWord(baseQ, "set") || containsWord(baseQ, "update") || containsWord(baseQ, "rakho") ||
                baseQ.contains("rakh do") || baseQ.contains("kar do") || containsWord(baseQ, "karo") || containsWord(baseQ, "change")
            )
        val hasAddVerb = containsWord(baseQ, "add") || containsWord(baseQ, "record") || containsWord(baseQ, "enter") ||
            baseQ.contains("likh do") || baseQ.contains("daal do") || containsWord(baseQ, "daalo") ||
            containsWord(baseQ, "darj") || baseQ.contains("save kar") || baseQ.contains("entry kar")

        if (!hasReminderVerb && !hasBudgetVerb && !hasAddVerb) return null

        val amountMinor = extractCommandAmountMinor(baseQ) ?: return null
        if (amountMinor <= 0L) return null

        // 1. Bill Reminder Command ("wifi bill reminder 3500 add kar do")
        if (hasReminderVerb || (baseQ.contains("bill") && hasAddVerb)) {
            val billType = when {
                baseQ.contains("wifi") || baseQ.contains("internet") || baseQ.contains("net") -> "INTERNET"
                baseQ.contains("bijli") || baseQ.contains("electric") -> "ELECTRICITY"
                baseQ.contains("gas") -> "GAS"
                baseQ.contains("water") || baseQ.contains("pani") -> "WATER"
                baseQ.contains("rent") || baseQ.contains("kiraya") -> "RENT"
                baseQ.contains("school") || baseQ.contains("fee") -> "SCHOOL"
                baseQ.contains("mobile") || baseQ.contains("phone") || baseQ.contains("load") -> "MOBILE"
                else -> "OTHER"
            }
            val title = when (billType) {
                "INTERNET" -> "Internet / WiFi Bill"
                "ELECTRICITY" -> "Electricity Bill"
                "GAS" -> "Gas Bill"
                "WATER" -> "Water Bill"
                "RENT" -> "Rent"
                "SCHOOL" -> "School Fee"
                "MOBILE" -> "Mobile Bill"
                else -> "Upcoming Bill"
            }
            val dueMillis = snapshot.nowMillis + 7L * 86_400_000L // default 7 days from now
            return ParsedAssistantQuery.ActionAddBillReminder(
                title = title,
                billType = billType,
                amountMinor = amountMinor,
                dueDateMillis = dueMillis,
            )
        }

        // 2. Budget Update Command ("monthly budget 40000 set kar do" / "food budget 10000 rakho")
        if (hasBudgetVerb) {
            val matchedCat = findMatchingCategory(q, baseQ, snapshot)
            return ParsedAssistantQuery.ActionSetBudget(
                categoryId = matchedCat?.id,
                limitMinor = amountMinor,
            )
        }

        // 3. Add Transaction Command ("500 rupay food add kar do", "1200 chai expense add karo", "salary 80000 income add karo")
        if (hasAddVerb) {
            val matchedAccount = findMatchingAccount(q, baseQ, snapshot)
                ?: snapshot.accounts.firstOrNull { !it.isArchived }
            val matchedCat = findMatchingCategory(q, baseQ, snapshot)
            val isIncome = hasIncome && !hasExpense || (matchedCat?.type?.name == "INCOME" && !hasExpense)
            val noteTokens = tokenizeReason(baseQ).filter { tok ->
                tok.length >= 2 &&
                    !tok.all { it.isDigit() } &&
                    tok !in setOf(
                        "add", "record", "enter", "save", "kar", "karo", "do", "daal", "daalo",
                        "likh", "darj", "entry", "rupay", "rupee", "rupees", "rs", "pkr", "usd",
                        "expense", "expenses", "kharch", "kharcha", "income", "aamdani", "se",
                        "mein", "me", "ka", "ki", "ke", "ko", "pe", "par", "account", "cash",
                        "bank", "jazzcash", "easypaisa", "today", "aaj", "aj", "please", "plz",
                    )
            }
            val cleanNote = noteTokens.joinToString(" ") { formatKeywordLabel(it) }
                .ifBlank { matchedCat?.name ?: if (isIncome) "Income" else "Expense" }
            return ParsedAssistantQuery.ActionAddTransaction(
                isIncome = isIncome,
                amountMinor = amountMinor,
                accountId = matchedAccount?.id,
                categoryId = matchedCat?.id,
                note = cleanNote,
            )
        }

        return null
    }

    private fun extractCommandAmountMinor(baseQ: String): Long? {
        val lacRegex = Regex("""(\d+(?:\.\d+)?)\s*(?:lac|lakh|lakhs|lacs|لاکھ)""")
        lacRegex.find(baseQ)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let
            return (v * 100_000.0 * 100.0).toLong()
        }
        val kRegex = Regex("""(\d+(?:\.\d+)?)\s*k\b""")
        kRegex.find(baseQ)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let
            return (v * 1_000.0 * 100.0).toLong()
        }
        val numRegex = Regex("""\b(\d{1,9}(?:\.\d{1,2})?)\b""")
        numRegex.find(baseQ)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let
            return (v * 100.0).toLong()
        }
        return null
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
        val roman = if (yearOffset == 0) "Is Year" else "Pichle Year"
        return AssistantDateRange(start, end, en, ur, roman)
    }
}
