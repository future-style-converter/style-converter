package com.styleconverter.runtime.page

import com.styleconverter.runtime.core.ir.IRComponent
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * True when a ROOT-LEVEL capture subject is absolutely/fixed positioned —
 * the standalone-capture out-of-flow contract above only applies to the
 * component the canvas hosts directly (children inside a tree render
 * through the runtime's positioned-container path instead).
 */
@StylePageCaptureApi
fun isOutOfFlowRoot(component: IRComponent): Boolean {
    return component.properties.any { p ->
        p.type == "Position" &&
            ((p.data as? JsonPrimitive)?.contentOrNull?.uppercase() in setOf("ABSOLUTE", "FIXED"))
    }
}

// IR inset property types per axis — the physical sides plus their
// LTR/horizontal-tb logical resolutions (the runtime's PositionExtractor maps
// InsetInlineStart→left, InsetBlockStart→top, … the same way), so a
// logical-inset fixture anchors identically to its physical twin.
private val HorizontalInsetTypes = setOf("Left", "Right", "InsetInlineStart", "InsetInlineEnd")
private val VerticalInsetTypes   = setOf("Top", "Bottom", "InsetBlockStart", "InsetBlockEnd")

/**
 * True when the out-of-flow capture subject declares ANY horizontal inset.
 * Per CSS 2.1 §10.3.7, `left`/`right` both `auto` keeps an absolutely
 * positioned box at its STATIC inline position, so the canvas must NOT back
 * out its padding on that axis. Presence-based approximation: an explicit
 * `left: auto` IR property would count as an inset here — accepted, since no
 * fixture declares an auto inset explicitly (Chromium treats it as all-auto).
 */
@StylePageCaptureApi
fun hasHorizontalInset(component: IRComponent): Boolean =
    component.properties.any { it.type in HorizontalInsetTypes }

/** Vertical twin of [hasHorizontalInset] (CSS 2.1 §10.6.4: `top`/`bottom`
 *  both `auto` → static block position) — same presence rule per axis. */
@StylePageCaptureApi
fun hasVerticalInset(component: IRComponent): Boolean =
    component.properties.any { it.type in VerticalInsetTypes }
