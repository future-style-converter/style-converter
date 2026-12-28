// StylePagePins.kt
// Page — wave 60: which `fixed` boxes stay on screen while an app's page
// scrolls. They lie in a layer over the scroller, so nothing is measured or
// drawn again while it moves. Twin: SwiftUI StylePagePins.swift.
package com.styleconverter.runtime.page

import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.effects.clip.rootCanvasClipShape
import com.styleconverter.runtime.layout.position.CanvasRootHoist
import com.styleconverter.runtime.layout.position.PositionExtractor
import com.styleconverter.runtime.layout.position.PositionType

internal object StylePagePins {

    /**
     * Is [box], one that the page lifts out of its flow (CanvasRootHoist), kept
     * on screen? Only `position: fixed` is, css-position-3 §2.1. A box behind
     * the page (`z-index` below 0) cannot lie in a layer in front of it.
     */
    fun isPinned(box: IRComponent): Boolean {
        val place = position(box)
        return place.type == PositionType.FIXED && place.zIndex >= 0f
    }

    /**
     * Can a page of these [roots] keep boxes on screen at all? Not with a clip
     * on the root: that one cuts the fixed boxes too (css-masking-1 §5), and it
     * scrolls with the page.
     */
    fun canPin(roots: List<IRComponent>): Boolean = rootCanvasClipShape(roots, 0.dp) == null

    /** Every `fixed` box of [roots] that scrolls with the page, although CSS says it stays. */
    fun notPinned(roots: List<IRComponent>, pagePins: Boolean): List<IRComponent> {
        val pinned = if (!pagePins || !canPin(roots)) emptySet() else
            CanvasRootHoist.collectCanvasHoisted(roots).filter(::isPinned).map { it.id }.toSet()
        return shown(roots).filter { position(it).type == PositionType.FIXED && it.id !in pinned }
    }

    fun position(box: IRComponent) =
        PositionExtractor.extractPositionConfig(box.properties.map { it.type to it.data })

    /** All boxes of [roots] that are not hidden by `display: none`. */
    fun shown(roots: List<IRComponent>): List<IRComponent> =
        roots.filterNot { it.properties.any(::isDisplayNone) }.flatMap { listOf(it) + shown(it.children.orEmpty()) }

    private fun isDisplayNone(property: com.styleconverter.runtime.core.ir.IRProperty): Boolean =
        property.type == "Display" && (property.data as? kotlinx.serialization.json.JsonPrimitive)?.content.equals("none", ignoreCase = true)
}
