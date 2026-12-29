package com.tidely.app.geo

data class Coordinates(
    val latitude: Double,
    val longitude: Double,
)

private val COORD_PATTERN =
    Regex("""^\s*([+-]?\d+(?:\.\d+)?)\s*[, ]\s*([+-]?\d+(?:\.\d+)?)\s*$""")

fun parseCoordinates(query: String): Coordinates? {
    val match = COORD_PATTERN.matchEntire(query) ?: return null
    val latitude = match.groupValues[1].toDoubleOrNull() ?: return null
    val longitude = match.groupValues[2].toDoubleOrNull() ?: return null
    if (!latitude.isFinite() || !longitude.isFinite()) return null
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
    return Coordinates(latitude, longitude)
}

fun assertCoordinates(latitude: Double, longitude: Double) {
    if (!latitude.isFinite() || latitude !in -90.0..90.0) {
        throw IllegalArgumentException("Latitude must be a number between -90 and 90")
    }
    if (!longitude.isFinite() || longitude !in -180.0..180.0) {
        throw IllegalArgumentException("Longitude must be a number between -180 and 180")
    }
}

fun formatCoordinates(latitude: Double, longitude: Double): String {
    val ns = if (latitude >= 0.0) "N" else "S"
    val ew = if (longitude >= 0.0) "E" else "W"
    return "%.4f°%s, %.4f°%s".format(java.util.Locale.US, kotlin.math.abs(latitude), ns, kotlin.math.abs(longitude), ew)
}

fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = kotlin.math.sin(dLat / 2.0).let { it * it } +
        kotlin.math.cos(Math.toRadians(lat1)) *
        kotlin.math.cos(Math.toRadians(lat2)) *
        kotlin.math.sin(dLon / 2.0).let { it * it }
    return 2.0 * r * kotlin.math.asin(kotlin.math.sqrt(a))
}
