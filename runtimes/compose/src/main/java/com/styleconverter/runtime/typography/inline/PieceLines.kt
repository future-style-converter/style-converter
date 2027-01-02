package com.styleconverter.runtime.typography.inline

// Wave 60, round 3. The drawing half of LinePieces: every piece is one node of a plain
// Layout, so a parent may ask for its least and its greatest width (a SubcomposeLayout
// refuses that). BoxLine.place makes the lines.
//
// A label is as wide as its text rounded up to whole px; over a sentence the parts add up
// to a word. So a word tells its true advance through [LocalLineAdvance] (the label writes
// it where it gets its layout), and only the place of a piece is rounded.

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.layout.BoxLine
import com.styleconverter.runtime.layout.FloatBand
import com.styleconverter.runtime.layout.FloatBandSlot
import com.styleconverter.runtime.layout.FloatClear
import com.styleconverter.runtime.layout.FloatFlowItems
import com.styleconverter.runtime.layout.FloatMirror
import com.styleconverter.runtime.layout.LocalInlineAtomRunMember
import com.styleconverter.runtime.layout.place
import com.styleconverter.runtime.layout.pulled
import com.styleconverter.runtime.spacing.NegativeSideMargin
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** Where a label leaves the width of its one line, and where each of its letters ends when that is asked. */
internal class LineAdvance(val wantsLetters: Boolean = false) {
    var width = Float.NaN
    var letters: FloatArray? = null
}

/** null outside a line of pieces. */
internal val LocalLineAdvance = compositionLocalOf<LineAdvance?> { null }

/** @param word draws words of the container's own text; [box] an atom or a member's words. */
@Composable
internal fun PieceLines(
    pieces: List<LinePieces.Piece>,
    strut: BoxLine.Strut,
    anchor: Float,
    indent: Float,
    rtl: Boolean,
    justify: Boolean,
    /** Wave 60 (floats): what stands beside these lines, read when they are placed. */
    band: FloatBandSlot? = null,
    /** Wave 60, round 5: what is too much for the line, or for the lines there may be, ends in "…". */
    ellipsis: LineEllipsis.Rule? = null,
    word: @Composable (LinePieces.Piece) -> Unit,
    box: @Composable (LinePieces.Piece) -> Unit,
) {
    val advances = remember(pieces) { pieces.map { LineAdvance(ellipsis != null) } }
    val policy = remember(pieces, strut, anchor, indent, rtl, justify, band, ellipsis) {
        val own = PiecePolicy(pieces, advances, strut, anchor, indent, rtl, justify, band, ellipsis)
        // Beside floats the same question has another answer in another place.
        if (band == null) com.styleconverter.runtime.layout.RememberedSizes(own) else own }
    val controls = remember(pieces) { pieces.map { if (it.isAtom) it.box?.let(BoxLine::control) else null } }
    Layout(measurePolicy = policy, content = {
        pieces.forEachIndexed { i, piece ->
            val control = controls[i]
            Box(if (control == null) Modifier else Modifier.padding(start = control.start.dp, end = control.end.dp)) {
                // A piece has one direction, that of its level; an atom keeps the container's.
                val direction = if (piece.isAtom) LocalLayoutDirection.current else if (piece.level % 2 == 1) LayoutDirection.Rtl else LayoutDirection.Ltr
                if (!piece.breaks) CompositionLocalProvider(LocalLineAdvance provides if (piece.isAtom) null else advances[i],
                    LocalLayoutDirection provides direction,
                    // The line places a control: no line space of its own.
                    LocalInlineAtomRunMember provides (control != null || LocalInlineAtomRunMember.current)) {
                    if (piece.box == null) word(piece) else box(piece)
                }
            }
        }
        // The mark is always there, and placed only when it is needed.
        if (ellipsis != null) Box { CompositionLocalProvider(LocalLineAdvance provides null) { word(LinePieces.Piece(LineEllipsis.MARK, null)) } }
    })
}

