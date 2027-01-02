package com.styleconverter.runtime.layout

// Wave 60. The measuring half of BoxLine: blocks stacked as in the Column, the
// groups between them on lines. Twin: Renderer/BoxLineLayout.swift on SwiftUI.

import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.styleconverter.runtime.core.renderer.composedDefaultLineHeightPx
import com.styleconverter.runtime.spacing.NegativeSideMargin
import com.styleconverter.runtime.typography.InterFontFamily
import com.styleconverter.runtime.typography.inline.ShiftedSpanLineGrowth
import kotlin.math.roundToInt

/** Per child: its alignment, the space behind it, a `<br>`. */
internal data class BoxLineMark(val align: BoxLine.Align, val space: Boolean, val breaks: Boolean, val raise: Float = 0f,
    /** Holds text, so it has a baseline, also when a parent only asks for a height. */
    val textual: Boolean = false,
    /** A native control draws no text a parent could ask for its baseline. */
    val control: BoxLine.Control? = null,
    val onEdge: Boolean = false,
    /** NegativeSideMargin.pull */
    val pull: NegativeSideMargin.Pull = NegativeSideMargin.Pull())

/**
 * [content] emits exactly one layout node per child, in the order of [marks]. A child
 * no group names is out of the flow: it stands at the top of what follows it.
 */
@Composable
internal fun BoxLineLayout(
    groups: List<BoxLine.Group>,
    marks: List<BoxLineMark>,
    strut: BoxLine.Strut,
    anchor: Float,
    /** `white-space: nowrap`: no line breaks but at a `<br>`; what has no room leaves the box (css-text-3 §3). */
    unbroken: Boolean = false,
    content: @Composable () -> Unit,
) {
    // Asked for its sizes by every shrinking box around it: the answers are kept (IntrinsicMemo).
    Layout(content = content, measurePolicy = RememberedSizes(MeasurePolicy { measurables, constraints ->
        val loose = Constraints(maxWidth = constraints.maxWidth)
        val available = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else Float.POSITIVE_INFINITY
        val placeables = measurables.map { it.measure(loose) }
        val x = IntArray(measurables.size)
        val y = IntArray(measurables.size)
        var top = 0f
        var widest = 0f
        for (group in groups) {
            val indices = group.indices.filter { it < placeables.size }
            if (indices.isEmpty()) continue
            if (!group.isLine) {
                val i = indices[0]
                y[i] = top.roundToInt()
                top += placeables[i].height
                widest = maxOf(widest, placeables[i].width.toFloat())
                continue
            }
            val placed = BoxLine.place(indices.mapIndexed { n, i ->
                val p = placeables[i]
                val line = p[LastBaseline]
                BoxLine.Box(
                    width = pulled(p.width, marks[i].pull.sum * strut.density, p.width >= available || NegativeSideMargin.counted(p)), height = p.height.toFloat(),
                    // §10.8.1: a box without a line stands on its bottom edge.
                    baseline = marks[i].control?.let { p.height - it.below * strut.density } ?: if (marks[i].onEdge) p.height.toFloat() else if (line == AlignmentLine.Unspecified) BoxLine.guessedBaseline(p.height.toFloat(), strut, marks[i].textual) else minOf(line, p.height).toFloat(),
                    align = marks[i].align, spaceAfter = marks[i].space, breaks = marks[i].breaks, raise = marks[i].raise,
                    glued = unbroken && n > 0)
            }, available, strut, anchor)
            indices.forEachIndexed { n, i ->
                val back = if (placeables[i].width >= available || NegativeSideMargin.counted(placeables[i])) 0f else marks[i].pull.back(layoutDirection == LayoutDirection.Rtl) * strut.density
                x[i] = (placed.x[n] + back).roundToInt()
                y[i] = (top + placed.y[n]).roundToInt()
            }
            top += placed.height
            widest = maxOf(widest, placed.width)
        }
        // Lines at the start need no more room than they take; the others need the whole line.
        val width = if (anchor > 0f && constraints.hasBoundedWidth) constraints.maxWidth else kotlin.math.ceil(widest).toInt()
        val taken = groups.flatMapTo(HashSet()) { it.indices }
        val first = groups.firstOrNull()?.indices?.firstOrNull() ?: 0
        layout(width.coerceIn(constraints.minWidth, constraints.maxWidth), top.roundToInt().coerceIn(constraints.minHeight, constraints.maxHeight)) {
            placeables.forEachIndexed { i, p ->
                if (i !in taken) y[i] = if (i < first) 0 else y.getOrElse(i - 1) { 0 }
                p.placeRelative(x[i], y[i])
            }
        }
    }))
}

/** The place of a box [width] wide in a line; [counted]: the margins are in that width already (NegativeSideMargin.counted). */
internal fun pulled(width: Int, pull: Float, counted: Boolean): Float =
    if (pull == 0f || counted) width.toFloat() else maxOf(0f, width + pull)

/** The strut of a block with the resolved text [style] (CSS 2.1 §10.8.1), in the pixels of the screen: the line is
 *  measured in them, and its letters stand on whole ones. */
@Composable
internal fun boxLineStrut(style: TextStyle): BoxLine.Strut {
    val measurer: TextMeasurer = rememberTextMeasurer()
    val size = if (style.fontSize.isSp) style.fontSize.value else 16f
    val height = if (style.lineHeight.isSp) style.lineHeight.value else composedDefaultLineHeightPx(true, size)
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val (up, down) = ShiftedSpanLineGrowth.box(size * density, height * density)
    // `Animated`: places that are not rounded to whole pixels. The space of Inter is 4.5px wide, not 4.
    val face = style.copy(fontSize = size.sp, fontFamily = style.fontFamily ?: InterFontFamily, textMotion = TextMotion.Animated)
    // From the place of its two ends: the width of a short line is rounded up (BoringLayout), and two such widths differ by 4.
    val blank = measurer.measure("x x", face, softWrap = false, maxLines = 1)
    val space = blank.getHorizontalPosition(2, usePrimaryDirection = true) - blank.getHorizontalPosition(1, usePrimaryDirection = true)
    // The measured space is in pixels already.
    return BoxLine.Strut(up, down, space = kotlin.math.abs(space), halfX = size * 0.27f * density,
        size = size * density, density = density)
}
