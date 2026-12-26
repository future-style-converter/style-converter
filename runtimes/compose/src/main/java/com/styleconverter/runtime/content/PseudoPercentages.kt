package com.styleconverter.runtime.content

// Wave 58 (L9 U1): percentages and stretched sides of a positioned `::before` /
// `::after`, written as px before PseudoGeneratedBox.claim reads the bucket.
//
// They count from the padding box of the containing block (CSS 2.1 §10.1,
// §9.3.2). Under a positioned element that is the element itself, and its size
// is on the wire; a percentage was refused, and the green covers of
// css-anchor-position/anchor-name-multicol-003 did not exist. Under an element
// in flow the containing block is further up: left as written, the claim
// refuses it and names it. Twin: PseudoPercentages.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object PseudoPercentages {

    /** [host]'s buckets with every length that hangs on the host's size in px. */
    fun resolved(host: IRComponent, pseudos: JsonObject): JsonObject {
        if (listOf("before", "after").none { needsHost(pseudos[it]) }) return pseudos
        val type = host.properties.associate { it.type to it.data }
        // Last one wins, as in the extractors.
        if (keyword(type["Position"]) !in POSITIONED) return pseudos
        val width = paddingSize(type, "Width", "Left", "Right")
        val height = paddingSize(type, "Height", "Top", "Bottom")
        return JsonObject(pseudos.mapValues { (role, bucket) ->
            if (role == "marker" || bucket !is JsonObject) bucket else inPx(bucket, width, height)
        })
    }

    /** An out-of-flow box with a percentage, or with both sides of an axis set. */
    private fun needsHost(bucket: JsonElement?): Boolean {
        val decls = (bucket as? JsonObject)?.get("properties") as? JsonObject ?: return false
        if (PositionedPseudo.keyword(decls) == null) return false
        return (X + Y).any { text(decls, it)?.endsWith("%") == true } ||
            listOf(X, Y).any { it[2] !in decls && it[0] in decls && it[1] in decls }
    }

    private fun inPx(bucket: JsonObject, width: Double?, height: Double?): JsonObject {
        val decls = bucket["properties"] as? JsonObject ?: return bucket
        // A fixed box counts from the page, whatever its element is.
        if (PositionedPseudo.keyword(decls) != "ABSOLUTE") return bucket
        val out = decls.toMutableMap()
        for ((axis, base) in listOf(X to width, Y to height)) {
            if (base == null) continue
            for (name in axis) {
                val percent = text(decls, name)?.takeIf { it.endsWith("%") }
                    ?.removeSuffix("%")?.trim()?.toDoubleOrNull() ?: continue
                out[name] = JsonPrimitive("${base * percent / 100}px")
            }
            // CSS 2.1 §10.3.7: between two sides an unset size is what they
            // leave, and never negative.
            val (start, end, size) = axis
            val a = pixels(out[start]) ?: continue
            val b = pixels(out[end]) ?: continue
            if (size !in decls) out[size] = JsonPrimitive("${maxOf(0.0, base - a - b)}px")
            // The start side and the size are the whole place now.
            out.remove(end)
        }
        return JsonObject(bucket + ("properties" to JsonObject(out)))
    }

    /** Padding-box size in px, or null when the wire has no px size. */
    private fun paddingSize(type: Map<String, JsonElement?>, size: String, a: String, b: String): Double? {
        val own = ValueExtractors.extractDp(type[size])?.value?.toDouble() ?: return null
        fun px(name: String) = ValueExtractors.extractDp(type[name])?.value?.toDouble() ?: 0.0
        // css-sizing-3 §3.3: a border-box size has the borders in it.
        if (keyword(type["BoxSizing"]) == "BORDER_BOX") {
            return maxOf(0.0, own - px("Border${a}Width") - px("Border${b}Width"))
        }
        return own + px("Padding$a") + px("Padding$b")
    }

    private fun keyword(data: JsonElement?): String? =
        ValueExtractors.extractKeyword(data)?.uppercase()?.replace('-', '_')

    private fun text(decls: JsonObject, name: String): String? =
        (decls[name] as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase()

    private fun pixels(value: JsonElement?): Double? {
        val t = (value as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase() ?: return null
        return if (t == "0") 0.0 else t.takeIf { it.endsWith("px") }?.removeSuffix("px")?.toDoubleOrNull()
    }

    /** The start side, the end side and the size of an axis. */
    private val X = listOf("left", "right", "width")
    private val Y = listOf("top", "bottom", "height")

    /** A box of these positions is the containing block of its absolute boxes. */
    private val POSITIONED = setOf("ABSOLUTE", "FIXED", "RELATIVE", "STICKY")
}
