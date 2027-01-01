package com.styleconverter.runtime.typography.inline

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.layout.position.InlineTagShrinkToFit
import kotlinx.serialization.json.JsonPrimitive

/**
 * Wave 58 (lane L15, U7) — a painted inline element around a painted inline element:
 * `<a style="background: coral">Visited <span style="background: white">Span</span></a>`
 * (WPT css-cascade/scope-visited). Twin of PaintedInlineHost.swift.
 *
 * CSS 2.1 §10.6.3: the background of an inline box covers the font's content area
 * (19 px for 16 px Inter), not the 20 px line. The runtime draws the outer element as a box,
 * so it was 1 px higher and a fraction wider than the inner one, and a coral hairline ran
 * along the top and right of the white part. Inside a paragraph (`<main>Main <a>…`) both
 * are ranges of one text and agree; [asMember] gives a lone element the same paragraph,
 * the anonymous block box of CSS 2.1 §9.2.1.1.
 */
object PaintedInlineHost {

    /** What a text range can carry. Anything else (padding, a size, a position) needs the box. */
    private val TEXT_ONLY = setOf(
        "BackgroundColor", "Color", "TextDecorationLine", "TextDecorationColor", "TextDecorationStyle")

    /** An anonymous line that holds [component] as its one member, or [component] itself. */
    fun asMember(component: IRComponent): IRComponent {
        val children = component.children.orEmpty()
        if (component.runs.isNullOrEmpty() || children.isEmpty() || !component.pseudos.isNullOrEmpty()) return component
        val own = component.properties
        if (own.none(::isFill) || own.any { it.type !in TEXT_ONLY }) return component
        // Without a second fill there is no edge between the two to see.
        if (!children.all(InlineTagShrinkToFit::isInlineLevel) ||
            children.none { it.properties.any(::isFill) } ||
            !InlineTagShrinkToFit.isInlineLevel(component)) return component
        // The member says what its tag already meant. That keeps this from running again
        // on the member itself, should the paragraph decline it and draw it as a box.
        val member = component.copy(properties = own + IRProperty("Display", JsonPrimitive("INLINE")))
        return IRComponent(
            id = component.id + "-line", name = component.name + "-line",
            runs = listOf(IRRun(child = component.name)), children = listOf(member), lang = component.lang, isMade = true)
    }

    private fun isFill(property: IRProperty) = property.type == "BackgroundColor"
}
