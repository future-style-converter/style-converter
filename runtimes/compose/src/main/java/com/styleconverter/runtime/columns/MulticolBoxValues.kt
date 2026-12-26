// Wave 58 lane L4, its own file since wave 59 — how MulticolBoxTree reads one property list.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.columns.MulticolBoxFlow.Refused
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/** One property list, last declaration first. */
internal class MulticolBoxValues(private val properties: List<IRProperty>) {
    val types: List<String> get() = properties.map { it.type }
    fun last(type: String) = properties.lastOrNull { it.type == type }?.data
    fun has(type: String) = last(type) != null

    fun word(type: String): String? = when (val data = last(type)) {
        is JsonPrimitive -> data.contentOrNull?.uppercase()?.replace('-', '_')
        is JsonObject -> (data["value"] as? JsonPrimitive)?.contentOrNull?.uppercase()
        else -> null
    }

    fun words(type: String): List<String> =
        (last(type) as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.uppercase() }.orEmpty()

    fun number(type: String): Double? = (last(type) as? JsonPrimitive)?.doubleOrNull

    fun number(key: String, of: String): Double? =
        ((last(of) as? JsonObject)?.get(key) as? JsonPrimitive)?.doubleOrNull

    /** A colour that can be seen: `transparent` paints nothing. */
    fun isColored(type: String): Boolean = has(type) &&
        ((((last(type) as? JsonObject)?.get("srgb") as? JsonObject)?.get("a") as? JsonPrimitive)?.doubleOrNull != 0.0)

    fun percent(type: String): Double? = (last(type) as? JsonObject)
        ?.takeIf { (it["type"] as? JsonPrimitive)?.contentOrNull == "percentage" }
        ?.let { (it["value"] as? JsonPrimitive)?.doubleOrNull }

    fun padding(side: String): Double = px("Padding$side") ?: 0.0

    /** The px of a length, null when absent; a value that is no px is refused. */
    fun px(type: String): Double? {
        val property = properties.lastOrNull { it.type == type } ?: return null
        val data = property.data as? JsonObject ?: throw Refused("$type: ${property.data}")
        return MulticolInkExtent.absolutePx(property)
            // `line-height: 20px` keeps its px one level down.
            ?: (data["original"] as? JsonObject)?.let { MulticolInkExtent.absolutePx(IRProperty(type, it)) }
            ?: (data["expr"] as? JsonPrimitive)?.contentOrNull?.let(::pxSum)
            ?: throw Refused("$type: $data")
    }

    /** `calc(70px + 70px)`. */
    private fun pxSum(expression: String): Double? {
        val sum = Regex("calc\\(([^()]*)\\)").matchEntire(expression.trim())?.groupValues?.get(1) ?: return null
        return sum.split('+').sumOf { it.trim().removeSuffix("px").takeIf { n -> n != it.trim() }
            ?.toDoubleOrNull() ?: return null }
    }
}
