// StylePageOwnedBody.kt
// Page — wave 60: one owner for the body's padding and minimum height.
//
// The converter writes the body as an empty component and the page's blocks as
// its SIBLINGS. The sheet pads the flow by the body's padding, but the empty
// component was still drawn as the first block with that padding and with its
// minimum height: `body { padding: 10px }` put 20 px too much above the page,
// `min-height: 100vh` a whole empty screen. The margin has had one owner since
// wave 52 (`withCanvasOwnedBodyMargin`); this is the same rule for the rest of
// the body's box. Twin: SwiftUI StylePageOwnedBody.swift.
package com.styleconverter.runtime.page

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

private val PADDING_SIDES = setOf("PaddingTop", "PaddingRight", "PaddingBottom", "PaddingLeft")
private val MIN_HEIGHTS = setOf("MinHeight", "MinBlockSize")

/** On a page all four are the visible height: it has no bars that come and go. */
private val VIEWPORT_UNITS = setOf("VH", "SVH", "LVH", "DVH")

/**
 * The body when the sheet draws its box: an empty component that stands for the
 * box round its siblings. A body with children, text, generated text or a
 * height of its own is a real box and keeps everything.
 */
private val StylePageRoots.ownedBody: IRComponent?
    get() = roots.firstOrNull { it.role == "body-root" }?.takeIf(::standsForItsSiblings)

internal fun standsForItsSiblings(body: IRComponent): Boolean {
    if (!body.children.isNullOrEmpty() || !body._text.isNullOrEmpty()) return false
    // `*::before { box-sizing: … }` reaches the body too, but makes no box.
    val generates = listOf("before", "after").any { box ->
        ((body.pseudos?.get(box) as? JsonObject)?.get("properties") as? JsonObject)?.containsKey("content") == true
    }
    return !generates && body.properties.none {
        (it.type == "Height" || it.type == "BlockSize") &&
            (it.data as? JsonPrimitive)?.contentOrNull?.lowercase() != "auto"
    }
}

/**
 * [stacked] with the body's box left to the sheet: without the padding sides
 * [resolveComposedCanvasPadding] could read, and without its minimum height. A
 * side it could not read stays on the component, as an unread margin does. The
 * same list when there is nothing to take off.
 */
internal fun StylePageRoots.withCanvasOwnedBodyBox(stacked: List<IRComponent>): List<IRComponent> {
    val body = ownedBody ?: return stacked
    logUnresolved(body)
    if (body.properties.none(::isOwned)) return stacked
    return stacked.map { root ->
        if (root.role != "body-root") root else root.copy(properties = root.properties.filterNot(::isOwned))
    }
}

/**
 * The minimum height of the body's box, null when there is none.
 * [viewportHeight] is the FIXED viewport's. In a test picture (null) a `vh`
 * value is ignored: there the viewport is measured from the page itself, which
 * would push itself longer.
 */
internal fun StylePageRoots.bodyMinHeight(viewportHeight: Dp?): Dp? {
    val body = ownedBody ?: return null
    val data = body.properties.lastOrNull { it.type in MIN_HEIGHTS }?.data ?: return null
    px(data)?.let { return maxOf(0f, it).dp }
    val share = viewportShare(data) ?: return null
    return viewportHeight?.let { maxOf(0.dp, it * (share / 100f)) }
}

/**
 * In a test picture the body counts as `border-box`, like the reference pages, unless it says `content-box` (the rule
 * of [resolveComposedCanvasBodyWidthPx]). On a page (wave 64) the initial value counts, `content-box` (css-sizing-3
 * §3.3): `body { padding: 20px; min-height: 100vh }` is 40px higher than the screen.
 */
internal fun StylePageRoots.bodyIsContentBox(onPage: Boolean): Boolean {
    val sizing = (ownedBody?.properties?.lastOrNull { it.type == "BoxSizing" }?.data as? JsonPrimitive)
        ?.contentOrNull?.uppercase().orEmpty()
    return if (onPage) !sizing.contains("BORDER") else sizing.contains("CONTENT")
}

// ── reading the wire ─────────────────────────────────────────────────────────

/** What the sheet has spent: exactly the padding its resolver reads, and always the minimum height. */
private fun isOwned(property: IRProperty): Boolean =
    property.type in MIN_HEIGHTS || property.type in PADDING_SIDES && ValueExtractors.extractDp(property.data) != null

/** The two absolute shapes of the wire. */
private fun px(data: JsonElement): Float? {
    val length = data as? JsonObject ?: return null
    return ((length["px"] ?: (length["original"] as? JsonObject)?.get("px")) as? JsonPrimitive)?.doubleOrNull?.toFloat()
}

/** N of `N vh`. */
private fun viewportShare(data: JsonElement): Float? {
    val original = (data as? JsonObject)?.get("original") as? JsonObject ?: return null
    if ((original["u"] as? JsonPrimitive)?.contentOrNull?.uppercase() !in VIEWPORT_UNITS) return null
    return (original["v"] as? JsonPrimitive)?.doubleOrNull?.toFloat()
}

private fun logUnresolved(body: IRComponent) {
    val unread = body.properties.filter {
        it.type in PADDING_SIDES && !isOwned(it) ||
            it.type in MIN_HEIGHTS && px(it.data) == null && viewportShare(it.data) == null
    }
    if (unread.isEmpty()) return
    PropertyTracker.logOnce(
        key = "page.body-box-unresolved:${body.id}",
        message = "page.body-box-unresolved: ${unread.joinToString { it.type }} of the body is not a plain px value; the page cannot use it",
    )
}
