package ostie.core.log

private const val MILLIS_PER_DAY = 86_400_000L

/**
 * Milliseconds since 1970 as UTC ISO 8601 text with milliseconds: `2026-12-08T10:00:00.000Z`.
 *
 * Own arithmetic because the standard library of the Kotlin version in use has no common date type, and
 * one function does not justify a date library in the core. The date part is the well-known
 * "civil from days" computation on the proleptic Gregorian calendar; a JVM test checks it against the JDK.
 */
internal fun isoUtc(millis: Long): String {
    val days = millis.floorDiv(MILLIS_PER_DAY)
    val inDay = millis.mod(MILLIS_PER_DAY)

    // Days are counted from 1 March of year 0, so that the leap day is the last day of a year;
    // an era is one 400-year cycle of the calendar (146 097 days).
    val shifted = days + 719_468
    val era = shifted.floorDiv(146_097L)
    val dayOfEra = shifted - era * 146_097
    val yearOfEra = (dayOfEra - dayOfEra / 1_460 + dayOfEra / 36_524 - dayOfEra / 146_096) / 365
    val dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
    val marchMonth = (5 * dayOfYear + 2) / 153
    val day = dayOfYear - (153 * marchMonth + 2) / 5 + 1
    val month = if (marchMonth < 10) marchMonth + 3 else marchMonth - 9
    val year = yearOfEra + era * 400 + if (month <= 2) 1 else 0

    fun pad(
        value: Long,
        width: Int,
    ) = value.toString().padStart(width, '0')

    val date = "${pad(year, 4)}-${pad(month, 2)}-${pad(day, 2)}"
    val time = "${pad(inDay / 3_600_000, 2)}:${pad(inDay / 60_000 % 60, 2)}:${pad(inDay / 1_000 % 60, 2)}"
    return "${date}T$time.${pad(inDay % 1_000, 3)}Z"
}

/** The reverse of [isoUtc], for text written by it: 24 characters, `2026-12-08T10:00:00.000Z`. */
internal fun parseIsoUtc(text: String): Long {
    fun part(
        from: Int,
        to: Int,
    ) = text.substring(from, to).toLong()

    val month = part(5, 7)
    // Same calendar as isoUtc: years start on 1 March, eras are 400 years.
    val year = part(0, 4) - if (month <= 2) 1 else 0
    val era = year.floorDiv(400L)
    val yearOfEra = year - era * 400
    val dayOfYear = (153 * (if (month > 2) month - 3 else month + 9) + 2) / 5 + part(8, 10) - 1
    val dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear
    val days = era * 146_097 + dayOfEra - 719_468
    return days * MILLIS_PER_DAY + part(11, 13) * 3_600_000 + part(14, 16) * 60_000 + part(17, 19) * 1_000 +
        part(20, 23)
}
