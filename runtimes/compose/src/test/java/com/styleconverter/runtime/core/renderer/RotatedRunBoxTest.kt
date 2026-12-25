package com.styleconverter.runtime.core.renderer

// Wave 56 (lane L16, U4) — the box of a rotated vertical run in a composed WPT
// capture. css-multicol/column-fill-balance-orthog-block-001: the word "TEXT"
// at `font-size: 50px; line-height: 1.2`, rotated; Chrome's lime box is
// 60 × 127 at the container's corner, Android's was 69 × 135 with the ink 4 px
// in, because this one branch kept the 4 dp label padding.

import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RotatedRunBoxTest {

    // The word's advance and its line box: 127 × (50 × 1.2).
    private val advance = 127
    private val lineBox = 60

    @Test
    fun `without label padding the rotated word is one line box wide`() {
        // Composed capture: the shared padding rule answers 0.
        assertEquals(IntSize(lineBox, advance), rotated(composedPlaceholderTextPaddingDp(composedWpt = true)))
        // Everywhere else the 4 dp breathing room stays, on both sides.
        assertEquals(IntSize(lineBox + 8, advance + 8), rotated(composedPlaceholderTextPaddingDp(composedWpt = false)))
    }

    @Test
    fun `the rotated run uses the horizontal label's padding and line-box snap`() {
        val src = source()
        val run = src.substring(src.indexOf("val verticalGlyphRun: @Composable () -> Unit = {"))
            .substringBefore("val uprightStack")
        // The same two modifiers, in the same order, as the horizontal Text.
        assertTrue(run.contains("modifier = Modifier.padding(placeholderPad).then(composedLineBoxSnap)"))
        // The hard-coded padding is gone.
        assertFalse(run.contains("padding(4.dp)"))
    }

    // Measure the rotated wrapper around a run padded by [pad] on every side.
    private fun rotated(pad: Int): IntSize {
        val child = Fake(advance + 2 * pad, lineBox + 2 * pad)
        val r = with(rotatedRunMeasurePolicy(90f)) { scope.measure(listOf(child), Constraints(maxWidth = 171, maxHeight = 250)) }
        return IntSize(r.width, r.height)
    }

    private val scope = object : MeasureScope {
        override val density: Float = 1f
        override val fontScale: Float = 1f
        override val layoutDirection: LayoutDirection = LayoutDirection.Ltr
    }

    // A run that always measures to its natural size.
    private class Fake(val w: Int, val h: Int) : Measurable {
        override val parentData: Any? = null
        override fun measure(constraints: Constraints): Placeable = object : Placeable() {
            init { measuredSize = IntSize(w, h) }
            override fun get(alignmentLine: AlignmentLine): Int = AlignmentLine.Unspecified
            override fun placeAt(position: IntOffset, zIndex: Float, layerBlock: (GraphicsLayerScope.() -> Unit)?) = Unit
        }
        override fun minIntrinsicWidth(height: Int) = w
        override fun maxIntrinsicWidth(height: Int) = w
        override fun minIntrinsicHeight(width: Int) = h
        override fun maxIntrinsicHeight(width: Int) = h
    }

    // The renderer source, found by walking up to the repo root.
    private fun source(): String {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        return File(requireNotNull(dir) { "repo root not found" }, path).readText()
    }
}
