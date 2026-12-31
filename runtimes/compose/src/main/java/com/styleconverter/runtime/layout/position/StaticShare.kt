package com.styleconverter.runtime.layout.position

// Wave 62 — which point of a lifted box stands at its static place.
//
// The box that stays in the wrapper has no size (StaticPlace), so alignment puts it where
// that share of the real box has to be: in the middle of the line, half of the box lies
// before it (css-flexbox-1 §4.1, css-grid-2 §10.2: "as if it were the sole item"). A
// right-to-left block starts on the right, and the whole box lies before that edge
// (CSS 2.1 §10.3.7).
//
// SwiftUI twin: StaticShare.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors

/** The shares of the box before its static place, 0 to 1 on each axis. */
data class StaticShare(val x: Float, val y: Float) {
    companion object {
        val START = StaticShare(0f, 0f)

        /** For [box] in [wrapper], whose inherited declarations are [inherited]. */
        internal fun of(box: IRComponent, wrapper: IRComponent, inherited: List<IRProperty>): StaticShare {
            val rtl = word(wrapper.properties, "Direction") ?: word(inherited, "Direction")
            val start = if (rtl == "RTL") 1f else 0f
            fun ofBox(self: String, items: String) =
                word(box.properties, self)?.takeIf { it != "AUTO" } ?: word(wrapper.properties, items)
            return when (word(wrapper.properties, "Display")) {
                "FLEX", "INLINE_FLEX" -> {
                    val direction = word(wrapper.properties, "FlexDirection") ?: "ROW"
                    val back = direction.endsWith("REVERSE")
                    val main = word(wrapper.properties, "JustifyContent")
                    val cross = ofBox("AlignSelf", "AlignItems")
                    if (direction.startsWith("COLUMN")) StaticShare(along(cross, start), along(main, if (back) 1f else 0f))
                    else StaticShare(along(main, if (back) 1f - start else start), along(cross, 0f))
                }
                "GRID", "INLINE_GRID" -> StaticShare(
                    along(ofBox("JustifySelf", "JustifyItems"), start), along(ofBox("AlignSelf", "AlignItems"), 0f))
                else -> StaticShare(start, 0f)
            }
        }

        /** [start]: the share where the axis starts, 1 when it runs backwards. A lone item gets the space of `space-around` on both sides. */
        private fun along(word: String?, start: Float): Float = when (word?.removePrefix("SAFE_")?.removePrefix("UNSAFE_")) {
            "CENTER", "SPACE_AROUND", "SPACE_EVENLY" -> 0.5f
            "END", "FLEX_END", "SELF_END" -> 1f - start
            "LEFT" -> 0f
            "RIGHT" -> 1f
            else -> start
        }

        private fun word(properties: List<IRProperty>, type: String): String? =
            ValueExtractors.extractKeyword(properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')?.replace(' ', '_')
    }
}
