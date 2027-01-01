package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.ContentsUnboxing
import com.styleconverter.runtime.layout.KnownFloatContext
import com.styleconverter.runtime.scrolling.OverflowBehavior

/**
 * Wave 63: whose visible part a sticky box stays in: that of the nearest scroll container
 * (css-position-3 §3.4, css-overflow-3 §3.1). Nearest along the containing blocks: a static `overflow: hidden` round an absolute
 * panel that counts from further out neither clips nor scrolls that panel, and so not what sticks in it. Pure. Twin: SwiftUI StickyScroller.swift.
 */
internal sealed interface StickyScroller {
    /** The page, which scrolls. */
    data object Page : StickyScroller

    /** The page's window, which stays where it is: for what lies in a `fixed` box that is kept on screen. */
    data object Window : StickyScroller

    /** The content box of the component [id]. */
    data class Area(val id: String) : StickyScroller

    companion object {
        /**
         * @param around the ancestors of the box, from the page inwards.
         * @param pinned the ids of the boxes that stay on screen (StylePagePins).
         * @param moves does an animation move the box? Then it holds what is in it, like a transform.
         */
        fun of(around: List<IRComponent>, pinned: Set<String>, moves: (IRComponent) -> Boolean = { false }): StickyScroller {
            // What the box looked at last is held by: it may lie far out of the boxes round it (css-position-3 §2.1).
            var held: ((IRComponent) -> Boolean)? = null
            fun holdsFixed(c: IRComponent) = OutOfFlowContainingBlock.establishes(c.properties) || TransformContainingBlock.establishes(c.properties) || moves(c)
            fun holdsAbsolute(c: IRComponent) = KnownFloatContext.keyword(c, "Position") in POSITIONED || holdsFixed(c)
            around.asReversed().forEach { c ->
                if (ContentsUnboxing.isDisplayContents(c.properties)) return@forEach
                if (held?.invoke(c) == false) return@forEach
                held = null
                if (!InlineTagShrinkToFit.isInlineLevel(c) && scrolls(c)) return Area(c.id)
                if (c.id in pinned) return Window
                when (KnownFloatContext.keyword(c, "Position")) {
                    "ABSOLUTE" -> held = ::holdsAbsolute
                    "FIXED" -> held = ::holdsFixed
                }
            }
            return Page
        }

        private val POSITIONED = setOf("RELATIVE", "ABSOLUTE", "FIXED", "STICKY")

        /** `hidden` scrolls too, only not by hand; `clip` alone does not. The body's overflow is the page's (§3.3), and a table
         *  or a row cannot scroll (TableOverflow). */
        private fun scrolls(c: IRComponent): Boolean = c.role != "body-root" &&
            StickyTurns.overflow(c).let { it.usedOverflowX in SCROLLING || it.usedOverflowY in SCROLLING }

        private val SCROLLING = setOf(OverflowBehavior.HIDDEN, OverflowBehavior.AUTO, OverflowBehavior.SCROLL)
    }
}
