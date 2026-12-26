// typography/inline — wave 58 (lane L10): `vertical-align` declared on a
// line member. Only the sup and sub TAGS shifted before; a declaration made
// the fold refuse the line (css-text/boundary-shaping/boundary-shaping-002).
package com.styleconverter.runtime.typography.inline

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * MemberVerticalAlign — read the wire value into what the span ring can
 * draw (CSS 2.1 §10.8.1):
 *   - `baseline`: no shift;
 *   - `super` / `sub`: the shift the sup and sub tags already use;
 *   - a length: raise (positive) or lower (negative) by that distance; `em`
 *     is the member's own font size.
 * Percentages (of the line height) and the line-relative keywords (top,
 * bottom, middle, text-top, text-bottom) answer null: the fold refuses.
 * Twin: MemberVerticalAlign.swift.
 */
object MemberVerticalAlign {

    /** The readable values. */
    sealed interface Value {
        data object Baseline : Value
        data class Keyword(val up: Boolean) : Value
        /** Exactly one of [px] and [em] (own font sizes) is set. */
        data class Length(val px: Float?, val em: Float?) : Value
    }

    /** The wire value, or null when this ring cannot draw it. */
    fun of(data: JsonElement): Value? {
        val obj = data as? JsonObject ?: return null
        when (obj["type"]?.jsonPrimitive?.contentOrNull) {
            "keyword" -> return when (obj["value"]?.jsonPrimitive?.contentOrNull?.uppercase()) {
                "BASELINE" -> Value.Baseline
                "SUPER" -> Value.Keyword(up = true)
                "SUB" -> Value.Keyword(up = false)
                else -> null
            }
            "length" -> {
                // Absolute lengths arrive resolved.
                obj["px"]?.jsonPrimitive?.floatOrNull?.let { return Value.Length(px = it, em = null) }
                // Font-relative ones keep their unit: only `em` is modelled.
                val original = obj["original"] as? JsonObject ?: return null
                val v = original["v"]?.jsonPrimitive?.floatOrNull ?: return null
                if (original["u"]?.jsonPrimitive?.contentOrNull?.uppercase() != "EM") return null
                return Value.Length(px = null, em = v)
            }
        }
        return null
    }

    /**
     * The shift of a member whose own size is [sizePx] or, when that is
     * null, [sizeEm] times its parent's (1 when undeclared). A declaration
     * replaces the sup/sub tag's UA shift (author over user agent,
     * css-cascade-4 §6.1). Null = on the baseline.
     */
    fun shift(value: Value, sizePx: Float?, sizeEm: Float?): InlineSpanRing.VerticalShift? = when (value) {
        Value.Baseline -> null
        is Value.Keyword -> InlineSpanRing.VerticalShift(up = value.up)
        is Value.Length -> {
            // `em` against the member's own size: px when it has one, else a
            // factor of the parent's, which composeNested rescales.
            val px = value.px ?: sizePx?.let { it * value.em!! }
            val em = if (px == null) value.em!! * (sizeEm ?: 1f) else null
            val amount = px ?: em!!
            if (amount == 0f) null
            else InlineSpanRing.VerticalShift(up = amount > 0f, lengthPx = px, lengthEm = em)
        }
    }
}
