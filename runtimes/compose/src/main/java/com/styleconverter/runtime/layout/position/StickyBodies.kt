package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.variables.LengthShare
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull

/** Wave 63: the box the top-level blocks may not leave, as far as the body says it (its `min-height` is in the layout already). */
internal object StickyBodies {
    fun of(body: IRComponent?, window: LengthShare.Page): StickyBody {
        fun px(type: String) = body?.properties?.lastOrNull { it.type == type }?.data?.let(ValueExtractors::extractDp)?.value ?: 0f
        fun edge(side: String) = px("Padding$side") + if (hasLine(body, side)) px("Border${side}Width") else 0f
        val edges = edge("Top") + edge("Bottom")
        val inside = (body?.properties?.lastOrNull { it.type == "BoxSizing" }?.data as? JsonPrimitive)?.contentOrNull?.uppercase().orEmpty().contains("CONTENT")
        // Like the reference pages: border-box unless it says otherwise (StylePageOwnedBody).
        val height = height(body, window)?.let { if (inside) it else maxOf(0f, it - edges) }
        // The margins of items do not leave a flex box or a grid (css-flexbox-1 §4.2, css-grid-2 §6.4).
        val open = body == null || !AncestorLift.hasItems(body)
        return StickyBody(height, leavesTop = open && edge("Top") == 0f, leavesBottom = open && edge("Bottom") == 0f)
    }

    private fun hasLine(body: IRComponent?, side: String) =
        ValueExtractors.extractKeyword(body?.properties?.lastOrNull { it.type == "Border${side}Style" }?.data)?.uppercase().let { it != null && it != "NONE" && it != "HIDDEN" }

    /** px and page units. A percentage counts from `html`, which the document does not have: then the body is as long as its content. */
    private fun height(body: IRComponent?, window: LengthShare.Page): Float? {
        val data = body?.properties?.lastOrNull { it.type == "Height" || it.type == "BlockSize" }?.data as? JsonObject ?: return null
        (data["px"] as? JsonPrimitive)?.floatOrNull?.let { return it }
        val written = data["original"] as? JsonObject ?: return null
        val unit = (written["u"] as? JsonPrimitive)?.contentOrNull?.lowercase()?.takeIf { it != "percent" } ?: return null
        return LengthShare.px("${(written["v"] as? JsonPrimitive)?.floatOrNull ?: return null}$unit", 0f, window)
    }
}
