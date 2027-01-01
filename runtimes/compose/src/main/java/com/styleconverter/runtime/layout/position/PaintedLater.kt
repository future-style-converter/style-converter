package com.styleconverter.runtime.layout.position

// Wave 62 — a box of the flow that is painted after absolute boxes of its host
// (PaintSequence). It is laid out and measured where it stands; what it draws goes into a
// recording, which the layer of the host draws at its turn. A box that is no node of its
// own (a phrase drawn by its line) records nothing and stays where the line paints it.
//
// SwiftUI twin: PaintedLater.swift.

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced

/** The boxes [ids] of one host's flow, with what they drew. [outer]: those a host further out draws, which knows their turn among more boxes. */
internal class PaintedLater(val ids: Set<String>, private val outer: PaintedLater? = null, isShown: Boolean = true) {

    /** Until somebody draws the recordings, a box draws itself: it must not vanish on a way through the renderer without a layer. */
    private var isShown by mutableStateOf(isShown)
    fun show() { isShown = true }

    private class Drawn(val layer: GraphicsLayer, val at: LayoutCoordinates)

    /** By the part of the box: a cell on tracks is drawn in several nodes (StickyTracks), any other box in one. */
    private val drawn = ids.associateWith { mutableStateMapOf<Int, Drawn>() }

    /** Who draws box [id] later, or null when it is painted where it stands. */
    fun of(id: String): PaintedLater? = if (id in ids) this else outer?.of(id)

    /** The same with [outer] for the boxes that are not its own. */
    fun within(outer: PaintedLater?): PaintedLater = if (outer == null) this else PaintedLater(ids, outer)

    /** For the box itself: draws into the recording instead of the page. */
    @Composable
    fun recording(id: String, part: Int = 0): Modifier {
        val layer = rememberGraphicsLayer()
        val parts = drawn.getValue(id)
        return Modifier
            .onPlaced { parts[part] = Drawn(layer, it) }
            .drawWithContent { if (isShown) layer.record { this@drawWithContent.drawContent() } else drawContent() }
    }

    /** The node of the host's layer that shows box [id]; it has no size, and Compose draws beyond it. */
    @Composable
    fun Replay(id: String) {
        val here = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<LayoutCoordinates?>(null, androidx.compose.runtime.neverEqualPolicy()) }
        Spacer(Modifier.onPlaced { here.value = it }.drawBehind {
            here.value?.takeIf { it.isAttached }?.let { replay(id, it) }
        })
    }

    /** Draws box [id] in a node that stands at [from]. */
    fun DrawScope.replay(id: String, from: LayoutCoordinates) {
        val parts = drawn.getValue(id)
        parts.keys.sorted().forEach { part ->
            val box = parts[part]?.takeIf { it.at.isAttached } ?: return@forEach
            val by = from.localPositionOf(box.at, Offset.Zero)
            translate(by.x, by.y) { drawLayer(box.layer) }
        }
    }

    companion object {
        val Local = compositionLocalOf<PaintedLater?> { null }
    }
}
