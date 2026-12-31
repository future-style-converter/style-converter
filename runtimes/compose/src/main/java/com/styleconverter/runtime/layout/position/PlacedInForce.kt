package com.styleconverter.runtime.layout.position

// Wave 62 — what holds right now for the place of a box: media blocks and animations.
//
// Which box contains an absolute one is asked of the whole tree (AncestorLift, AbsoluteMount),
// before a component resolves its own `@media` blocks. `@media (max-width: 600px) { .close
// { position: static } }` was therefore unheard on the very screens it is written for. Here
// the active blocks are laid over the base for the declarations that place a box; the
// renderer lays them over once more, which changes nothing.
//
// An animation is no declaration, but it bears on the boxes below: one that moves its box
// makes it their containing block (css-animations-1 §4, css-transforms-1 §3), one that fades
// it fades them too.
//
// SwiftUI twin: PlacedInForce.swift.

import com.styleconverter.runtime.animations.AnimationExtractor
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRKeyframeStop
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.states.DynamicStyleResolver

/** [holds] answers a media query, [keyframes] are those of the document, [around] is what the host inherits. */
class PlacedInForce(
    private val keyframes: Map<String, List<IRKeyframeStop>> = emptyMap(),
    val around: List<IRProperty> = emptyList(),
    private val holds: (String) -> Boolean = { false },
) {
    /** [c] with what its active blocks say about its place; the same instance when they say nothing new. */
    fun of(c: IRComponent): IRComponent {
        val held = c.media.filter { block -> block.properties.any { it.type in PLACING } && holds(block.query) }
        if (held.isEmpty()) return c
        val merged = held.fold(c.properties) { all, block -> DynamicStyleResolver.overlay(all, block.properties.filter { it.type in PLACING }) }
        return if (merged == c.properties) c else c.copy(properties = merged)
    }

    /** [c] and everything in it. */
    fun tree(c: IRComponent): IRComponent {
        val own = of(c)
        val inside = own.children?.map(::tree) ?: return own
        return if (inside.indices.all { inside[it] === own.children[it] }) own else own.copy(children = inside)
    }

    private fun animated(c: IRComponent): Set<String> {
        if (keyframes.isEmpty() || c.properties.none { it.type == "AnimationName" }) return emptySet()
        return AnimationExtractor.extractAnimationConfig(c.properties.map { it.type to it.data }).names
            .flatMap { (keyframes[it] ?: keyframes[it.lowercase()]).orEmpty() }.flatMapTo(HashSet()) { stop -> stop.properties.map { it.type } }
    }

    /** Does an animation of [c] make it a containing block? */
    fun moves(c: IRComponent): Boolean = animated(c).any { it in MOVING }

    /** Does an animation of [c] change how much of it is seen? */
    fun fades(c: IRComponent): Boolean = "Opacity" in animated(c)

    companion object {
        /**
         * The boxes of a page as they are placed on this surface. CanvasRootHoist picks the boxes that leave the page from
         * the whole tree, and each box asks again when its turn comes: with a `position` in a media block the two would
         * disagree, and the box be drawn twice or not at all.
         */
        fun page(roots: List<IRComponent>, surface: Float, dark: Boolean): List<IRComponent> {
            val force = PlacedInForce { com.styleconverter.runtime.core.media.MediaBucketEvaluator.evaluate(it, surface, dark) }
            return roots.map(force::tree)
        }

        private val MOVING = setOf("Transform", "Translate", "Rotate", "Scale", "Perspective", "Filter", "BackdropFilter")

        /** What AncestorLift, AbsoluteMount and PaintedItem read of a box. */
        private val PLACING = MOVING + setOf("Position", "Top", "Right", "Bottom", "Left",
            "InsetBlockStart", "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd",
            "Display", "Opacity", "ZIndex", "WillChange", "Contain", "ClipPath", "MaskImage", "MixBlendMode",
            "Overflow", "OverflowX", "OverflowY", "ColumnCount", "ColumnWidth", "ColumnSpan",
            "Width", "Height", "InlineSize", "BlockSize", "MinWidth", "MaxWidth", "MinHeight", "MaxHeight",
            "FlexDirection", "JustifyContent", "AlignItems", "AlignSelf", "JustifySelf", "JustifyItems")
    }
}
