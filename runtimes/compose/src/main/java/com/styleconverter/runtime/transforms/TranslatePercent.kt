package com.styleconverter.runtime.transforms

// Wave 56 (lane L10, U3) — percentages inside a `transform: translate…()`
// list. css-transforms-1 §8: they refer to the element's own reference box.
// The converter ships them as `{"original":{"v":100,"u":"PERCENT"}}` with no
// `px`, which the list reader took for 0. (The `translate` LONGHAND has its
// own wire and always carried the fraction — TranslateLonghandWire.)
//
// THIS FILE IS A TWIN of StyleEngine/transforms/TranslatePercent.swift.

import com.styleconverter.runtime.PropertyTracker
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull

object TranslatePercent {

    /** Breadcrumb for a percentage held back under `backdrop-filter`. */
    const val HELD_BACK_BREADCRUMB = "Transform[translate-percent-under-backdrop]"

    /**
     * May this element's list percentages be honoured? Not under a
     * `backdrop-filter`: the moved plate can reach past the page edge, where
     * the backdrop pass samples the capture canvas's margin instead of
     * mirroring the page (filter-effects/backdrop-filter-image-size-filter-
     * size-mismatch, the one carrier; replayed on iOS 0.9840 → 0.9732).
     */
    fun isAllowed(properties: List<Pair<String, JsonElement?>>): Boolean =
        properties.none { (type, data) ->
            // `backdrop-filter: none` is an empty list or a bare keyword.
            type == "BackdropFilter" && (data as? JsonArray)?.isNotEmpty() == true
        }

    /** The percentage of one translate component as a fraction, else 0. */
    fun fraction(component: JsonElement?, allowed: Boolean): Float {
        // `{"px": n}` (and anything that is not an object) is a length.
        val original = (component as? JsonObject)?.get("original") as? JsonObject ?: return 0f
        // Other relative units need a basis the extractor does not have;
        // extractDp already read whatever the converter resolved for them.
        if ((original["u"] as? JsonPrimitive)?.contentOrNull?.uppercase() != "PERCENT") return 0f
        val value = (original["v"] as? JsonPrimitive)?.floatOrNull ?: return 0f
        if (!allowed) {
            PropertyTracker.markUnhandled(HELD_BACK_BREADCRUMB)
            return 0f
        }
        return value / 100f
    }
}
