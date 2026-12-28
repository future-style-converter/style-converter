package com.styleconverter.runtime.color

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import com.styleconverter.runtime.borders.radius.BorderRadiusConfig
import com.styleconverter.runtime.borders.radius.EdgeBands
import com.styleconverter.runtime.borders.radius.RoundedBox
import com.styleconverter.runtime.borders.radius.clipToBox
import com.styleconverter.runtime.scrolling.OverflowBehavior
import com.styleconverter.runtime.scrolling.OverflowExtractor
import kotlinx.serialization.json.JsonElement

/**
 * The background PAINTING area when it is smaller than the border box (css-backgrounds-3 §2.4).
 * Twin of iOS `StyleEngine/background/BackgroundClipBox.swift`.
 */
internal object BackgroundClipBox {

    /**
     * §2.5: with `background-attachment: local` on a scroll container the background scrolls with
     * the content, so it is painted on the scrolled area, which ends at the PADDING edge. WPT
     * css-backgrounds/background-attachment-local/attachment-local-clipping-color-4 shows the
     * page through the gap of a double border where the border box would have been filled.
     */
    fun localEndsAtPaddingBox(
        attachment: BackgroundAttachment, properties: List<Pair<String, JsonElement?>>,
    ): Boolean {
        if (attachment != BackgroundAttachment.LOCAL) return false
        val overflow = OverflowExtractor.extractOverflowConfig(properties)
        // `visible` and `clip` do not make a scroll container (css-overflow-3 §3.1).
        return listOf(overflow.usedOverflowX, overflow.usedOverflowY)
            .any { it != OverflowBehavior.VISIBLE && it != OverflowBehavior.CLIP }
    }

    /**
     * The fill of [color], cut to the box [insets] inside the border box, whose corners curve by
     * [radius] less the band outside them (§4.2). One draw step of its own: a border ring that
     * follows in the chain is outside this box and must not be cut (WPT
     * css-backgrounds/background-clip-padding-box-with-border-radius-002).
     */
    fun fill(modifier: Modifier, color: Color, insets: BackgroundClipInsets, radius: BorderRadiusConfig): Modifier =
        modifier.drawBehind { within(this, insets, radius) { drawRect(color) } }

    /** What [draw] paints, cut to that box. */
    fun within(scope: DrawScope, insets: BackgroundClipInsets, radius: BorderRadiusConfig, draw: () -> Unit) = with(scope) {
        val box = RoundedBox.borderBox(size, radius, this, layoutDirection).inset(EdgeBands(
            insets.top.toPx(), insets.right.toPx(), insets.bottom.toPx(), insets.left.toPx()))
        clipToBox(box) { draw() }
    }

    /**
     * Adds [layers] (draw modifiers only) with their paint cut to the box [insets] inside the
     * border box, whose corners curve by [radius] less the band outside them (§4.2). The cut
     * starts in a node outside the layers and ends in one inside them, before the content draws.
     * Only for a box that clips its overflow: its border is painted outside these nodes.
     */
    fun clipped(
        modifier: Modifier, insets: BackgroundClipInsets, radius: BorderRadiusConfig,
        layers: (Modifier) -> Modifier,
    ): Modifier = layers(modifier.drawWithContent {
        val box = RoundedBox.borderBox(size, radius, this, layoutDirection).inset(EdgeBands(
            insets.top.toPx(), insets.right.toPx(), insets.bottom.toPx(), insets.left.toPx()))
        drawIntoCanvas { canvas ->
            canvas.save()
            if (box.corners.isSquare) canvas.clipRect(box.rect)
            else for (part in box.parts()) canvas.clipPath(Path().apply { addRoundRect(part) })
        }
        drawContent()
    }).drawWithContent {
        drawIntoCanvas { it.restore() }
        drawContent()
    }
}
