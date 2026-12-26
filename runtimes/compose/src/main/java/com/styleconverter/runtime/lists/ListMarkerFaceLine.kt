package com.styleconverter.runtime.lists

// Wave 58 (L9 U8) — a triangle marker does not make its list item's line taller.
//
// With `line-height: normal` a marker keeps its face's own line box
// (ListMarkerLineBox.resolve gives none). The bundled text face has no U+25B8 /
// U+25BE, so Android takes the disclosure triangles from a symbol face with a
// taller line, and the row grew with it: 22px in css-counter-styles/
// disclosure-styles, where the reference has 18. A browser's own system face holds
// these glyphs (HTML §15.5.4 needs them for <details>), so its line stays the
// face's.
//
// Only a marker made of Geometric Shapes (U+25A0–25FF) is asked: the fallback
// faces of the scripts a counter can be in do make a browser's line taller.
// iOS draws the triangles from the system face and has no such row; no twin.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout

object ListMarkerFaceLine {

    /** Is [marker] one or more geometric shapes, spaces aside? */
    fun isShape(marker: String): Boolean =
        marker.isNotBlank() && marker.all { it.isWhitespace() || it.code in 0x25A0..0x25FF }

    /** Where the glyphs go in a line of [faceBaseline]: the baselines meet. */
    fun shift(faceBaseline: Int, glyphBaseline: Int): Int = faceBaseline - glyphBaseline

    /**
     * Reports the text face's own line ([faceHeight], [faceBaseline]) and lets the
     * taller box of the symbol face overflow it, as ink does.
     */
    fun modifier(faceHeight: Int, faceBaseline: Int): Modifier = Modifier.layout { measurable, constraints ->
        val glyph = measurable.measure(constraints)
        val own = glyph[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: faceBaseline
        layout(glyph.width, faceHeight, mapOf(FirstBaseline to faceBaseline)) {
            glyph.place(0, shift(faceBaseline, own))
        }
    }
}
