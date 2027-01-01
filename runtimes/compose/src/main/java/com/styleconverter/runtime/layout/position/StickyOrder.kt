package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.ContentsUnboxing
import com.styleconverter.runtime.layout.KnownFloatContext
import com.styleconverter.runtime.page.StylePagePins

/** What the drawn page still has of the boxes of its document. */
internal object StickyDrawn {
    fun ids(roots: List<IRComponent>): Set<String> = HashSet<String>().also { all ->
        fun walk(c: IRComponent) { all += c.id; c.children.orEmpty().forEach(::walk) }
        roots.forEach(::walk)
    }

    /** The boxes the page keeps on screen (StylePagePins). */
    fun pinned(roots: List<IRComponent>): Set<String> = if (!StylePagePins.canPin(roots)) emptySet() else
        CanvasRootHoist.collectCanvasHoisted(roots).filter(StylePagePins::isPinned).mapTo(HashSet()) { it.id }

    /** [siblings] with those inside a `display: contents` in its place: the boxes one parent orders. */
    fun beside(siblings: List<IRComponent>): List<IRComponent> = siblings.filter { KnownFloatContext.keyword(it, "Display") != "NONE" }
        .flatMap { if (ContentsUnboxing.isDisplayContents(it.properties)) beside(it.children.orEmpty()) else listOf(it) }
}

/**
 * Wave 63: the positioned boxes this runtime paints on the wrong side of a sticky one, for the log line
 * `page.sticky-order`. Compose orders the children of one parent, CSS the boxes of a whole stacking context
 * (CSS 2.2 appendix E).
 */
internal object StickyOrder {
    /** Absolute and fixed boxes of the page: their layer lies over a sticky box with a higher `z-index` as well. */
    fun aboveThePage(roots: List<IRComponent>, drawn: List<IRComponent>, sticky: Set<String>): Int {
        val highest = free(roots).filter { it.id in sticky }.maxOfOrNull { StickyPaint.level(it) } ?: return 0
        return CanvasRootHoist.collectCanvasHoisted(drawn).count { StickyPaint.level(it) in 0f..<highest }
    }

    /** The boxes of [siblings] and below that are in no stacking context but the page's. */
    private fun free(siblings: List<IRComponent>): List<IRComponent> = StickyDrawn.beside(siblings).flatMap { c ->
        listOf(c) + if (StackingContext.isRoot(c.properties)) emptyList() else free(c.children.orEmpty()) }
}
