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

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.position.PercentInsetResolve
import com.styleconverter.runtime.core.variables.SideShare
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull

object TranslatePercent {

    /** The percentage of one translate component as a fraction, else 0. */
    fun fraction(component: JsonElement?): Float {
        if (text(component) != null) return 1f            // of the side that the text counts from
        share(component)?.let { return it.first }
        // `{"px": n}` (and anything that is not an object) is a length.
        val original = (component as? JsonObject)?.get("original") as? JsonObject ?: return 0f
        // Other relative units need a basis the extractor does not have;
        // extractDp already read whatever the converter resolved for them.
        if ((original["u"] as? JsonPrimitive)?.contentOrNull?.uppercase() != "PERCENT") return 0f
        val value = (original["v"] as? JsonPrimitive)?.floatOrNull ?: return 0f
        return value / 100f
    }

    /** Wave 61: `calc(100% - 1em)` moves by a part of the box and by pixels; null for every other component. */
    fun share(component: JsonElement?): Pair<Float, Dp>? =
        PercentInsetResolve.split(component)?.let { (percent, px) -> percent / 100f to px.dp }

    /**
     * Wave 61: a component that is no sum of a share and pixels, `clamp(2ch, 50%, 6ch)`. It moves by
     * [moved] once the box is known; null for every other component.
     */
    fun text(component: JsonElement?): String? =
        SideShare.readable((component as? JsonObject)?.takeIf { it["expr"] != null })?.takeIf { '%' in it && share(component) == null }

    /** Device pixels of a component: its length, and its [fraction] of [side] or what [text] says there. */
    fun moved(length: Dp?, fraction: Float?, text: String?, side: Float, density: Float): Float {
        val whole = side * (fraction ?: 0f)
        return (length?.value ?: 0f) * density + (text?.let { SideShare(0f, it).px(whole, density) } ?: whole)
    }

    /** The pixels of one translate component. */
    fun pixels(component: JsonElement?): Dp = share(component)?.second ?: component?.let { ValueExtractors.extractDp(it) } ?: 0.dp
}
