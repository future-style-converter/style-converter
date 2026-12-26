package com.styleconverter.runtime.transforms

// Wave 56 (lane L10, U3) — percentages inside a `transform: translate…()`
// list. css-transforms-1 §8: they refer to the element's own reference box.
// The converter ships them as `{"original":{"v":100,"u":"PERCENT"}}` with no
// `px`, which the list reader took for 0. (The `translate` LONGHAND has its
// own wire and always carried the fraction — TranslateLonghandWire.)
// Held back under a `backdrop-filter` until wave 59, when the backdrop learned
// where the page ends (BackdropSampleGeometry.sample, framePx).
//
// THIS FILE IS A TWIN of StyleEngine/transforms/TranslatePercent.swift.

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull

object TranslatePercent {

    /** The percentage of one translate component as a fraction, else 0. */
    fun fraction(component: JsonElement?): Float {
        // `{"px": n}` (and anything that is not an object) is a length.
        val original = (component as? JsonObject)?.get("original") as? JsonObject ?: return 0f
        // Other relative units need a basis the extractor does not have;
        // extractDp already read whatever the converter resolved for them.
        if ((original["u"] as? JsonPrimitive)?.contentOrNull?.uppercase() != "PERCENT") return 0f
        val value = (original["v"] as? JsonPrimitive)?.floatOrNull ?: return 0f
        return value / 100f
    }
}
