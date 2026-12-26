package com.tidely.app.format

import com.tidely.app.model.TideTrend
import com.tidely.app.model.UnitSystem
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatPageTitle(locationName: String?): String {
    val name = locationName?.trim().orEmpty()
    return if (name.isEmpty()) "Tidely" else "Tidely @ $name"
}

fun formatHeight(height: Double, units: String): String {
    val digits = if (units == "ft") 1 else 2
    return "%.${digits}f %s".format(Locale.US, height, units)
}

fun formatDistance(km: Double, units: UnitSystem): String = when (units) {
    UnitSystem.Imperial -> "%.1f mi".format(Locale.US, km * 0.621371)
    UnitSystem.Metric -> "%.1f km".format(Locale.US, km)
}

fun trendLabel(trend: TideTrend): String = when (trend) {
    TideTrend.Rising -> "Rising"
    TideTrend.Falling -> "Falling"
}

fun parseTimeMs(iso: String): Long = Instant.parse(iso).toEpochMilli()

fun parseTimeMsOrNull(iso: String): Long? = try {
    parseTimeMs(iso)
} catch (_: Exception) {
    null
}

private val ISO_MILLIS: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

fun isoFromMs(ms: Long): String = ISO_MILLIS.format(Instant.ofEpochMilli(ms))

private fun zoneId(timeZone: String): ZoneId = try {
    ZoneId.of(timeZone)
} catch (_: Exception) {
    ZoneOffset.UTC
}

fun formatTime(iso: String, timeZone: String): String {
    return formatOrFallback(iso, timeZone, "HH:mm")
}

fun formatDayLabel(iso: String, timeZone: String): String {
    return formatOrFallback(iso, timeZone, "EEE d MMM")
}

fun formatWeekday(iso: String, timeZone: String): String {
    return formatOrFallback(iso, timeZone, "EEE")
}

fun localDateKey(iso: String, timeZone: String): String {
    return formatOrFallback(iso, timeZone, "yyyy-MM-dd", Locale.CANADA)
}

fun timezoneLabel(timeZone: String, iso: String): String {
    return try {
        val zoned = Instant.parse(iso).atZone(zoneId(timeZone))
        val shortName = DateTimeFormatter.ofPattern("z", Locale.UK).format(zoned)
        "$timeZone ($shortName)"
    } catch (_: Exception) {
        timeZone
    }
}

private fun formatOrFallback(
    iso: String,
    timeZone: String,
    pattern: String,
    locale: Locale = Locale.UK,
): String {
    return try {
        Instant.parse(iso).atZone(zoneId(timeZone)).format(DateTimeFormatter.ofPattern(pattern, locale))
    } catch (_: Exception) {
        iso
    }
}

fun formatDateKey(dateKey: String): String {
    return formatDayLabel("${dateKey}T12:00:00Z", "UTC")
}

fun addLocalDateKey(dateKey: String, days: Long): String {
    val parts = dateKey.split("-")
    val year = parts.getOrNull(0)?.toIntOrNull() ?: 1970
    val month = parts.getOrNull(1)?.toIntOrNull() ?: 1
    val day = parts.getOrNull(2)?.toIntOrNull() ?: 1
    val (y, m, d) = civilFromDays(daysFromCivil(year, month, day) + days)
    return "%04d-%02d-%02d".format(Locale.US, y, m, d)
}

private fun daysFromCivil(year: Int, month: Int, day: Int): Long {
    val y = if (month <= 2) year - 1 else year
    val era = if (y >= 0) y else y - 399
    val eraDiv = era / 400
    val yoe = (y - eraDiv * 400)
    val mp = if (month > 2) month - 3 else month + 9
    val doy = (153 * mp + 2) / 5 + day - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return eraDiv.toLong() * 146097L + doe.toLong() - 719468L
}

private fun civilFromDays(z0: Long): Triple<Int, Int, Int> {
    val z = z0 + 719468
    val era = if (z >= 0) z else z - 146096
    val eraDiv = era / 146097
    val doe = (z - eraDiv * 146097).toInt()
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
    val y = yoe + eraDiv.toInt() * 400
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = if (mp < 10) mp + 3 else mp - 9
    val year = if (m <= 2) y + 1 else y
    return Triple(year, m, d)
}

fun stationDisplayName(locality: String?, name: String): String {
    return if (!locality.isNullOrBlank() && locality != name) "$locality ($name)" else name
}
