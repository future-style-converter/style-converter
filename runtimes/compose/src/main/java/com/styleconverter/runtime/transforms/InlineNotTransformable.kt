package com.styleconverter.runtime.transforms

// Wave 58 (lane L32, U1) — css-transforms-1 §2 "transformable element": a
// non-replaced inline box is NOT transformable, so `transform` and the three
// individual transform properties have no effect on it. Carrier:
// css-transforms/css-transforms-3d-on-anonymous-block-001, whose
// `<span style="transform: rotateX(90deg)">Test</span>` was turned edge-on and
// its line of text vanished. Twin: InlineNotTransformable.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.position.InlineTagShrinkToFit

object InlineNotTransformable {

    /** `transform` and css-transforms-2 §5's individual transform properties. */
    private val TRANSFORM_TYPES = setOf("Transform", "Rotate", "Scale", "Translate")

    /**
     * [properties] without the transform declarations when [component] is a
     * non-replaced inline box; the SAME list otherwise (identity for every
     * element this rule does not concern).
     */
    fun strip(component: IRComponent, properties: List<IRProperty>): List<IRProperty> {
        // Cheap exit first: almost no element carries a transform.
        if (properties.none { it.type in TRANSFORM_TYPES }) return properties
        if (!isNonReplacedInline(component, properties)) return properties
        return properties.filterNot { it.type in TRANSFORM_TYPES }
    }

    /**
     * Inline by declaration or by tag (the tag list holds no replaced
     * element), and not blockified by its own properties (css-display-3
     * §2.7: absolute positioning and floating compute `display` to block).
     * LIMIT: blockification by the PARENT (a flex or grid item) is not
     * visible from here; the corpus has no transformed inline tag under a
     * flex or grid container (wave-58 census), and the converter writes the
     * computed display for the ones it resolves.
     */
    internal fun isNonReplacedInline(component: IRComponent, properties: List<IRProperty>): Boolean {
        if (!InlineTagShrinkToFit.isInlineLevel(component)) return false
        // Last declaration wins, the order the cascade leaves in the list.
        fun keyword(type: String): String? =
            ValueExtractors.extractKeyword(properties.lastOrNull { it.type == type }?.data)?.uppercase()
        val position = keyword("Position")
        if (position == "ABSOLUTE" || position == "FIXED") return false
        val float = keyword("Float")
        if (float != null && float != "NONE") return false
        return true
    }
}
