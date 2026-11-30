package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class SupportedCurrency(
    val code: String,
    val symbol: String,
    val labelEn: String,
    val labelUr: String,
) {
    PKR("PKR", "Rs.", "Pakistani Rupee (PKR)", "پاکستانی روپیہ (PKR)"),
    USD("USD", "$", "US Dollar (USD)", "امریکی ڈالر (USD)"),
    SAR("SAR", "SAR", "Saudi Riyal (SAR)", "سعودی ریال (SAR)"),
    AED("AED", "AED", "UAE Dirham (AED)", "اماراتی درہم (AED)"),
    GBP("GBP", "£", "British Pound (GBP)", "برطانوی پاؤنڈ (GBP)"),
    EUR("EUR", "€", "Euro (EUR)", "یورو (EUR)"),
    ;

    companion object {
        fun fromCode(code: String): SupportedCurrency =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PKR
    }
}

object MoneyFormat {
    /**
     * Converts user-entered decimal string (e.g. "1250" or "1250.50") to integer minor units (paisas/cents).
     */
    fun parseToMinor(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value.isNaN() || value.isInfinite() || value < 0.0) return null
        return (value * 100.0).roundToLong()
    }

    fun minorToEditString(minor: Long): String {
        val whole = minor / 100
        val frac = abs(minor % 100)
        return if (frac == 0L) "$whole" else "$whole.${frac.toString().padStart(2, '0')}"
    }

    fun format(
        amountMinor: Long,
        currencyCode: String = "PKR",
        showSign: Boolean = false,
        isPositive: Boolean = amountMinor >= 0,
    ): String {
        val currency = SupportedCurrency.fromCode(currencyCode)
        val absMinor = abs(amountMinor)
        val whole = absMinor / 100
        val frac = absMinor % 100
        val nf = NumberFormat.getIntegerInstance(Locale.US)
        val formattedWhole = nf.format(whole)
        val numberStr = if (frac == 0L) {
            formattedWhole
        } else {
            "$formattedWhole.${frac.toString().padStart(2, '0')}"
        }
        val signPrefix = when {
            amountMinor < 0 -> "-"
            showSign && amountMinor > 0 -> if (isPositive) "+" else "-"
            else -> ""
        }
        return "$signPrefix${currency.symbol} $numberStr"
    }
}

object DateFormatUtil {
    private fun appLocale(isUrdu: Boolean): Locale =
        if (isUrdu) Locale.forLanguageTag("ur-PK") else Locale.ENGLISH

    fun formatDate(millis: Long, isUrdu: Boolean): String {
        return SimpleDateFormat("dd MMM yyyy", appLocale(isUrdu)).format(Date(millis))
    }

    fun formatDateTime(millis: Long, isUrdu: Boolean): String {
        return SimpleDateFormat("dd MMM, hh:mm a", appLocale(isUrdu)).format(Date(millis))
    }

    fun monthKey(millis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return "$year-${month.toString().padStart(2, '0')}"
    }

    fun formatMonthLabel(monthKey: String, isUrdu: Boolean): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, parts[0].toIntOrNull() ?: 2026)
            set(Calendar.MONTH, (parts[1].toIntOrNull() ?: 1) - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", appLocale(isUrdu)).format(cal.time)
    }

    fun startOfTodayMillis(now: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun monthBoundsMillis(monthKey: String): Pair<Long, Long> {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val start = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
        }
        return start.timeInMillis to end.timeInMillis
    }
}
