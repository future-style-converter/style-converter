package com.styleconverter.runtime.visibility

// Wave 60, round 6. `visibility: visible` inside `visibility: hidden` is seen (CSS 2.1 §11.2): the
// property hides the ink of one box and is inherited, it does not hide a tree. The renderer hides a
// box with everything in it, so a hidden box around a visible one keeps its place without ink, and
// hands `hidden` on to those of its children that do not say `visible`. Twin: HiddenAround.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.spacing.InlineLevel
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object HiddenAround {

    fun applied(root: IRComponent): IRComponent = walk(root, null)

    private fun walk(box: IRComponent, ink: IRProperty?): IRComponent {
        val own = box.properties.lastOrNull { it.type == "Color" } ?: ink
        if (word(box) == "HIDDEN" && box.children.orEmpty().any(::holdsVisible)) return ghost(box, own)
        val kids = box.children?.map { walk(it, own) } ?: return box
        return if (kids.indices.all { kids[it] === box.children[it] }) box else box.copy(children = kids)
    }

    private fun holdsVisible(c: IRComponent): Boolean = word(c) == "VISIBLE" || c.children.orEmpty().any(::holdsVisible)

    /** [box] with its place and its lines and no ink of its own; [ink] is the colour its visible children have. */
    private fun ghost(box: IRComponent, ink: IRProperty?): IRComponent = box.copy(
        properties = box.properties.filter { p -> p.type != "Visibility" && p.type != "Color" && DRAWS.none { p.type.startsWith(it) } } +
            IRProperty("Color", CLEAR) +
            SIDES.filter { side -> box.properties.any { it.type == "Border${side}Width" } }.map { IRProperty("Border${it}Color", CLEAR) },
        children = box.children?.map { c ->
            when {
                word(c) == "VISIBLE" -> walk(c.copy(properties = c.properties.filter { it.type != "Visibility" }
                    .let { list -> if (list.any { it.type == "Color" }) list else list + (ink ?: BLACK) }), ink)
                // A phrase of the line has to stay in it: without ink as well.
                c.children.orEmpty().any(::holdsVisible) || word(c) == null && c.children.isNullOrEmpty() && !c._text.isNullOrEmpty() &&
                    InlineLevel.holds(c) -> ghost(c, c.properties.lastOrNull { it.type == "Color" } ?: ink)
                word(c) == null -> c.copy(properties = c.properties + IRProperty("Visibility", JsonPrimitive("HIDDEN")))
                else -> c
            }
        })

    private fun word(c: IRComponent) = ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == "Visibility" }?.data)?.uppercase()

    /** Paint of the box itself. The width of a border stays, its colour goes. */
    private val DRAWS = listOf("Background", "BoxShadow", "TextShadow", "TextDecoration", "Outline", "BorderTopColor", "BorderRightColor",
        "BorderBottomColor", "BorderLeftColor", "BorderImage")
    private val SIDES = listOf("Top", "Right", "Bottom", "Left")

    private fun colour(alpha: Double) = JsonObject(mapOf("srgb" to JsonObject(mapOf("r" to JsonPrimitive(0.0), "g" to JsonPrimitive(0.0),
        "b" to JsonPrimitive(0.0), "a" to JsonPrimitive(alpha)))))
    private val CLEAR = colour(0.0)
    private val BLACK = IRProperty("Color", colour(1.0))
}
