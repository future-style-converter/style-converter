package com.styleconverter.runtime.typography.inline

// Wave 60, round 9 (lane android): the emphasis marks of an inline member (css-text-decor-3 §3): an `em` with
// `text-emphasis` in the middle of a sentence. The fold hands over its letters, the paragraph draws the marks as it draws
// its own (EmphasisMark). Twin: MemberEmphasis.swift.

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.typography.DecorationRangePaint
import com.styleconverter.runtime.typography.EmphasisMark
import com.styleconverter.runtime.typography.TextEmphasisConfig
import com.styleconverter.runtime.typography.TextEmphasisPosition
import com.styleconverter.runtime.typography.TypographyExtractor

/** @property letter the mark that is written, or null for a drawn shape. */
data class MemberEmphasis(
    val start: Int, val end: Int, val config: TextEmphasisConfig, val letter: String?, val style: InlineSpanRing.Style,
) {
    companion object {

        /** The marks of a member with [properties] over [start] until [end] of the merged text, or null without any. */
        fun of(properties: List<IRProperty>, style: InlineSpanRing.Style, start: Int, end: Int): MemberEmphasis? {
            if (end <= start || properties.none { it.type.startsWith("TextEmphasis") }) return null
            val pairs = properties.map { it.type to it.data }
            val config = TypographyExtractor.extractTextEmphasisConfig(pairs)
            val letter = EmphasisMark.letter(pairs, config.style)
            return if (letter == null && !EmphasisMark.isShape(config.style)) null else MemberEmphasis(start, end, config, letter, style)
        }

        /**
         * The first line of the text grows by what the marks over it stand out (css-text-decor-3 §3.4): Chrome's lines, measured
         * from 13 to 24px. The lines below it do not grow here.
         */
        fun room(marks: List<MemberEmphasis>, text: String, fontPx: Float, linePx: Float?, layout: State<TextLayoutResult?>): Modifier {
            val first = marks.firstOrNull()?.takeIf { it.config.position == TextEmphasisPosition.OVER_RIGHT ||
                it.config.position == TextEmphasisPosition.OVER_LEFT } ?: return Modifier
            val px = extra(fontPx, linePx ?: (fontPx * NORMAL))
            return if (px <= 0) Modifier else Modifier.layout { measurable, constraints ->
                val drawn = measurable.measure(constraints)
                val lines = layout.value
                val at = lines?.let { DecorationRangePaint.offsetMap(text, it.layoutInput.text.text, "") }?.invoke(first.start)
                val top = if (at != null && lines.getLineForOffset(at) == 0) px.dp.roundToPx() else 0
                layout(drawn.width, drawn.height + top) { drawn.place(0, top) }
            }
        }

        /** What a mark of half the size needs above a line of [line] px that holds letters of [size] px. */
        internal fun extra(size: Float, line: Float): Int = maxOf(0f, MARK * size - (line - NORMAL * size) / 2).toInt()

        private const val MARK = 0.38f
        private const val NORMAL = 1.15f

        /** Draws [marks], whose places count in [text], when the paragraph has its lines. */
        @Composable
        fun behind(marks: List<MemberEmphasis>, text: String, fontPx: Float, currentColor: Color, layout: State<TextLayoutResult?>): Modifier {
            if (marks.isEmpty()) return Modifier
            val measurer = rememberTextMeasurer()
            return Modifier.drawBehind {
                val lines = layout.value ?: return@drawBehind
                val map = DecorationRangePaint.offsetMap(text, lines.layoutInput.text.text, "") ?: return@drawBehind
                for (m in marks) {
                    val letters = map(m.start) until map(m.end)
                    val size = m.style.fontSizePx ?: ((m.style.fontSizeEm ?: 1f) * fontPx)
                    val color = m.config.color ?: m.style.ink?.let { Color(it.r, it.g, it.b, it.a) } ?: currentColor
                    val over = m.config.position != TextEmphasisPosition.UNDER_RIGHT && m.config.position != TextEmphasisPosition.UNDER_LEFT
                    with(EmphasisMark) {
                        if (m.letter != null) marks(lines, measurer, m.letter, color, size, over, letters)
                        else shapes(lines, m.config.style, color, size, over, letters)
                    }
                }
            }
        }
    }
}
