// typography/inline — wave 59 (lane L3): paints the boxes of a paragraph's
// inline members (MemberBox) behind its glyphs, one piece per line.
package com.styleconverter.runtime.typography.inline

import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.text.TextLayoutResult
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.borders.radius.BorderRadiusApplier
import com.styleconverter.runtime.borders.sides.AllBordersConfig
import com.styleconverter.runtime.borders.sides.BorderSideApplier.drawSides
import com.styleconverter.runtime.borders.sides.BorderSideConfig
import com.styleconverter.runtime.typography.ComposedLinePitch
import com.styleconverter.runtime.typography.DecorationRangePaint
import com.styleconverter.runtime.typography.MonospaceFace

internal object MemberBoxPaint {

    /**
     * Draws in the text's own space, once [layout] is known. The lines are moved
     * by [pitch] only while the text draws, and each is clipped to its own rows
     * there; a box may reach over its line, so it is drawn outside that and
     * moved here.
     */
    fun behind(
        boxes: List<MemberBox>, runText: String, fontPx: Float, currentColor: Color,
        layout: State<TextLayoutResult?>, pitch: State<ComposedLinePitch.Plan?>,
    ): Modifier {
        if (boxes.isEmpty()) return Modifier
        val filtered = boxes.filter { it.backdrop != null }
        // The filtered backdrop is the lowest of what a box paints.
        val backdrops = if (filtered.isEmpty()) Modifier else InlineBackdrop.behind {
            placed(filtered, runText, fontPx, layout, pitch).mapNotNull { (box, pieces, height) ->
                InlineBackdrop.around(pieces.map { Triple(it.left * density, it.top * density, it.width * density) }, height * density)
                    ?.let { InlineBackdrop.Patch(box.backdrop!!, box.radius, it) }
            }
        }
        return backdrops.drawBehind {
            for ((box, pieces, height) in placed(boxes, runText, fontPx, layout, pitch)) {
                val ink = box.style.ink?.let { Color(it.r, it.g, it.b, it.a) } ?: currentColor
                val uncut = Size(pieces.last().run { cut + width } * density, height * density)
                for (p in pieces) {
                    val left = p.left * density
                    val top = p.top * density
                    clipRect(left, top, left + p.width * density, top + uncut.height) {
                        val x = left - p.cut * density
                        inset(x, top, this.size.width - x - uncut.width, this.size.height - top - uncut.height) { drawBox(box, ink) }
                    }
                }
            }
        }
    }

    /** Every box that has glyphs, with its pieces and its height in CSS px. */
    private fun DrawScope.placed(
        boxes: List<MemberBox>, runText: String, fontPx: Float,
        layout: State<TextLayoutResult?>, pitch: State<ComposedLinePitch.Plan?>,
    ): List<Triple<MemberBox, List<MemberBox.Piece>, Float>> {
        val text = layout.value ?: return emptyList()
        val map = DecorationRangePaint.offsetMap(runText, text.layoutInput.text.text, "")
        if (map == null) {
            PropertyTracker.markUnhandled("inline box range (text rewritten)")
            return emptyList()
        }
        return boxes.mapNotNull { plain ->
            val size = plain.style.fontSizePx ?: ((plain.style.fontSizeEm ?: 1f) * fontPx)
            val mono = plain.style.mono || MonospaceFace.isFirst(text.layoutInput.style.fontFamily)
            val (ascent, descent) = if (mono) MonospaceFace.contentArea(size) else InlineBoxFragments.contentArea(size)
            // Wave 60: an inline-block member holds a whole line.
            val box = plain.withOwnLine(ascent, descent)
            val raise = box.style.shift?.let { InlineSpanRing.paintedShiftPx(it, fontPx) } ?: 0
            val lines = fragments(box, text, map) { pitch.value?.bands?.getOrNull(it)?.deltaYPx ?: 0f }
            // The box is computed in CSS px, the layout is in the screen's.
            val pieces = box.pieces(lines.map { it.copy(left = it.left / density, right = it.right / density, baseline = it.baseline / density - raise) }, ascent)
            if (box.clones && pieces.size > 1) PropertyTracker.markUnhandled("BoxDecorationBreak::clone over lines")
            if (pieces.isEmpty()) null else Triple(box, pieces, box.heightPx(ascent, descent))
        }
    }

    /** The whole uncut box: this scope is as large as it. */
    private fun DrawScope.drawBox(box: MemberBox, currentColor: Color) {
        box.background?.let { drawOutline(BorderRadiusApplier.shapeFor(box.radius).createOutline(size, layoutDirection, this), it) }
        fun inked(side: BorderSideConfig) = side.copy(color = side.color ?: currentColor)
        val b = box.borders
        drawSides(AllBordersConfig(inked(b.top), inked(b.end), inked(b.bottom), inked(b.start)), box.radius)
    }

    /** The glyphs of [box], line by line. */
    private fun fragments(
        box: MemberBox, text: TextLayoutResult, map: (Int) -> Int, moved: (Int) -> Float,
    ): List<MemberBox.Fragment> {
        val string = text.layoutInput.text.text
        val start = map(box.start)
        val end = map(box.end)
        val parts = (0 until text.lineCount).mapNotNull { line ->
            var from = maxOf(start, text.getLineStart(line))
            var to = minOf(end, text.getLineEnd(line), string.length)
            // Spaces at a line's end hang outside the box (css-text-3 §4.1.2), a space inside it does not.
            val broken = to < end || to < start
            while (broken && to > from && string[to - 1].let { it == ' ' || it == '\n' }) to--
            while (from > start && from < to && string[from] == ' ') from++
            if (from >= to) return@mapNotNull null
            val glyphs = (from until to).map { text.getBoundingBox(it) }
            Pair(glyphs.minOf { it.left } to glyphs.maxOf { it.right }, text.getLineBaseline(line) + moved(line))
        }
        return parts.mapIndexed { i, (x, baseline) ->
            MemberBox.Fragment(x.first, x.second, baseline, isFirst = i == 0, isLast = i == parts.lastIndex)
        }
    }
}
