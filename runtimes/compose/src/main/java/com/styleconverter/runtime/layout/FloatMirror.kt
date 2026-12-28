package com.styleconverter.runtime.layout

// Wave 60, round 7 — floats in a right-to-left block. `float: left` is the left side in
// every direction (CSS 2.1 §9.5.1), while the lines of such a block start at the right, and
// Compose turns the whole layout around (`placeRelative`). So the float code keeps counting
// from the start of the line, and only the names of the sides change on the way in.
//
// Twin: layout/FloatMirror.swift on SwiftUI, same names.

internal object FloatMirror {

    /** Does a float with this keyword stand at the end of the lines of its block? */
    fun isAtEnd(keyword: String, rtl: Boolean): Boolean = when (keyword) {
        "RIGHT" -> !rtl
        "LEFT" -> rtl
        "INLINE_END" -> true
        else -> false
    }

    fun turned(edges: FloatFlowEdges, rtl: Boolean): FloatFlowEdges = if (rtl) edges.copy(right = edges.left, left = edges.right) else edges

    fun turned(clear: FloatClear, rtl: Boolean): FloatClear = if (rtl) FloatClear(left = clear.right, right = clear.left) else clear
}
