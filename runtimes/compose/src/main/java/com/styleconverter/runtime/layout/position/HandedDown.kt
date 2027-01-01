package com.styleconverter.runtime.layout.position

// Wave 62 — what the wrappers of a lifted box (AncestorLift) still give it.
//
// Inheritance goes by the tree, not by the containing block (css-cascade-4 §7.1): a badge
// in an `h3` is bold, `font-size: .5em` counts from the wrapper, a custom property and a
// `@media` rule of the wrapper hold for it, and `display: none` takes it away. The renderer
// knows how to work all that out for a component, so the wrappers go with the box as
// SHELLS: components that are resolved like any other, publish what children inherit, and
// draw nothing (ComponentRenderer stops there and renders the one child).
//
// SwiftUI twin: HandedDown.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonPrimitive

/** [wrappers]: the shells, outermost first; [own]: the declarations of the box without theirs. */
data class HandedDown(val wrappers: List<IRComponent>, val own: List<IRProperty>) {

    /** [box] inside its shells: the outermost one, with one child each. */
    internal fun around(box: IRComponent): IRComponent =
        wrappers.foldRight(box.copy(properties = own, handedDown = null)) { shell, inner -> shell.copy(children = listOf(inner)) }

    internal companion object {
        private const val SHELL = "#shell"

        fun isShell(c: IRComponent): Boolean = c.id.endsWith(SHELL)

        /** [wrapper] as a shell, or null when it has nothing to hand down. */
        fun shell(wrapper: IRComponent): IRComponent? {
            val tag = wrapper._tag?.takeIf { it.lowercase() in STYLED_TAGS }
            val base = handed(wrapper.properties)
            val media = wrapper.media.map { it.copy(properties = handed(it.properties, conditional = true)) }.filter { it.properties.isNotEmpty() }
            val states = wrapper.selectors.map { it.copy(properties = handed(it.properties, conditional = true)) }.filter { it.properties.isNotEmpty() }
            if (tag == null && base.isEmpty() && media.isEmpty() && states.isEmpty() && wrapper.variables.isNullOrEmpty()) return null
            return IRComponent(id = wrapper.id + SHELL, name = wrapper.name + SHELL, properties = base, media = media, selectors = states,
                variables = wrapper.variables, written = wrapper.written, _tag = tag, isMade = true)
        }

        /** The user-agent sheet gives these a font or a list style (HTML §15.3); any other tag would only start rules of its own box. */
        private val STYLED_TAGS = setOf("h1", "h2", "h3", "h4", "h5", "h6", "b", "strong", "em", "i", "cite", "var", "dfn", "address",
            "code", "pre", "kbd", "samp", "tt", "small", "big", "sub", "sup", "ul", "ol", "menu", "dir")

        /** What reaches a child. A rule of a bucket may also take the wrapper's box away, or give it back. */
        private fun handed(properties: List<IRProperty>, conditional: Boolean = false): List<IRProperty> = properties.mapNotNull { p ->
            when {
                p.type in ComponentRenderer.INHERITED_PROPERTY_TYPES || p.type == "All" -> p
                conditional && p.type == "Display" -> if (isNone(p)) p else IRProperty("Display", JsonPrimitive("BLOCK"))
                else -> null
            }
        }

        private fun isNone(p: IRProperty) = ValueExtractors.extractKeyword(p.data)?.uppercase() == "NONE"

        /** Is there no box in force? Asked by the renderer when the shell is resolved. */
        fun isGone(resolved: List<IRProperty>): Boolean = resolved.lastOrNull { it.type == "Display" }?.let(::isNone) == true
    }
}
