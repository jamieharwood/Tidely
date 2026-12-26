package com.tidely.app.predictor

import com.tidely.app.model.ExtremeOffsets
import com.tidely.app.model.HarmonicConstituent
import java.time.Instant
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.math.sin

private const val CORRECTION_INTERVAL_HOURS = 24.0
private const val TOLERANCE_HOURS = 1.0 / 3600.0
private const val BUFFER_HOURS = 36.0

data class Extreme(
    val time: Instant,
    val level: Double,
    val high: Boolean,
)

data class TimelinePoint(
    val time: Instant,
    val hour: Double,
    val level: Double,
)

private data class Param(
    val a: Double,
    val w: Double,
    val phi: Double,
)

fun getTimeline(start: Instant, end: Instant, seconds: Long): Pair<List<Instant>, List<Double>> {
    val endTime = (ceil(end.epochSecond.toDouble() / seconds.toDouble()).toLong()) * seconds
    val startTime = (floor(start.epochSecond.toDouble() / seconds.toDouble()).toLong()) * seconds
    val items = mutableListOf<Instant>()
    val hours = mutableListOf<Double>()
    var last = startTime
    while (last <= endTime) {
        items += Instant.ofEpochSecond(last)
        hours += (last - startTime).toDouble() / 3600.0
        last += seconds
    }
    return items to hours
}

private fun evalH(t: Double, params: List<Param>): Double {
    return params.sumOf { p -> p.a * cos(p.w * t + p.phi) }
}

private fun evalHPrime(t: Double, params: List<Param>): Double {
    return params.sumOf { p -> -p.a * p.w * sin(p.w * t + p.phi) }
}

private fun evalHDoublePrime(t: Double, params: List<Param>): Double {
    return params.sumOf { p -> -p.a * p.w * p.w * cos(p.w * t + p.phi) }
}

private fun bisect(a0: Double, b0: Double, fa0: Double, params: List<Param>): Double {
    var a = a0
    var b = b0
    var fa = fa0
    while (true) {
        val mid = (a + b) / 2.0
        if (b - a < TOLERANCE_HOURS) {
            return mid
        }
        val fMid = evalHPrime(mid, params)
        if (fMid == 0.0) {
            return mid
        }
        if (if (fa > 0.0) fMid > 0.0 else fMid < 0.0) {
            a = mid
            fa = fMid
        } else {
            b = mid
        }
    }
}

private class Prepared(
    val constituents: List<HarmonicConstituent>,
    val start: Instant,
    val startMs: Long,
    val endHour: Double,
    val isDoubleTide: Boolean,
    val prominenceThreshold: Double,
    val catalog: ConstituentCatalog,
) {
    fun prepareParams(correctionTime: Instant): List<Param> {
        val base = astro(start)
        val correctionAstro = astro(correctionTime)
        val params = mutableListOf<Param>()
        for (constituent in constituents) {
            if (constituent.amplitude == 0.0) continue
            val speed = catalog.speed(constituent.name) ?: continue
            val v0Deg = catalog.value(constituent.name, base) ?: continue
            val correction = catalog.correction(constituent.name, correctionAstro)
            params += Param(
                a = constituent.amplitude * correction.f,
                w = D2R * speed,
                phi = D2R * v0Deg + D2R * correction.u - constituent.phase,
            )
        }
        return params
    }

    fun paramsAt(hour: Double, cache: ParamCache): List<Param> {
        if (hour >= cache.nextCorrectionAt) {
            val chunkEnd = (cache.nextCorrectionAt + CORRECTION_INTERVAL_HOURS).coerceAtMost(endHour)
            val mid = (cache.nextCorrectionAt + chunkEnd) / 2.0
            cache.params = prepareParams(start.plusMillis(durationHours(mid)))
            cache.nextCorrectionAt += CORRECTION_INTERVAL_HOURS
        }
        return cache.params
    }
}

private class ParamCache(prepared: Prepared) {
    var params: List<Param>
    var nextCorrectionAt: Double = CORRECTION_INTERVAL_HOURS

    init {
        val mid = CORRECTION_INTERVAL_HOURS.coerceAtMost(prepared.endHour) / 2.0
        params = prepared.prepareParams(prepared.start.plusMillis(durationHours(mid)))
    }
}

private fun durationHours(hours: Double): Long = (hours * 3_600_000.0).roundToLong()

