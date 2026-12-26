package com.styleconverter.runtime.lists

// Wave 58 (L9 U5) — the `list-style-position: outside` marker of a box that is
// a list item by its OWN `display`, not by being an `<li>` in a list.
// Twin of SwiftUI StyleEngine/lists/OwnOutsideMarker.swift.
//
// css-lists-3 §3.1 gives a ::marker to every list-item box, and `outside` is the
// initial position (§3.5). Until now only the `inside` half was drawn
// (ListItemMarkerGate.rendersOwnLeadingMarker): the outside marker needs a slot
// before the item's border edge, and nothing gave it one. The reference of
// css-lists/change-list-style-position-002 shows a disc and a `1.` there, that of
// css-display/display-flow-root-list-item-001 five discs.
//
// The box is hung by the same code as an `<li>` (ComponentRenderer's
// RenderListItemMarker, ListMarkerOutsideHang). Two things differ: the hang wraps
// the item together with its own margin, so the marker is moved in by that margin;
// and without a text baseline the marker stands on the item's first content line,
// not on the top of the margin box. So it does in a multi-column item, whose first
// text may be in a later column (css-anchor-position/anchor-position-multicol-011).

import androidx.compose.runtime.compositionLocalOf
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

object OwnOutsideMarker {

    /**
     * Distances (CSS px) from the item's margin box to its border edge and first
     * content line; [onText] lets the marker follow the item's text baseline.
     */
    data class Insets(val start: Float, val top: Float, val onText: Boolean = true)

    /**
     * Where the marker of [component] hangs, or null when this file has nothing to draw.
     *
     * @param properties the inheritance-merged list (all `list-style-*` inherit).
     */
    fun insetsFor(component: IRComponent, properties: List<IRProperty>, rtl: Boolean): Insets? {
        val own = properties.map { it.type to it.data }
        if (!ListItemMarkerGate.hangsOwnMarker(component._tag, own)) return null
        // `::marker { content: … }`: `none` generates no box (css-lists-3 §3.2); a
        // string would replace the text, which no path here can paint.
        // TODO: paint an authored ::marker content string.
        val marker = (component.pseudos?.get("marker") as? JsonObject)?.get("properties") as? JsonObject
        val content = (marker?.get("content") as? JsonPrimitive)?.contentOrNull
        if (content != null && content.trim() != "normal") return if (content.trim() == "none") null else refused("content")
        // `all` resets what comes before it, and the natives do not apply it, so
        // the `display` read above may not be the used one.
        if (component.properties.any { it.type == "All" }) return refused("all")
        // The item's own clip cuts off everything outside its padding box, marker included.
        if (component.properties.any { it.type in OVERFLOW && !isVisible(it) }) return null
        // TODO: an out-of-flow item is placed by its insets on another path.
        if (ComponentRenderer.isOutOfFlowChild(component.properties)) return refused("out-of-flow")
        // An auto margin is only known after layout; do not guess the border edge.
        val startSide = if (rtl) "MarginRight" else "MarginLeft"
        val start = px(component, startSide) ?: return refused(startSide)
        val top = listOf("MarginTop", "BorderTopWidth", "PaddingTop").map { px(component, it) ?: return refused(it) }
        return Insets(start, top.sum(), onText = !isMulticol(component))
    }

    /** No marker although CSS has one; [why] names what is not covered here. */
    private fun refused(why: String): Insets? {
        PropertyTracker.markUnhandled("OwnOutsideMarker::$why")
        return null
    }

    /** Does [component] set up columns (css-multicol-1 §3)? */
    private fun isMulticol(component: IRComponent): Boolean = component.properties.any {
        it.type in COLUMNS && ValueExtractors.extractKeyword(it.data)?.uppercase() != "AUTO"
    }

    private val COLUMNS = setOf("ColumnCount", "ColumnWidth")

    /** The last declared px of [type]; 0 when undeclared, null when it is not a px length. */
    private fun px(component: IRComponent, type: String): Float? {
        val data = component.properties.lastOrNull { it.type == type }?.data ?: return 0f
        return ValueExtractors.extractDp(data)?.value
    }

    private val OVERFLOW = setOf("OverflowX", "OverflowY", "OverflowInline", "OverflowBlock")

    private fun isVisible(p: IRProperty) =
        ValueExtractors.extractKeyword(p.data)?.uppercase() == "VISIBLE"
}

/** The id of the item whose own marker is being hung: its own render must not hang it again. */
val LocalHungOwnMarker = compositionLocalOf<String?> { null }
