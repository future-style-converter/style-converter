// Wave 59 lane L1 — one property list, read for MulticolPlacedReader: a value
// that is no px is refused, never guessed.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.columns.MulticolPlacedBoxes.Refused
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

internal class MulticolPlacedValues(properties: List<IRProperty>) {
    /** The last declaration of a type wins. */
    private val last: Map<String, JsonElement> = properties.associate { it.type to it.data }

    val types: Set<String> get() = last.keys
    fun has(type: String) = type in last
    fun data(type: String): JsonElement? = last[type]

    fun word(type: String): String? {
        val data = last[type]
        val word = data as? JsonPrimitive ?: (data as? JsonObject)?.get("value") as? JsonPrimitive
        return word?.contentOrNull?.uppercase()?.replace('-', '_')
    }

    /** The px of a length, null when absent. */
    fun px(type: String): Double? {
        val data = last[type] ?: return null
        val unit = (field(data, "original")?.let { field(it, "u") } as? JsonPrimitive)?.contentOrNull?.uppercase()
        if (unit != null && unit != "PX") throw Refused("$type is no px")
        return number(field(data, "px")) ?: throw Refused("$type is no px")
    }

    /** The used border of a side: 0 without a style (css-backgrounds-3 §3.3). */
    fun borderPx(side: String): Double {
        if (word("Border${side}Style") in setOf(null, "NONE", "HIDDEN")) return 0.0
        return px("Border${side}Width") ?: throw Refused("border width of $side")
    }

    /** Border plus padding of a side. */
    fun bandPx(side: String): Double = borderPx(side) + (px("Padding$side") ?: 0.0)

    val isAbsolute: Boolean get() = word("Position") in setOf("ABSOLUTE", "FIXED")
    val isTransformed: Boolean get() = has("Transform") && word("Transform") != "NONE"

    /** Painted in the positioned layer (CSS 2.1 Appendix E step 8, css-transforms-1 §2). */
    val isPositioned: Boolean get() = word("Position") !in setOf(null, "STATIC") || isTransformed

    /** A transform that moves nothing: it makes a containing block and no more. */
    fun transformIsIdentity(): Boolean {
        if (!isTransformed) return true
        val functions = field(last["Transform"], "list") as? JsonArray ?: return false
        return functions.all { function ->
            (field(function, "fn") as? JsonPrimitive)?.contentOrNull == "matrix" &&
                IDENTITY.all { (name, value) -> number(field(function, name)) == value }
        }
    }

    companion object {
        private val IDENTITY = mapOf("a" to 1.0, "b" to 0.0, "c" to 0.0, "d" to 1.0, "e" to 0.0, "f" to 0.0)

        fun field(data: JsonElement?, name: String): JsonElement? = (data as? JsonObject)?.get(name)
        fun number(data: JsonElement?): Double? = (data as? JsonPrimitive)?.doubleOrNull
    }
}
