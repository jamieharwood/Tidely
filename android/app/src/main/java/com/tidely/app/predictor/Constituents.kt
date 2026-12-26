package com.tidely.app.predictor

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class NodalCorrection(val f: Double, val u: Double)

private data class ConstituentDef(
    val name: String,
    val speed: Double,
    val aliases: List<String>,
    val coefficients: DoubleArray?,
    val members: List<Pair<String, Double>>,
)

class ConstituentCatalog private constructor(
    private val items: List<ConstituentDef>,
    private val index: Map<String, Int>,
) {
    fun contains(name: String): Boolean = index.containsKey(name)

    private fun get(name: String): ConstituentDef? = index[name]?.let { items[it] }

    fun speed(name: String): Double? = get(name)?.speed

    fun value(name: String, astro: AstroData): Double? {
        val constituent = get(name) ?: return null
        return valueInner(constituent, astro)
    }

    private fun valueInner(constituent: ConstituentDef, astro: AstroData): Double {
        val coefficients = constituent.coefficients
        return if (coefficients != null) {
            computeV0(coefficients, astro)
        } else {
            constituent.members.sumOf { (member, factor) ->
                (value(member, astro) ?: 0.0) * factor
            }
        }
    }

    fun correction(name: String, astro: AstroData): NodalCorrection {
        ihoFundamental(name, astro)?.let { return it }
        val constituent = get(name) ?: return NodalCorrection(1.0, 0.0)
        var f = 1.0
        var u = 0.0
        for ((member, factor) in constituent.members) {
            val corr = correction(member, astro)
            u += factor * corr.u
            f *= corr.f.pow(abs(factor))
        }
        return NodalCorrection(f, u)
    }

    companion object {
        fun load(json: String): ConstituentCatalog {
            val root = Json.parseToJsonElement(json).jsonArray
            val items = root.map { element ->
                val obj = element.jsonObject
                val coefficientsEl = obj["coefficients"]
                val coefficients = if (coefficientsEl == null || coefficientsEl is JsonNull) {
                    null
                } else {
                    coefficientsEl.jsonArray.map { it.jsonPrimitive.double }.toDoubleArray()
                }
                val members = obj["members"]?.jsonArray?.map { member ->
                    val pair = member.jsonArray
                    pair[0].jsonPrimitive.content to pair[1].jsonPrimitive.double
                } ?: emptyList()
                ConstituentDef(
                    name = obj.getValue("name").jsonPrimitive.content,
                    speed = obj.getValue("speed").jsonPrimitive.double,
                    aliases = obj["aliases"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList(),
                    coefficients = coefficients,
                    members = members,
                )
            }
            val index = mutableMapOf<String, Int>()
            items.forEachIndexed { i, item ->
                index[item.name] = i
                item.aliases.forEach { alias -> index[alias] = i }
            }
            return ConstituentCatalog(items, index)
        }
    }
}

private fun computeV0(coefficients: DoubleArray, astro: AstroData): Double {
    val values = doubleArrayOf(
        astro.tHs.value,
        astro.s.value,
        astro.h.value,
        astro.p.value,
        -astro.n.value,
        astro.pp.value,
        90.0,
    )
    var sum = 0.0
    for (i in coefficients.indices) {
        sum += coefficients[i] * values[i]
    }
    return sum
}

private fun fromSinCos(fsinU: Double, fcosU: Double): NodalCorrection {
    return NodalCorrection(
        f = sqrt(fsinU * fsinU + fcosU * fcosU),
        u = R2D * atan2(fsinU, fcosU),
    )
}

private fun ihoFundamental(name: String, astro: AstroData): NodalCorrection? {
    val n = D2R * astro.n.value
    val p = D2R * astro.p.value
    val pp = D2R * astro.pp.value
    return when (name) {
        "Mm" -> NodalCorrection(
            f = 1.0 - 0.1311 * cos(n) + 0.0538 * cos(2.0 * p) + 0.0205 * cos(2.0 * p - n),
            u = 0.0,
        )
        "Mf" -> NodalCorrection(
            f = 1.084 + 0.415 * cos(n) + 0.039 * cos(2.0 * n),
            u = -23.7 * sin(n) + 2.7 * sin(2.0 * n) - 0.4 * sin(3.0 * n),
        )
        "O1" -> NodalCorrection(
            f = 1.0176 + 0.1871 * cos(n) - 0.0147 * cos(2.0 * n),
            u = 10.8 * sin(n) - 1.34 * sin(2.0 * n) + 0.19 * sin(3.0 * n),
        )
        "K1" -> NodalCorrection(
            f = 1.006 + 0.115 * cos(n) - 0.0088 * cos(2.0 * n) + 0.0006 * cos(3.0 * n),
            u = -8.86 * sin(n) + 0.68 * sin(2.0 * n) - 0.07 * sin(3.0 * n),
        )
        "J1" -> NodalCorrection(
            f = 1.1029 + 0.1676 * cos(n) - 0.017 * cos(2.0 * n) + 0.0016 * cos(3.0 * n),
            u = -12.94 * sin(n) + 1.34 * sin(2.0 * n) - 0.19 * sin(3.0 * n),
        )
        "M1B" -> fromSinCos(
            2.783 * sin(2.0 * p) + 0.558 * sin(2.0 * p - n) + 0.184 * sin(n),
            1.0 + 2.783 * cos(2.0 * p) + 0.558 * cos(2.0 * p - n) + 0.184 * cos(n),
        )
        "M1C", "M1" -> fromSinCos(
            sin(p) + 0.2 * sin(p - n),
            2.0 * (cos(p) + 0.2 * cos(p - n)),
        )
        "M1A" -> fromSinCos(
            -0.3593 * sin(2.0 * p) - 0.2 * sin(n) - 0.066 * sin(2.0 * p - n),
            1.0 + 0.3593 * cos(2.0 * p) + 0.2 * cos(n) + 0.066 * cos(2.0 * p - n),
        )
        "M2" -> NodalCorrection(
            f = 1.0007 - 0.0373 * cos(n) + 0.0002 * cos(2.0 * n),
            u = -2.14 * sin(n),
        )
        "K2" -> NodalCorrection(
            f = 1.0246 + 0.2863 * cos(n) + 0.0083 * cos(2.0 * n) - 0.0015 * cos(3.0 * n),
            u = -17.74 * sin(n) + 0.68 * sin(2.0 * n) - 0.04 * sin(3.0 * n),
        )
        "M3" -> {
            val m2 = ihoFundamental("M2", astro)!!
            NodalCorrection(
                f = sqrt(m2.f).pow(3),
                u = -3.21 * sin(n),
            )
        }
        "L2" -> fromSinCos(
            -0.2505 * sin(2.0 * p) -
                0.1102 * sin(2.0 * p - n) -
                0.0156 * sin(2.0 * p - 2.0 * n) -
                0.037 * sin(n),
            1.0 - 0.2505 * cos(2.0 * p) -
                0.1102 * cos(2.0 * p - n) -
                0.0156 * cos(2.0 * p - 2.0 * n) -
                0.037 * cos(n),
        )
        "gamma2" -> fromSinCos(
            0.147 * sin(2.0 * (n - p)),
            1.0 + 0.147 * cos(2.0 * (n - p)),
        )
        "alpha2" -> fromSinCos(-0.0446 * sin(p - pp), 1.0 - 0.0446 * cos(p - pp))
        "delta2" -> fromSinCos(0.477 * sin(n), 1.0 - 0.477 * cos(n))
        "xi2", "eta2" -> fromSinCos(-0.439 * sin(n), 1.0 + 0.439 * cos(n))
        else -> null
    }
}
