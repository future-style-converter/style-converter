package com.styleconverter.runtime.layout

// The wire component: the whitespace fact is its `meta.role`.
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors

/**
 * Which boxes of a line have a space after them.
 *
 * CSS 2.1 §9.2.2.1: the space between two inline boxes is TEXT, a collapsed
 * run of whitespace in the source. `<i></i><i></i>` has none, so the two
 * boxes touch. The extractor states the fact per element as the
 * `ws-after` role; the packer used to add one word space between every pair,
 * which wrapped a 100 + 100 row inside a 200px box (anchor-position-005).
 *
 * Twin: StyleEngine/layout/InlineAtomSpacing.swift.
 */
object InlineAtomSpacing {
    /** The role the extractor writes when whitespace follows the element. */
    private const val SPACE_AFTER = "ws-after"

    /**
     * Index-aligned with [siblings] (all children, in source order): true when
     * a space separates the child from the next in-flow one. A box that is out
     * of flow in between does not close the space: `<i></i><abs/> <i></i>`
     * still has one, written after the out-of-flow box.
     */
    fun after(siblings: List<IRComponent>): List<Boolean> =
        siblings.indices.map { i ->
            // The box's own mark first, then the out-of-flow boxes behind it.
            siblings[i].role == SPACE_AFTER || siblings.drop(i + 1)
                .takeWhile(::outOfFlow).any { it.role == SPACE_AFTER }
        }

    /** An absolute or fixed box: no part of the line (css-position-3 §2.1). */
    private fun outOfFlow(box: IRComponent): Boolean =
        box.properties.lastOrNull { it.type == "Position" }?.data
            ?.let { ValueExtractors.extractKeyword(it) }?.uppercase() in setOf("ABSOLUTE", "FIXED")
}
