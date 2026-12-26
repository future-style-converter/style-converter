package com.styleconverter.runtime.widgets

// Wave 58 (lane L29, U5) — which box does a button draw?
//
// Three documents drew a native button on top of, or instead of, the button's
// real box:
//  * css-gaps/flex/flex-gap-decorations-023 carries the browser's own button
//    style as computed values (2px outset border, 1px 6px padding, #EFEFEF). The
//    box chain painted those and the replica painted itself again inside them.
//    They ARE the native look, so they go and the replica fills the box.
//  * css-position/containing-block-change-button is purple without a border. An
//    author background or border switches the native look off (css-ui-4 §7.1,
//    Chromium's IsControlStyled): the button is an ordinary box then, with its
//    children, which the replica had replaced.
//  * css-display/display-contents-button has no box at all (css-display-3 §2.5):
//    only its text remains.
// Twin: UAButtonBox.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength
import kotlin.math.abs
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

object UAButtonBox {

    private val SIDES = listOf("Top", "Right", "Bottom", "Left")

    /** [component] with the box it really has, or the same instance. */
    fun resolve(component: IRComponent): IRComponent {
        if (UAWidgetsResolve.kindFor(component._tag?.lowercase(), component.attrs)
            != UAWidgetsGeometry.Kind.BUTTON) return component
        val list = component.properties
        // Only a complete, computed set says what the box is; `all` resets it.
        if (list.any { it.type == "All" } || !isComplete(list)) return component
        if (isNativeLook(list)) {
            // The replica draws a label only: a button with elements keeps its box.
            if (!component.children.isNullOrEmpty()) return component
            return component.copy(properties = list.filterNot { it.type in LOOK })
        }
        // Text and in-flow children are centred inside a button, which the
        // ordinary box chain does not do: such a button keeps its replica.
        val centred = !component._text.isNullOrEmpty() || !component.attrs?.value.isNullOrEmpty() ||
            component.children.orEmpty().any { !isOutOfFlow(it) }
        if (centred || !UAWidgetsResolve.appearanceIsNative(list)) return component
        return component.copy(_tag = null)
    }

    /** The tag an unboxed (`display: contents`) element keeps: a control
     *  without a box has no native look (css-display-3 §2.5). */
    fun tagWithoutBox(component: IRComponent): String? = component._tag
        ?.takeIf { UAWidgetsResolve.kindFor(it.lowercase(), component.attrs) == null }

    private val LOOK: Set<String> = SIDES.flatMap {
        listOf("Border${it}Width", "Border${it}Style", "Border${it}Color", "Padding$it")
    }.toSet() + "BackgroundColor"

    private fun isComplete(list: List<IRProperty>): Boolean =
        LOOK.all { type -> list.any { it.type == type } }

    /** Blink's html.css: `padding: 1px 6px; border: 2px outset buttonborder;
     *  background-color: buttonface` — black and #EFEFEF in the light scheme. */
    private fun isNativeLook(list: List<IRProperty>): Boolean = SIDES.all { side ->
        val padding = if (side == "Top" || side == "Bottom") 1.0 else 6.0
        px(list, "Border${side}Width") == 2.0 && px(list, "Padding$side") == padding &&
            keyword(list, "Border${side}Style") == "OUTSET" && isGrey(list, "Border${side}Color", 0)
    } && isGrey(list, "BackgroundColor", 0xEF)

    private fun isOutOfFlow(c: IRComponent): Boolean =
        keyword(c.properties, "Position") in setOf("ABSOLUTE", "FIXED")

    private fun last(list: List<IRProperty>, type: String) = list.lastOrNull { it.type == type }?.data

    private fun px(list: List<IRProperty>, type: String): Double? =
        last(list, type)?.let { (extractLength(it) as? LengthValue.Exact)?.px }

    private fun keyword(list: List<IRProperty>, type: String): String? =
        last(list, type)?.let { ValueExtractors.extractKeyword(it)?.uppercase() }

    /** An opaque grey of [level] out of 255, read off the wire's sRGB triple. */
    private fun isGrey(list: List<IRProperty>, type: String, level: Int): Boolean {
        val srgb = (last(list, type) as? JsonObject)?.get("srgb") as? JsonObject ?: return false
        fun channel(name: String) = (srgb[name] as? JsonPrimitive)?.doubleOrNull
        return (channel("a") ?: 1.0) == 1.0 &&
            listOf("r", "g", "b").all { abs((channel(it) ?: -1.0) * 255 - level) < 0.5 }
    }
}