private fun findExtremes(fromHour: Double, toHour: Double, prepared: Prepared): List<Extreme> {
    val cache = ParamCache(prepared)
    var params = prepared.paramsAt(fromHour.coerceAtLeast(0.0), cache)
    if (params.isEmpty()) return emptyList()
    var maxSpeed = 0.0
    for (param in params) {
        if (param.w > maxSpeed) maxSpeed = param.w
    }
    if (maxSpeed == 0.0) return emptyList()
    val tidalMinW = PI / 15.0
    val tidalMaxW = 2.0 * PI
    var dominantA = 0.0
    var dominantW = 0.0
    for (param in params) {
        if (param.w >= tidalMinW && param.w <= tidalMaxW && param.a > dominantA) {
            dominantA = param.a
            dominantW = param.w
        }
    }
    if (dominantW == 0.0) dominantW = maxSpeed
    val minGapH = if (prepared.isDoubleTide) {
        0.0
    } else {
        PI / (1.85 * dominantW)
    }
    val bracket = PI / (2.0 * maxSpeed)
    val results = mutableListOf<Extreme>()
    var tPrev = fromHour
    var dPrev = evalHPrime(tPrev, params)
    var tNext = tPrev + bracket
    while (tNext <= toHour + bracket) {
        val newParams = prepared.paramsAt(tPrev, cache)
        if (newParams.size != params.size ||
            newParams.zip(params).any { (a, b) -> a.a != b.a || a.phi != b.phi }
        ) {
            params = newParams
            dPrev = evalHPrime(tPrev, params)
        }
        val tBound = tNext.coerceAtMost(toHour)
        val dNext = evalHPrime(tBound, params)
        if (dPrev != 0.0 &&
            dNext != 0.0 &&
            ((dPrev > 0.0 && dNext < 0.0) || (dPrev < 0.0 && dNext > 0.0))
        ) {
            val tRoot = bisect(tPrev, tBound, dPrev, params)
            if (tRoot >= fromHour && tRoot <= toHour) {
                val isHigh = evalHDoublePrime(tRoot, params) < 0.0
                results += Extreme(
                    time = prepared.start.plusMillis(durationHours(tRoot)),
                    level = evalH(tRoot, params),
                    high = isHigh,
                )
            }
        }
        if (tBound >= toHour) break
        tPrev = tBound
        dPrev = dNext
        tNext += bracket
    }
    return filterExtremes(results, minGapH, prepared.prominenceThreshold)
}

private fun filterExtremes(
    results: List<Extreme>,
    minGapH: Double,
    prominenceThreshold: Double,
): List<Extreme> {
    val n = results.size
    if (n <= 2) return results
    val prv = IntArray(n) { it - 1 }
    val nxt = IntArray(n) { it + 1 }

    fun evalProm(i: Int): Pair<Double, Boolean> {
        val p = prv[i]
        val nx = nxt[i]
        if (p < 0 || nx >= n) {
            return Double.POSITIVE_INFINITY to false
        }
        val left = abs(results[i].level - results[p].level)
        val right = abs(results[nx].level - results[i].level)
        val prom = minOf(left, right)
        val prevGap = (results[i].time.toEpochMilli() - results[p].time.toEpochMilli()).toDouble() / 3_600_000.0
        val nextGap = (results[nx].time.toEpochMilli() - results[i].time.toEpochMilli()).toDouble() / 3_600_000.0
        val tooClose = minGapH > 0.0 &&
            ((prevGap < minGapH && results[i].high == results[p].high) ||
                (nextGap < minGapH && results[i].high == results[nx].high))
        return prom to (prom < prominenceThreshold || tooClose)
    }

    while (true) {
        var worstIdx = -1
        var worstProm = Double.POSITIVE_INFINITY
        var i = nxt[0]
        while (i < n && nxt[i] < n) {
            val (prom, offending) = evalProm(i)
            if (offending && prom < worstProm) {
                worstProm = prom
                worstIdx = i
            }
            i = nxt[i]
        }
        if (worstIdx == -1) break
        val p = prv[worstIdx]
        val nx = nxt[worstIdx]
        nxt[p] = nx
        prv[nx] = p
    }

    val filtered = mutableListOf<Extreme>()
    var i = 0
    while (i < n) {
        filtered += results[i]
        val next = nxt[i]
        if (next <= i) break
        i = next
    }
    return filtered
}

private fun heightOffset(isHigh: Boolean, offsets: ExtremeOffsets): Double {
    val value = if (isHigh) offsets.heightHigh else offsets.heightLow
    return value ?: if (offsets.heightFixed) 0.0 else 1.0
}

private fun applyExtremeOffsetsExact(extreme: Extreme, offsets: ExtremeOffsets?): Extreme {
    if (offsets == null) return extreme
    val adj = heightOffset(extreme.high, offsets)
    var next = if (offsets.heightFixed) {
        extreme.copy(level = extreme.level + adj)
    } else {
        extreme.copy(level = extreme.level * adj)
    }
    if (extreme.high) {
        offsets.timeHigh?.let { minutes ->
            next = next.copy(time = next.time.plusMillis((minutes * 60.0 * 1000.0).roundToLong()))
        }
    }
    if (!extreme.high) {
        offsets.timeLow?.let { minutes ->
            next = next.copy(time = next.time.plusMillis((minutes * 60.0 * 1000.0).roundToLong()))
        }
    }
    return next
}

