package com.example.core.common

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

object MoneyFormatter {

    private val BENGALI_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    fun formatBdt(
        amountPoisha: Long,
        showDecimalsIfZero: Boolean = false,
        showSign: Boolean = false,
        bengaliNumerals: Boolean = false
    ): String {
        val negative = amountPoisha < 0
        val absPoisha = abs(amountPoisha)
        val taka = absPoisha / 100L
        val poisha = (absPoisha % 100L).toInt()

        val groupedTaka = formatSouthAsianGrouping(taka)
        val numberStr = if (poisha != 0 || showDecimalsIfZero) {
            "$groupedTaka.${poisha.toString().padStart(2, '0')}"
        } else {
            groupedTaka
        }

        val localized = if (bengaliNumerals) toBengaliDigits(numberStr) else numberStr
        val prefix = when {
            negative -> "-৳ "
            showSign && amountPoisha > 0 -> "+৳ "
            else -> "৳ "
        }
        return prefix + localized
    }

    fun formatAmountOnly(amountPoisha: Long): String {
        val absPoisha = abs(amountPoisha)
        val taka = absPoisha / 100L
        val poisha = (absPoisha % 100L).toInt()
        return if (poisha == 0) taka.toString() else "$taka.${poisha.toString().padStart(2, '0')}"
    }

    /**
     * Parses a user-entered BDT string (e.g. "18,500", "18500.50") into integer poisha
     * without floating-point arithmetic. Returns null if invalid or negative.
     */
    fun parseBdtToPoisha(raw: String): Long? {
        val cleaned = raw.trim()
            .replace("৳", "")
            .replace(",", "")
            .replace(" ", "")
        if (cleaned.isEmpty()) return null
        return try {
            val normalized = toAsciiDigits(cleaned)
            val bd = BigDecimal(normalized)
            if (bd < BigDecimal.ZERO) return null
            val scaled = bd.setScale(2, RoundingMode.HALF_UP)
            scaled.movePointRight(2).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun formatSouthAsianGrouping(value: Long): String {
        val s = value.toString()
        if (s.length <= 3) return s
        val lastThree = s.takeLast(3)
        var rest = s.dropLast(3)
        val sb = StringBuilder()
        while (rest.length > 2) {
            sb.insert(0, "," + rest.takeLast(2))
            rest = rest.dropLast(2)
        }
        if (rest.isNotEmpty()) {
            sb.insert(0, rest)
        }
        return "$sb,$lastThree"
    }

    fun toBengaliDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (c in input) {
            if (c in '0'..'9') {
                sb.append(BENGALI_DIGITS[c - '0'])
            } else {
                sb.append(c)
            }
        }
        return sb.toString()
    }

    fun toAsciiDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (c in input) {
            val idx = BENGALI_DIGITS.indexOf(c)
            if (idx >= 0) sb.append(('0' + idx)) else sb.append(c)
        }
        return sb.toString()
    }
}
