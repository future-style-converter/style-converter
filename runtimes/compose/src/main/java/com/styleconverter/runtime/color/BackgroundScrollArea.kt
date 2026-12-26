package com.styleconverter.runtime.color

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.scrolling.OverflowBehavior
import com.styleconverter.runtime.scrolling.OverflowExtractor
import com.styleconverter.runtime.spacing.PaddingExtractor
import kotlin.math.max
import kotlinx.serialization.json.JsonElement

/**
 * What a box scrolls, for `background-attachment: local`.
 *
 * css-backgrounds-3 §2.4: a `local` image is fixed to the element's contents, so
 * its positioning area is the whole scrollable content, not the box on screen.
 * WPT css-backgrounds/background-attachment-350 holds two 100px lines in a 100px
 * box: its `right bottom` image stands on the second line, out of sight; sized
 * against the box it covered the first one.
 *
 * Height only: a line wraps at the box's width, so content is rarely wider.
 * Twin of iOS `StyleEngine/background/BackgroundScrollArea.swift`.
 *
 * @param paddingPx top plus bottom padding, the band between the content and the box.
 */
class BackgroundScrollArea(private val paddingPx: Float) {

    /** Natural height of the content (px), known once the box is laid out. */
    private var contentPx by mutableFloatStateOf(0f)

    /** How much further down than a [boxPx] tall box the scrolled content reaches. */
    fun below(boxPx: Float, density: Float): Float = max(0f, contentPx + paddingPx * density - boxPx)

    /** Innermost layout step of the box: asks the content for its height. */
    fun probe(chain: Modifier): Modifier = chain.layout { content, constraints ->
        // Content that is composed during layout has no such answer: it keeps the box.
        contentPx = try {
            content.minIntrinsicHeight(constraints.maxWidth).toFloat()
        } catch (_: IllegalStateException) { 0f }
        val placed = content.measure(constraints)
        layout(placed.width, placed.height) { placed.place(0, 0) }
    }

    companion object {
        /** The box's scroll area, or null when it is no scroll container (then `local` is `scroll`). */
        fun of(properties: List<Pair<String, JsonElement?>>): BackgroundScrollArea? {
            if (OverflowExtractor.extractOverflowConfig(properties).usedOverflowY !in SCROLLS) return null
            val padding = PaddingExtractor.extract(properties).resolve(isRtl = false)
            fun px(v: LengthValue?): Float = (v as? LengthValue.Exact)?.px?.toFloat() ?: 0f
            return BackgroundScrollArea(px(padding.top) + px(padding.bottom))
        }

        /** css-overflow-3 §3.1: these make a scroll container, `clip` does not. */
        private val SCROLLS = setOf(OverflowBehavior.HIDDEN, OverflowBehavior.SCROLL, OverflowBehavior.AUTO)
    }
}