fun predict(
    harmonicConstituents: List<HarmonicConstituent>,
    offset: Double?,
    start: Instant,
    end: Instant,
    timeFidelity: Long,
    offsets: ExtremeOffsets?,
    catalog: ConstituentCatalog,
): Pair<List<TimelinePoint>, List<Extreme>> {
    val constituents = mutableListOf<HarmonicConstituent>()
    for (constituent in harmonicConstituents) {
        if (catalog.contains(constituent.name)) {
            constituents += HarmonicConstituent(
                name = constituent.name,
                amplitude = constituent.amplitude,
                phase = D2R * constituent.phase,
            )
        }
    }
    if (offset != null) {
        constituents += HarmonicConstituent(name = "Z0", phase = 0.0, amplitude = offset)
    }

    val (items, hours) = getTimeline(start, end, timeFidelity)
    val timelineStart = items.firstOrNull() ?: start
    val endHour = items.lastOrNull()?.let {
        (it.toEpochMilli() - timelineStart.toEpochMilli()).toDouble() / 3_600_000.0
    } ?: 0.0

    val m2 = harmonicConstituents.firstOrNull { it.name == "M2" }?.amplitude ?: 0.0
    val m4 = harmonicConstituents.firstOrNull { it.name == "M4" }?.amplitude ?: 0.0
    val ms4 = harmonicConstituents.firstOrNull { it.name == "MS4" }?.amplitude ?: 0.0

    val prepared = Prepared(
        constituents = constituents,
        start = timelineStart,
        startMs = timelineStart.toEpochMilli(),
        endHour = endHour,
        isDoubleTide = m2 > 0.0 && (m4 + ms4) / m2 > 0.25,
        prominenceThreshold = 0.01,
        catalog = catalog,
    )

    val extremes = findExtremes(0.0, endHour, prepared).map { applyExtremeOffsetsExact(it, offsets) }

    val timeline = if (offsets != null) {
        val refExtremes = findExtremes(-BUFFER_HOURS, endHour + BUFFER_HOURS, prepared)
        if (refExtremes.size < 2) {
            throw IllegalStateException("At least two extremes are required for interpolation with offsets")
        }
        val keyframes = refExtremes.map { extreme ->
            val timeOffset = if (extreme.high) offsets.timeHigh ?: 0.0 else offsets.timeLow ?: 0.0
            val heightAdj = heightOffset(extreme.high, offsets)
            Keyframe(
                shiftedMs = extreme.time.toEpochMilli() + (timeOffset * 60.0 * 1000.0).toLong(),
                originalMs = extreme.time.toEpochMilli(),
                refLevel = extreme.level,
                adjustedLevel = if (offsets.heightFixed) extreme.level + heightAdj else extreme.level * heightAdj,
            )
        }
        val cache = ParamCache(prepared)
        var kfIdx = 0
        items.zip(hours).map { (time, hour) ->
            val tMs = time.toEpochMilli()
            while (kfIdx < keyframes.size - 2 && keyframes[kfIdx + 1].shiftedMs < tMs) {
                kfIdx += 1
            }
            val kf0 = keyframes[kfIdx]
            val kf1 = keyframes[kfIdx + 1]
            val interval = kf1.shiftedMs - kf0.shiftedMs
            val fraction = if (interval > 0) {
                ((tMs - kf0.shiftedMs).toDouble() / interval.toDouble()).coerceIn(0.0, 1.0)
            } else {
                0.0
            }
            val mappedHour = ((kf0.originalMs.toDouble() + fraction * (kf1.originalMs - kf0.originalMs).toDouble()) -
                prepared.startMs.toDouble()) / 3_600_000.0
            val params = prepared.paramsAt(mappedHour, cache)
            val refLevel = evalH(mappedHour, params)
            val refRange = kf1.refLevel - kf0.refLevel
            val levelFraction = if (refRange != 0.0) {
                (refLevel - kf0.refLevel) / refRange
            } else {
                fraction
            }
            TimelinePoint(
                time = time,
                hour = hour,
                level = kf0.adjustedLevel + levelFraction * (kf1.adjustedLevel - kf0.adjustedLevel),
            )
        }
    } else {
        val cache = ParamCache(prepared)
        items.zip(hours).map { (time, hour) ->
            val params = prepared.paramsAt(hour, cache)
            TimelinePoint(
                time = time,
                hour = hour,
                level = evalH(hour, params),
            )
        }
    }

    return timeline to extremes
}

private data class Keyframe(
    val shiftedMs: Long,
    val originalMs: Long,
    val refLevel: Double,
    val adjustedLevel: Double,
)

fun waterLevelAt(
    harmonicConstituents: List<HarmonicConstituent>,
    offset: Double?,
    time: Instant,
    offsets: ExtremeOffsets?,
    catalog: ConstituentCatalog,
): Double {
    val end = time.plusSeconds(600)
    val (timeline, _) = predict(harmonicConstituents, offset, time, end, 600, offsets, catalog)
    return timeline.firstOrNull()?.level ?: throw IllegalStateException("Unable to predict water level")
}
