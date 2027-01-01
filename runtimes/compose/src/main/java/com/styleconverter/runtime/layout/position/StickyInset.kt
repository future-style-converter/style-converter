package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.LengthShare
import com.styleconverter.runtime.layout.KnownFloatContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull

/** One inset of a sticky box, in css px. A percentage counts from the visible part it stays in (css-position-3 §3.4). */
internal class StickyInset private constructor(private val text: String, private val page: LengthShare.Page) {
    private var room = Float.NaN
    private var px = 0f

    /** The inset in a visible part [room] px long. Kept, as it is asked again for every step of the page. */
    fun of(room: Float): Float {
        if (room != this.room) { px = LengthShare.px(text, room, page) ?: 0f; this.room = room }
        return px
    }

    /** The four sides; null is `auto`. */
    class Sides private constructor(private val found: Map<String, StickyInset?>, private val rtl: Boolean, private val mode: String?, private val page: LengthShare.Page) {
        val top = found["Top"]
        val right = found["Right"]
        val bottom = found["Bottom"]
        val left = found["Left"]

        /** With what a state in force says (`:hover { top: 20px }`): the sides it names. One that cannot be read changes nothing. */
        fun with(state: List<IRProperty>): Sides = read(state, rtl, mode, page)?.takeIf { it.isNotEmpty() }?.let { Sides(found + it, rtl, mode, page) } ?: this

        companion object {
            fun of(box: IRComponent, rtl: Boolean, page: LengthShare.Page): Sides? =
                KnownFloatContext.keyword(box, "WritingMode").let { mode -> read(box.properties, rtl, mode, page)?.let { Sides(it, rtl, mode, page) } }
        }
    }

    companion object {
        private val PHYSICAL = setOf("Top", "Right", "Bottom", "Left")
        private val LOGICAL = setOf("InsetBlockStart", "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd")

        val TYPES = PHYSICAL + LOGICAL

        /** Any size will do to see whether a `var()` has a value. */
        private val ANY = LengthShare.Page(100f, 100f)

        /** Is there an inset of [box] that is not `auto`? Without one it never moves. */
        fun hasAny(box: IRComponent): Boolean = box.properties.any { it.type in TYPES && !isAuto(it.data, ANY) }

        /** [box]'s insets, or null when one of them cannot be read. [rtl]: its own direction, which `inset-inline-start` follows. */
        fun sides(box: IRComponent, rtl: Boolean, page: LengthShare.Page): Sides? = Sides.of(box, rtl, page)

        private fun read(properties: List<IRProperty>, rtl: Boolean, mode: String?, page: LengthShare.Page): Map<String, StickyInset?>? {
            val found = HashMap<String, StickyInset?>()
            properties.forEach { p ->
                val side = if (p.type in PHYSICAL) p.type else if (p.type in LOGICAL) physical(p.type, rtl, mode) else return@forEach
                // Of two declarations for one side the later one counts.
                found[side] = if (isAuto(p.data, page)) null else StickyInset(text(p.data) ?: return null, page)
                    .takeIf { LengthShare.px(it.text, 100f, page) != null } ?: return null
            }
            return found
        }

        /** The side that a logical inset names in a box with the writing mode [mode] (css-logical-1 §4.1, css-writing-modes-4 §6.4). */
        private fun physical(type: String, rtl: Boolean, mode: String?): String {
            val isStart = type.endsWith("Start")
            if (type.startsWith("InsetBlock")) return when (mode) {
                "VERTICAL_RL", "SIDEWAYS_RL" -> if (isStart) "Right" else "Left"
                "VERTICAL_LR", "SIDEWAYS_LR" -> if (isStart) "Left" else "Right"
                else -> if (isStart) "Top" else "Bottom"
            }
            val isFirst = isStart != rtl
            return if (mode == null || mode == "HORIZONTAL_TB") (if (isFirst) "Left" else "Right")
                else if (isFirst != (mode == "SIDEWAYS_LR")) "Top" else "Bottom"
        }

        /** Or a `var()` without a value, which is invalid when it is computed: the inset is as if nothing was said (css-variables-1 §3).
         *  One with a value has it by now (LengthVariables). */
        private fun isAuto(data: JsonElement?, page: LengthShare.Page): Boolean = (data as? JsonPrimitive)?.contentOrNull.equals("auto", ignoreCase = true) ||
            text(data).let { it != null && "var(" in it && LengthShare.px(it, 100f, page) == null }

        /** The shapes of the wire as css text: a bare number is a percentage, pixels win over what was written. */
        private fun text(data: JsonElement?): String? {
            if (data is JsonPrimitive) return data.contentOrNull?.let { if (data.isString) it else "$it%" }
            val length = data as? JsonObject ?: return null
            (length["px"] as? JsonPrimitive)?.floatOrNull?.let { return "${it}px" }
            (length["expr"] as? JsonPrimitive)?.contentOrNull?.let { return it }
            val written = length["original"] as? JsonObject ?: return null
            val value = (written["v"] as? JsonPrimitive)?.floatOrNull ?: return null
            val unit = (written["u"] as? JsonPrimitive)?.contentOrNull?.lowercase() ?: return null
            return "$value${if (unit == "percent") "%" else unit}"
        }
    }
}
