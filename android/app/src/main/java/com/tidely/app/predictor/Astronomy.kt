package com.tidely.app.predictor

import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan

const val D2R: Double = PI / 180.0
const val R2D: Double = 180.0 / PI

data class AstroValue(val value: Double)

data class AstroData(
    val s: AstroValue,
    val h: AstroValue,
    val p: AstroValue,
    val n: AstroValue,
    val pp: AstroValue,
    val tHs: AstroValue,
)

private fun sexagesimal(degrees: Double, arcmins: Double, arcsecs: Double): Double {
    return degrees + arcmins / 60.0 + arcsecs / 3600.0
}

private fun polynomial(coefficients: DoubleArray, argument: Double): Double {
    var sum = 0.0
    coefficients.forEachIndexed { index, coefficient ->
        sum += coefficient * argument.pow(index)
    }
    return sum
}

fun julianDate(time: Instant): Double {
    val utc = time.atZone(ZoneOffset.UTC)
    var year = utc.year
    var month = utc.monthValue
    val day = utc.dayOfMonth.toDouble() +
        utc.hour / 24.0 +
        utc.minute / 1440.0 +
        utc.second / 86400.0 +
        utc.nano / 1_000_000.0 / 86_400_000.0
    if (month <= 2) {
        year -= 1
        month += 12
    }
    val a = floor(year / 100.0)
    val b = 2.0 - a + floor(a / 4.0)
    return floor(365.25 * (year + 4716.0)) + floor(30.6001 * (month + 1.0)) + day + b - 1524.5
}

private fun centuries(time: Instant): Double = (julianDate(time) - 2_451_545.0) / 36525.0

private fun modulus(a: Double, b: Double): Double = (a % b + b) % b

fun astro(time: Instant): AstroData {
    val t = centuries(time)
    val terrestrialObliquity = doubleArrayOf(
        sexagesimal(23.0, 26.0, 21.448),
        -sexagesimal(0.0, 0.0, 4680.93),
        -sexagesimal(0.0, 0.0, 1.55),
        sexagesimal(0.0, 0.0, 1999.25),
        -sexagesimal(0.0, 0.0, 51.38),
        -sexagesimal(0.0, 0.0, 249.67),
        -sexagesimal(0.0, 0.0, 39.05),
        sexagesimal(0.0, 0.0, 7.12),
        sexagesimal(0.0, 0.0, 27.87),
        sexagesimal(0.0, 0.0, 5.79),
        sexagesimal(0.0, 0.0, 2.45),
    ).mapIndexed { index, number -> number * 0.01.pow(index) }.toDoubleArray()

    val s = modulus(
        polynomial(
            doubleArrayOf(
                218.3164591,
                481267.88134236,
                -0.0013268,
                1.0 / 538841.0 - 1.0 / 65194000.0,
            ),
            t,
        ),
        360.0,
    )
    val h = modulus(polynomial(doubleArrayOf(280.46645, 36000.76983, 0.0003032), t), 360.0)
    val p = modulus(
        polynomial(
            doubleArrayOf(
                83.353243,
                4069.0137111,
                -0.0103238,
                -1.0 / 80053.0,
                1.0 / 18999000.0,
            ),
            t,
        ),
        360.0,
    )
    val n = modulus(
        polynomial(
            doubleArrayOf(
                125.044555,
                -1934.1361849,
                0.0020762,
                1.0 / 467410.0,
                -1.0 / 60616000.0,
            ),
            t,
        ),
        360.0,
    )
    val pp = modulus(
        polynomial(
            doubleArrayOf(
                -77.06265000000002,
                1.7190199999968172,
                0.0004591,
                0.00000048,
            ),
            t,
        ),
        360.0,
    )
    modulus(polynomial(terrestrialObliquity, t), 360.0)
    modulus(polynomial(doubleArrayOf(5.145), t), 360.0)

    val jd = julianDate(time)
    val hour = (jd - floor(jd)) * 360.0
    return AstroData(
        s = AstroValue(s),
        h = AstroValue(h),
        p = AstroValue(p),
        n = AstroValue(n),
        pp = AstroValue(pp),
        tHs = AstroValue(hour + h - s),
    )
}
