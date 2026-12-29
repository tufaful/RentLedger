package com.example.core.common

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtil {

    @Volatile
    var defaultDisplayPattern: String = "dd MMM yyyy"

    private val MONTH_NAMES_SHORT = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )
    private val MONTH_NAMES_FULL = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    private val MONTH_NAMES_SHORT_BN = arrayOf(
        "জানু", "ফেব্রু", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টে", "অক্টো", "নভে", "ডিসে"
    )
    private val MONTH_NAMES_FULL_BN = arrayOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )

    private fun isBengaliLocale(): Boolean = Locale.getDefault().language == "bn"

    private fun toBengaliDigits(input: String): String {
        val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        return buildString(input.length) {
            for (c in input) {
                if (c in '0'..'9') append(bnDigits[c - '0']) else append(c)
            }
        }
    }

    fun todayIso(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return "%04d-%02d-%02d".format(Locale.US, y, m, d)
    }

    fun currentYearMonth(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        return "%04d-%02d".format(Locale.US, y, m)
    }

    fun currentYear(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return cal.get(Calendar.YEAR)
    }

    fun dueDateForMonth(billingMonth: String, dueDay: Int): String {
        val parts = billingMonth.split("-")
        if (parts.size != 2) return "$billingMonth-05"
        val year = parts[0].toIntOrNull() ?: 2026
        val month = parts[1].toIntOrNull() ?: 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val clampedDay = dueDay.coerceIn(1, maxDay)
        return "%04d-%02d-%02d".format(Locale.US, year, month, clampedDay)
    }

    fun previousBillingMonth(billingMonth: String, monthsBack: Int = 1): String {
        val parts = billingMonth.split("-")
        if (parts.size != 2) return billingMonth
        val year = parts[0].toIntOrNull() ?: 2026
        val month = parts[1].toIntOrNull() ?: 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -monthsBack)
        }
        return "%04d-%02d".format(Locale.US, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun nextBillingMonth(billingMonth: String, monthsForward: Int = 1): String =
        previousBillingMonth(billingMonth, -monthsForward)

    fun lastNMonths(endMonth: String, count: Int): List<String> {
        return (count - 1 downTo 0).map { offset -> previousBillingMonth(endMonth, offset) }
    }

    fun formatDisplayDate(
        isoDate: String,
        pattern: String = defaultDisplayPattern,
        isBengali: Boolean = isBengaliLocale(),
        bengaliNumerals: Boolean = isBengali
    ): String {
        return try {
            val parts = isoDate.split("-")
            val formatted = if (isBengali && parts.size == 3 && pattern == "dd MMM yyyy") {
                val mIdx = (parts[1].toIntOrNull() ?: 1) - 1
                val monthName = if (mIdx in 0..11) MONTH_NAMES_SHORT_BN[mIdx] else parts[1]
                "${parts[2]} $monthName ${parts[0]}"
            } else {
                val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val date: Date = parser.parse(isoDate) ?: return isoDate
                SimpleDateFormat(pattern, Locale.US).format(date)
            }
            if (bengaliNumerals) toBengaliDigits(formatted) else formatted
        } catch (_: Exception) {
            isoDate
        }
    }

    fun formatMonthYear(
        billingMonth: String,
        short: Boolean = false,
        isBengali: Boolean = isBengaliLocale(),
        bengaliNumerals: Boolean = isBengali
    ): String {
        val parts = billingMonth.split("-")
        if (parts.size != 2) return billingMonth
        val year = if (bengaliNumerals) toBengaliDigits(parts[0]) else parts[0]
        val monthIndex = (parts[1].toIntOrNull() ?: 1) - 1
        if (monthIndex !in 0..11) return billingMonth
        val name = if (isBengali) {
            if (short) MONTH_NAMES_SHORT_BN[monthIndex] else MONTH_NAMES_FULL_BN[monthIndex]
        } else {
            if (short) MONTH_NAMES_SHORT[monthIndex] else MONTH_NAMES_FULL[monthIndex]
        }
        return "$name $year"
    }

    fun shortMonthLabel(
        billingMonth: String,
        isBengali: Boolean = isBengaliLocale()
    ): String {
        val parts = billingMonth.split("-")
        if (parts.size != 2) return billingMonth
        val monthIndex = (parts[1].toIntOrNull() ?: 1) - 1
        if (monthIndex !in 0..11) return billingMonth
        return if (isBengali) MONTH_NAMES_SHORT_BN[monthIndex] else MONTH_NAMES_SHORT[monthIndex]
    }

    fun daysBetween(startIso: String, endIso: String): Long? {
        return try {
            val utc = java.util.TimeZone.getTimeZone("UTC")
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = utc
                isLenient = false
            }
            val d1 = sdf.parse(startIso)?.time ?: return null
            val d2 = sdf.parse(endIso)?.time ?: return null
            (d2 - d1) / (1000L * 60 * 60 * 24)
        } catch (_: Exception) {
            null
        }
    }

    fun normalizeIsoDateOrNull(raw: String): String? {
        val normalized = MoneyFormatter.toAsciiDigits(raw.trim())
        if (!Regex("""\d{4}-\d{2}-\d{2}""").matches(normalized)) return null
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            if (sdf.parse(normalized) != null) normalized else null
        } catch (_: Exception) {
            null
        }
    }

    fun isValidIsoDate(isoDate: String): Boolean = normalizeIsoDateOrNull(isoDate) != null
}