private class PiecePolicy(
    val pieces: List<LinePieces.Piece>, val advances: List<LineAdvance>, val strut: BoxLine.Strut,
    val anchor: Float, val indent: Float, val rtl: Boolean, val justify: Boolean, val band: FloatBandSlot?,
    val ellipsis: LineEllipsis.Rule?,
) : MeasurePolicy {

    /** `position: relative` moves the drawing (and the baseline it reports), not the place in the line. */
    private val moved = pieces.map { it.box?.let(LinePieces::movedDown) ?: 0f }
    private val textual = pieces.map { it.isAtom && it.box?.let(BoxLine::isTextual) == true }
    private val edges = pieces.map { it.isAtom && it.box?.let(BoxLine::standsOnEdge) == true }
    // Wave 60, round 8: css-inline-3 `baseline-source: first` — the box stands on its first line, not its last.
    private val firsts = pieces.map { p -> p.isAtom && LinePieces.standsOnFirstLine(p.box) }
    private val pulls = pieces.map { if (it.isAtom && it.float == null) NegativeSideMargin.pull(it.box?.properties.orEmpty()) else NegativeSideMargin.Pull() }
    private val controls = pieces.map { if (it.isAtom) it.box?.let(BoxLine::control) else null }

    private fun line(i: Int, width: Float, height: Float, baseline: Float): BoxLine.Box {
        val piece = pieces[i]
        val from = piece.box
        if (piece.float != null) return BoxLine.Box(width, height, 0f, float = piece.float, clear = FloatMirror.turned(FloatClear.extract(from!!.properties), rtl))
        val control = controls[i]
        return BoxLine.Box(width = width, height = height,
            baseline = control?.let { height - it.below * strut.density } ?: if (edges[i]) height else baseline, stretches = piece.hangs,
            align = from?.let(BoxLine::align) ?: BoxLine.Align.BASELINE, raise = from?.let { BoxLine.raise(it, strut) } ?: 0f,
            breaks = piece.breaks, glued = piece.glued, soft = piece.soft, hang = if (!piece.hangs) 0f else if (piece.text.isBlank()) width
                // `white-space: pre-wrap` keeps every space of a row of them, and all hang.
                else strut.space * piece.text.trimEnd(LINED_END).takeLastWhile { it == '\u00A0' }.length.coerceAtLeast(1), level = piece.level)
    }

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val loose = Constraints(maxWidth = constraints.maxWidth)
        // A word is never narrower than itself; a box shrinks to the line (CSS 2.1 §10.3.9).
        val placeables = measurables.take(pieces.size).mapIndexed { i, m -> m.measure(if (pieces[i].isAtom) loose else Constraints()) }
        val boxes = placeables.mapIndexed { i, p ->
            val base = p[if (firsts[i]) FirstBaseline else LastBaseline].let { if (it == AlignmentLine.Unspecified) it else it - (moved[i] * density).roundToInt() }
            val advance = advances[i].width
            // The label's width is the advance rounded up; anything else has room of its own around it.
            val width = if (!advance.isNaN() && p.width - advance in 0f..1.01f) advance
                else pulled(p.width, pulls[i].sum * strut.density, constraints.hasBoundedWidth && p.width >= constraints.maxWidth || NegativeSideMargin.counted(p))
            line(i, width, p.height.toFloat(), if (base == AlignmentLine.Unspecified) p.height.toFloat() else (if (p.height == 0) base else minOf(base, p.height)).toFloat())
        }
        val available = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else Float.POSITIVE_INFINITY
        val all = place(boxes, available, justify)
        val mark = if (ellipsis == null || band?.read() != null) null else measurables[pieces.size].measure(Constraints())
        val cut = mark?.let { m -> LineEllipsis.applied(ellipsis!!, all, boxes,
            BoxLine.Box(m.width.toFloat(), m.height.toFloat(), m[LastBaseline].let { if (it == AlignmentLine.Unspecified) m.height else it }.toFloat()), available, indent,
            // A member with edges of its own has more than its letters: it goes as a whole.
            letters = { i -> advances[i].letters?.takeIf { placeables[i].width - advances[i].width in 0f..1.01f } },
        ) { line, start -> BoxLine.place(line, available, strut, anchor, start, rtl) } }
        val placed = cut?.lines ?: all
        band?.give(placed.floats)
        band?.firstLeft = (band.read()?.lineRoom(0.0, 1.0)?.left ?: 0.0).toFloat()
        val width = if (anchor > 0f && constraints.hasBoundedWidth) constraints.maxWidth else ceil(placed.width).toInt()
        val whole = width.coerceIn(constraints.minWidth, constraints.maxWidth)
        val ends = placed.lines.mapTo(HashSet()) { it.end - 1 }
        return layout(whole, placed.height.roundToInt().coerceIn(constraints.minHeight, constraints.maxHeight)) {
            if (cut != null) mark.place(cut.x.roundToInt(), cut.y.roundToInt())
            placeables.forEachIndexed { i, p ->
                if (cut != null && i >= cut.cut.end) return@forEachIndexed
                val y = placed.y[i].roundToInt()
                // Appendix E: a float is painted above the grounds in the line.
                if (pieces[i].isAtom) p.placeRelative((placed.x[i] + if (p.width >= available || NegativeSideMargin.counted(p)) 0f else pulls[i].back(rtl) * strut.density).roundToInt(), y, if (pieces[i].float != null) 1f else 0f)
                else {
                    // In a line that begins at the right, left-to-right words have their first letter on the left all the
                    // same, and the letters of the others end at the right edge of their label.
                    val room = if (pieces[i].level % 2 == 0) boxes[i].width else p.width.toFloat()
                    val left = if (rtl) whole - placed.x[i] - room else placed.x[i]
                    // A paragraph sets its letters between two pixels; a word on a whole one makes the spaces uneven.
                    val rest = left - floor(left)
                    // css-text-3 §4.1.2: the space at the end of a line hangs, and the line under a link does not run under it.
                    val seen = if (cut != null && i == cut.cut.end - 1) cut.cut.width else if (i in ends && pieces[i].text.endsWith(LINED_END)) boxes[i].width - boxes[i].hang else null
                    if (seen != null) p.placeWithLayer(floor(left).toInt(), y) { translationX = rest; clip = true; shape = UpTo(seen) }
                    else if (rest < 0.02f) p.place(floor(left).toInt(), y) else p.placeWithLayer(floor(left).toInt(), y) { translationX = rest }
                }
            }
        }
    }

    /** The lines in the room there is, or in what the floats beside them leave (CSS 2.1 §9.5). */
    private fun place(boxes: List<BoxLine.Box>, available: Float, justify: Boolean): BoxLine.Placed {
        val floats = (band?.read() ?: FloatBand(available.toDouble()).takeIf { pieces.any { it.float != null } })?.takeIf { available.isFinite() } ?: return BoxLine.place(boxes, available, strut, anchor, indent, rtl, justify)
        // A label is a whole number of px high: over many lines the part of a pixel would add up past the end of the float.
        val height = strut.up + strut.down
        val cut = boxes.mapIndexed { i, b ->
            if (pieces[i].isAtom || b.height <= height || b.height - height >= 1.5f) b else b.copy(height = height, baseline = minOf(b.baseline, strut.up)) }
        return BoxLine.place(cut, floats.copy(width = available.toDouble()), strut, anchor, indent, rtl, justify)
    }

    private fun widths(measurables: List<IntrinsicMeasurable>, ask: (IntrinsicMeasurable) -> Int, available: Float) =
        BoxLine.place(measurables.take(pieces.size).mapIndexed { i, m -> line(i, ask(m).toFloat(), 0f, 0f) }, available, strut, 0f, indent, rtl).width

    /** min-content: every line as short as it can be. */
    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        ceil(widths(measurables, { it.minIntrinsicWidth(height) }, 0f)).toInt()

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        ceil(widths(measurables, { it.maxIntrinsicWidth(height) }, Float.POSITIVE_INFINITY)).toInt()

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int = tall(measurables, width, density)
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int = tall(measurables, width, density)

    private fun tall(measurables: List<IntrinsicMeasurable>, width: Int, density: Float): Int {
        val available = if (width == Constraints.Infinity) Float.POSITIVE_INFINITY else width.toFloat()
        val boxes = measurables.take(pieces.size).mapIndexed { i, m ->
            // A label is as wide as its word rounded up. Over a line the parts of a pixel add up to a word, and a flex row
            // was a line higher than the text in it: half a pixel less is right for the sum.
            val widest = m.maxIntrinsicWidth(Constraints.Infinity).toFloat()
            val own = if (pieces[i].float != null && width != Constraints.Infinity) FloatFlowItems.askedWidth(pieces[i].box!!, widest.toInt(), width, density).toFloat()
                else minOf(if (pieces[i].isAtom) widest else widest - 0.5f, available)
            val height = m.minIntrinsicHeight(if (own.isFinite()) ceil(own).toInt() else Constraints.Infinity).toFloat()
            // No baseline here: a box as high as the line stands on it, a higher one with its bottom.
            line(i, own, height, if (pieces[i].isAtom) BoxLine.guessedBaseline(height, strut, textual[i]) else minOf(height, strut.up))
        }
        val placed = place(boxes, available, justify = false)
        band?.give(placed.floats)
        val count = ellipsis?.lines?.takeIf { it < placed.lines.size } ?: return placed.height.roundToInt()
        return placed.lines.take(count).sumOf { it.height.toDouble() }.roundToInt()
    }
}

/** What LinePieces puts behind the last space of a word with a line under it. */
private const val LINED_END = '\uFEFF'

/** A label up to [width]; above and below it nothing is cut. */
private class UpTo(val width: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(Rect(-size.height, -size.height, width, size.height * 2))
}
