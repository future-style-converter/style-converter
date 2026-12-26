package com.styleconverter.runtime.transforms

import com.styleconverter.runtime.PropertyTracker
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Wave 58 (L32 U2) — `perspective-origin` as the converter really writes it.
 *
 * PerspectiveOriginProperty.kt has its own value type, not transform-origin's:
 *   keyword     → {"type":"left"} (also right, top, bottom, center)
 *   percentage  → {"type":"percentage","value":25.0}
 *   length      → {"type":"length","px":20.0}
 * and stores the two tokens by POSITION (`top left` is x:top, y:left). The
 * transform-origin readers know none of the keyword types, so a keyword
 * origin was drawn about the centre without a word. css-transforms-2 §8.1:
 * the grammar is <position>, a keyword names its own axis.
 * Twin: PerspectiveOriginReader.swift.
 */
object PerspectiveOriginReader {

    /** The origin per axis: a fraction of the box, or a length in CSS px that wins over it. */
    data class Origin(val xFraction: Float, val yFraction: Float, val xPx: Float?, val yPx: Float?)

    const val UNREAD_BREADCRUMB = "PerspectiveOrigin[unread-value]"

    internal enum class Axis { HORIZONTAL, VERTICAL, EITHER }

    /** One token: its axis, and a fraction or a length. [keyword] false for a number. */
    internal class Slot(val axis: Axis, val fraction: Float?, val px: Float?, val keyword: Boolean)

    private val CENTER = Slot(Axis.EITHER, 0.5f, null, true)

    /** The initial value, 50% 50%. */
    val INITIAL = Origin(0.5f, 0.5f, null, null)

    private fun keyword(text: String?): Slot? = when (text?.lowercase()) {
        "left" -> Slot(Axis.HORIZONTAL, 0f, null, true)
        "right" -> Slot(Axis.HORIZONTAL, 1f, null, true)
        "top" -> Slot(Axis.VERTICAL, 0f, null, true)
        "bottom" -> Slot(Axis.VERTICAL, 1f, null, true)
        "center" -> CENTER
        else -> null
    }

    /** One wire token, or null when its shape is not known (logged by [read]). */
    internal fun slot(el: JsonElement?): Slot? {
        if (el is JsonPrimitive) return keyword(el.contentOrNull)
        val o = el as? JsonObject ?: return null
        val type = o["type"]?.jsonPrimitive?.contentOrNull?.lowercase()
        return when (type) {
            // The older transform-origin shape, in case a stream carries it.
            "keyword" -> keyword(o["value"]?.jsonPrimitive?.contentOrNull)
            "percentage" -> {
                val raw = (o["value"] ?: o["percentage"]) as? JsonPrimitive
                raw?.floatOrNull?.let { Slot(Axis.EITHER, it / 100f, null, false) }
            }
            "length" -> {
                val flat = (o["px"] as? JsonPrimitive)?.floatOrNull
                val nested = ((o["length"] as? JsonObject)?.get("px") as? JsonPrimitive)?.floatOrNull
                (flat ?: nested)?.let { Slot(Axis.EITHER, null, it, false) }
            }
            else -> keyword(type)
        }
    }

    /** The used origin of a `PerspectiveOrigin` payload; the initial value for none. */
    fun read(data: JsonElement?): Origin {
        val o = data as? JsonObject ?: return INITIAL.also { if (data != null) unread() }
        val first = slot(o["x"]) ?: CENTER.also { if (o["x"] != null) unread() }
        val second = slot(o["y"]) ?: CENTER.also { if (o["y"] != null) unread() }
        val swapped = first.axis == Axis.VERTICAL || second.axis == Axis.HORIZONTAL
        if (!swapped) return origin(first, second)
        // Only two KEYWORDS may stand in the other order; `top 10px` is not in
        // the grammar and the declaration is dropped (initial value).
        if (!first.keyword || !second.keyword) return INITIAL
        // A keyword that moved to its own axis leaves `center` behind unless
        // the partner names that axis (a lone `top` is `center top`).
        val h = if (second.axis == Axis.HORIZONTAL) second else if (first.axis == Axis.VERTICAL) CENTER else first
        val v = if (first.axis == Axis.VERTICAL) first else if (second.axis == Axis.HORIZONTAL) CENTER else second
        return origin(h, v)
    }

    private fun origin(h: Slot, v: Slot) = Origin(h.fraction ?: 0.5f, v.fraction ?: 0.5f, h.px, v.px)

    /** A component this reader does not know: drawn about the centre on that axis, and said. */
    private fun unread() = PropertyTracker.markUnhandled(UNREAD_BREADCRUMB)
}
