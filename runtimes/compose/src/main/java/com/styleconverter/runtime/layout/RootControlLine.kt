package com.styleconverter.runtime.layout

// wave-58 lane L29 (U4) — form controls that are children of <body> share a
// line. Twin of SwiftUI StyleEngine/layout/RootControlLine.swift; the web
// harness lets Chrome's own body do this.
//
// WHY: the extractor makes the children of <body> SIBLING ROOTS, and the canvas
// stacks roots one below the other. Controls are inline-blocks (HTML §15.5), so
// CSS 2.1 §9.2.1.1 puts neighbours into one anonymous block with one line box:
// css-position/overlay/overlay-button-appearance has its two buttons side by
// side, the natives drew them as a column. Inside a parent the runtime packs
// such a line already (InlineAtomFlow), so the rewrite only supplies the parent
// — as RootFloatForest does for floats. A lone control stays a root: its line
// box comes from UAWidgetBlockLine.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.widgets.UAWidgetsGeometry
import com.styleconverter.runtime.widgets.UAWidgetsResolve

object RootControlLine {

    /** [roots] with every run of ≥2 visible controls in one anonymous block;
     *  [roots] itself when there is none. */
    fun rewrite(roots: List<IRComponent>): List<IRComponent> {
        if (roots.count(::isControl) < 2 || !bodyFlowsInLines(roots)) return roots
        // Wave 60, round 6: the block is the body's line, so it has the body's letters and line height.
        val line = roots.firstOrNull { it.role == "body-root" }?.properties.orEmpty().filter { it.type in LINE }
        val out = mutableListOf<IRComponent>()
        var i = 0
        while (i < roots.size) {
            val run = roots.drop(i).takeWhile(::isControl)
            // `<input type=hidden>` is `display: none`: no box, no line.
            val visible = run.filterNot(::isHidden)
            if (visible.size >= 2 && visible.any(::isNative)) out += block(visible, line) else out += run
            i += run.size
            if (run.isEmpty()) out += roots[i++]
        }
        return if (out.size == roots.size) roots else out
    }

    private val LINE = setOf("FontSize", "FontFamily", "LineHeight", "Color", "TextAlign", "Direction")

    /** Is the body a horizontal block container? A flex or grid body blockifies
     *  its items (css-display-3 §2.7). */
    private fun bodyFlowsInLines(roots: List<IRComponent>): Boolean {
        val body = roots.firstOrNull { it.role == "body-root" } ?: return true
        return keyword(body, "Display").let { it == null || it == "BLOCK" || it == "FLOW_ROOT" } &&
            keyword(body, "WritingMode").let { it == null || it == "HORIZONTAL_TB" }
    }

    /** A control in flow at its default inline level. */
    private fun isControl(c: IRComponent): Boolean =
        // Wave 60, round 6: StyledControl has made an inline-block of a control with sizes or letters of its own.
        (isNative(c) || keyword(c, "Display") == "INLINE_BLOCK") &&
            keyword(c, "Position") !in setOf("ABSOLUTE", "FIXED") &&
            keyword(c, "Float").let { it == null || it == "NONE" } &&
            keyword(c, "Display").let { it == null || it.startsWith("INLINE") }

    /** Inline-blocks alone are the canvas's own rows of boxes. */
    private fun isNative(c: IRComponent): Boolean = UAWidgetsResolve.kindFor(c._tag?.lowercase(), c.attrs) != null

    private fun isHidden(c: IRComponent): Boolean =
        UAWidgetsResolve.kindFor(c._tag?.lowercase(), c.attrs) == UAWidgetsGeometry.Kind.HIDDEN

    /** The anonymous block box: the body's [line] and no slot (a root). */
    private fun block(kids: List<IRComponent>, line: List<IRProperty>) = IRComponent(
        id = kids.first().id + "#line", name = kids.first().name + "#line",
        properties = line, children = kids, isMade = true)

    /** SHOUTY keyword of the LAST [type] wire (the cascade's winner), null when absent. */
    private fun keyword(c: IRComponent, type: String): String? =
        c.properties.lastOrNull { it.type == type }?.data
            ?.let { ValueExtractors.extractKeyword(it)?.uppercase()?.replace('-', '_') }
}
