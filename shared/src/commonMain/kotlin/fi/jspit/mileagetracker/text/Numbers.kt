package fi.jspit.mileagetracker.text

import fi.jspit.mileagetracker.domain.Language
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/**
 * Numbers and dates as people write them. Everything is a whole number of the smallest unit (metres, cents), so nothing
 * goes through floating point.
 */
class Numbers(
    val language: Language,
) {
    private val decimal = if (language == Language.FI) ',' else '.'
    private val other = if (language == Language.FI) '.' else ','
    private val thousands = if (language == Language.FI) '\u00A0' else ','

    /**
     * Reads "12,5" with three [decimals] as 12500, or returns null. Both separators work, except where the other
     * language's one could mean thousands: "1.234" in Finnish is not guessed.
     */
    fun parse(
        text: String,
        decimals: Int,
    ): Long? {
        val s = text.filterNot { it == ' ' || it == '\u00A0' || it == '\u202F' }
        if (ambiguous(s)) return null
        val parts = s.split(',', '.')
        if (parts.size > 2 || parts.any { part -> part.any { it !in '0'..'9' } }) return null
        val whole = parts[0]
        val fraction = parts.getOrElse(1) { "" }.trimEnd('0')
        if (whole.isEmpty() || whole.length > MAX_DIGITS || fraction.length > decimals) return null
        if (parts.size == 2 && parts[1].isEmpty()) return null
        return (whole + fraction.padEnd(decimals, '0')).toLong()
    }

    private fun ambiguous(s: String): Boolean {
        val at = s.indexOf(other)
        return at > 0 && s.length - at == GROUP + 1
    }

    /** 12500 with three [decimals] is "12,5", and with [min] 2 it is "12,50". */
    fun format(
        value: Long,
        decimals: Int,
        min: Int = 0,
        grouped: Boolean = true,
    ): String {
        val digits = value.toString().removePrefix("-").padStart(decimals + 1, '0')
        val whole = digits.dropLast(decimals)
        val fraction = digits.takeLast(decimals).trimEnd('0').padEnd(min, '0')
        return buildString {
            if (value < 0) append('-')
            append(if (grouped) group(whole) else whole)
            if (fraction.isNotEmpty()) append(decimal).append(fraction)
        }
    }

    private fun group(whole: String) =
        whole
            .reversed()
            .chunked(GROUP)
            .joinToString(thousands.toString())
            .reversed()

    fun km(meters: Long): String = "${format(meters, KM_DECIMALS)} km"

    fun wholeKm(km: Long): String = "${format(km, 0)} km"

    fun euros(cents: Long): String = "${format(cents, MONEY_DECIMALS, MONEY_DECIMALS)} €"

    fun perKm(rate: Long): String = "${format(rate, RATE_DECIMALS, MONEY_DECIMALS)} €/km"

    fun date(date: LocalDate): String =
        if (language == Language.FI) {
            "${date.day}.${date.month.number}.${date.year}"
        } else {
            "${two(date.day)}/${two(date.month.number)}/${date.year}"
        }

    /** Reads a date in the language's own order, or as 2027-02-01, or returns null. */
    fun parseDate(text: String): LocalDate? {
        val s = text.trim()
        isoDate(s)?.let { return it }
        val match = DAY_FIRST.matchEntire(s) ?: return null
        return date(match.groupValues[3], match.groupValues[2], match.groupValues[1])
    }

    private fun two(n: Int) = n.toString().padStart(2, '0')

    companion object {
        const val KM_DECIMALS = 3
        const val MONEY_DECIMALS = 2
        const val RATE_DECIMALS = 4
        private const val GROUP = 3
        private const val MAX_DIGITS = 9
        private val YEARS = 1990..2099
        private val ISO = Regex("(\\d{4})-(\\d{2})-(\\d{2})")
        private val DAY_FIRST = Regex("(\\d{1,2})[./](\\d{1,2})[./](\\d{4})")

        /** Reads only dates like 2027-02-01, for files. */
        fun isoDate(text: String): LocalDate? = ISO.matchEntire(text)?.let { date(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }

        private fun date(
            year: String,
            month: String,
            day: String,
        ): LocalDate? = runCatching { LocalDate(year.toInt(), month.toInt(), day.toInt()) }.getOrNull()?.takeIf { it.year in YEARS }
    }
}
