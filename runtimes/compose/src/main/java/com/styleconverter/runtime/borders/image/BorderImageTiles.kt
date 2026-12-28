package com.styleconverter.runtime.borders.image

// Wave 60, round 8 — where the tiles of a border image stand along one edge (css-backgrounds-3 §5.5).
// Twin: BorderImageTiles.swift on SwiftUI.

import kotlin.math.floor
import kotlin.math.roundToInt

internal object BorderImageTiles {

    /** The tiles over an edge of [length], each [natural] long before the mode has its say; they may hang over the ends. */
    fun along(length: Float, natural: Float, mode: BorderImageRepeatValue): List<ClosedFloatingPointRange<Float>> {
        if (length <= 0f || natural <= 0f) return emptyList()
        return when (mode) {
            BorderImageRepeatValue.STRETCH -> listOf(0f..length)
            BorderImageRepeatValue.ROUND -> {
                val count = (length / natural).roundToInt().coerceAtLeast(1)
                (0 until count).map { length * it / count..length * (it + 1) / count }
            }
            BorderImageRepeatValue.SPACE -> {
                // Whole tiles only, the rest of the room before, between and after them.
                val count = floor(length / natural).toInt()
                val gap = (length - count * natural) / (count + 1)
                (0 until count).map { (gap + it * (natural + gap)).let { at -> at..at + natural } }
            }
            BorderImageRepeatValue.REPEAT -> {
                // One tile stands in the middle.
                var at = (length - natural) / 2f
                while (at > 0f) at -= natural
                generateSequence(at) { it + natural }.takeWhile { it < length }.map { it..it + natural }.toList()
            }
        }
    }
}
