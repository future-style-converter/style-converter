package com.styleconverter.runtime.effects.filter

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.styleconverter.runtime.effects.shadow.ShadowData

/**
 * Wave 63: where the out-of-flow boxes in a box with a filter stand. A menu under a header throws its part of the header's
 * `drop-shadow()` (filter-effects-1 §5: the filter works on the element with all its descendants), and in a layer of its own
 * the canvas ends with the header ([DropShadowLayerNode]). So the boxes say it themselves, and the shadow's texture is as
 * large as they need, not as large as a window all around.
 *
 * @param outer the one of a box with a filter further up: what is placed in this box is in that one too.
 */
class PlacedReach internal constructor(private val outer: PlacedReach? = null) {

    /** [rect] only tells that the box moved; what counts is asked at drawing, for a parent may have moved without a word. */
    private data class Placed(val at: LayoutCoordinates, val rect: Rect, val ink: Dp)

    private val placed = mutableStateMapOf<String, Placed>()
    private var box: LayoutCoordinates? = null

    /** On the box with the filter, where its shadow is drawn. */
    internal val onBox: Modifier = Modifier.onPlaced { box = it }

    /** On the border box of the out-of-flow component [id], whose own shadows reach [ink] beyond it. */
    internal fun on(id: String, ink: Dp): Modifier = Modifier.onPlaced { see(id, it, ink) }

    private fun see(id: String, at: LayoutCoordinates, ink: Dp) {
        rect(at)?.let { Placed(at, it, ink) }?.let { if (placed[id] != it) placed[id] = it }
        outer?.see(id, at, ink)
    }

    private fun rect(at: LayoutCoordinates): Rect? =
        box?.takeIf { it.isAttached && at.isAttached }?.localBoundingBoxOf(at, clipBounds = false)

    /** The rectangles of all of them in the space of the box, in px. */
    internal fun rects(density: Float): List<Rect> = placed.values.mapNotNull { rect(it.at)?.inflate(it.ink.value * density) }

    internal companion object {
        /** The nearest box with a filter round this place. */
        val Local = compositionLocalOf<PlacedReach?> { null }

        /** How far [shadows] are seen beyond their box. */
        fun ink(shadows: List<ShadowData>): Dp = shadows.filterNot { it.inset }.maxOfOrNull {
            max(max(it.offsetX, -it.offsetX), max(it.offsetY, -it.offsetY)) + it.blurRadius + it.spreadRadius }?.coerceAtLeast(0.dp) ?: 0.dp
    }
}
