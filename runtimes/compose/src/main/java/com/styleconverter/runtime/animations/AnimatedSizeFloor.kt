package com.styleconverter.runtime.animations

// Wave 56 (lane L11, U2-android-floor) — which axes got their size from an
// ANIMATION, and therefore keep web's 50×30 placeholder floor.
//
// ComponentRenderer used to ask "is the final property list a different object
// than the list before the animation step, and does it have a width the other
// lacked?". Since wave 18 a second step also appends sizes: AbsposInsetStretch
// writes the stretched size of an out-of-flow box. That size was mistaken for
// an animated one and floored: the four `left:0; right:0` boxes of css-flexbox/
// abspos/flexbox-abspos-child-002 painted 50×10 in their 10×10 container (iOS
// and web 10×10). So the question is asked of the animation step's own output,
// and this function never sees what later steps append.
//
// Compose only: iOS has no such floor.

import com.styleconverter.runtime.core.ir.IRProperty

internal object AnimatedSizeFloor {

    /** The axes to floor. */
    data class Axes(val width: Boolean, val height: Boolean) {
        /** False on the common path: no modifier is built at all. */
        val any: Boolean get() = width || height
    }

    private val NONE = Axes(width = false, height = false)

    /**
     * @param base the list that went INTO the keyframe step.
     * @param animated the list that came OUT of it — the same instance when no
     *   keyframe overlay ran, which is every static component.
     * @param verticalWm logical sizes swap physical axes in a vertical
     *   writing mode (css-logical-1 §4.1), as in the renderer's own tests.
     */
    fun axes(base: List<IRProperty>, animated: List<IRProperty>, verticalWm: Boolean): Axes {
        if (animated === base) return NONE
        val inline = listOf("InlineSize", "MinInlineSize")
        val block = listOf("BlockSize", "MinBlockSize")
        val widthTypes = listOf("Width", "MinWidth") + if (verticalWm) block else inline
        val heightTypes = listOf("Height", "MinHeight") + if (verticalWm) inline else block
        // Supplied by the animation = present after it and absent before it.
        fun supplied(types: List<String>) =
            animated.any { it.type in types } && base.none { it.type in types }
        return Axes(width = supplied(widthTypes), height = supplied(heightTypes))
    }
}
