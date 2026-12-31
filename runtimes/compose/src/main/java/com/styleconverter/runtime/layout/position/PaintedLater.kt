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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced

/** The boxes [ids] of one host's flow, with what they drew. */
internal class PaintedLater(val ids: Set<String>) {

    private class Drawn(val layer: GraphicsLayer, val at: LayoutCoordinates)

    private val drawn = mutableStateMapOf<String, Drawn>()

    /** For the box itself: draws into the recording instead of the page. */
    @Composable
    fun recording(id: String): Modifier {
        val layer = rememberGraphicsLayer()
        return Modifier
            .onPlaced { drawn[id] = Drawn(layer, it) }
            .drawWithContent { layer.record { this@drawWithContent.drawContent() } }
    }

    /** The node of the host's layer that shows box [id]; it has no size, and Compose draws beyond it. */
    @Composable
    fun Replay(id: String) {
        val here = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<LayoutCoordinates?>(null, androidx.compose.runtime.neverEqualPolicy()) }
        Spacer(Modifier.onPlaced { here.value = it }.drawBehind {
            val box = drawn[id]?.takeIf { it.at.isAttached } ?: return@drawBehind
            val from = here.value?.takeIf { it.isAttached } ?: return@drawBehind
            val by = from.localPositionOf(box.at, Offset.Zero)
            translate(by.x, by.y) { drawLayer(box.layer) }
        })
    }

    companion object {
        val Local = compositionLocalOf<PaintedLater?> { null }
    }
}
