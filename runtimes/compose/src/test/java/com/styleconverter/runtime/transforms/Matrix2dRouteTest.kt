package com.styleconverter.runtime.transforms

// Wave 58 (lane L24, U2) — a 2D matrix() is drawn by its exact matrix.

import com.styleconverter.runtime.CorpusTree
import com.styleconverter.runtime.CorpusTree.has
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Matrix2dRouteTest {

    @Test
    fun `the matrix of 3d-transform-outgoing takes the exact route and moves first`() {
        val config = CorpusTree.of("css-view-transitions", "3d-transform-outgoing")
            .filter { it.has("Transform") }
            .map { c -> TransformExtractor.extractTransformConfig(c.properties.map { it.type to it.data }) }
            // The page has a second one, matrix(1,0,0,1,200,0): take the one that turns.
            .single { c -> c.functions.any { it is TransformFunction.Matrix && it.values[1] != 0f } }
        assertTrue("exact route", TransformMatrixComposer.takesMatrixPath(config))
        // 100 x 100 box, origin 50px 50px: the middle goes to 50 + (20, 100).
        val h = TransformMatrixComposer.ctm(config, 1f, 100f, 100f, 50f, 50f).planeHomography()
        assertEquals(70f, h[0] * 50 + h[1] * 50 + h[2], 0.01f)
        assertEquals(150f, h[3] * 50 + h[4] * 50 + h[5], 0.01f)
        // Its corner: 70 - 50 x 0.804738 + 50 x 0.310617.
        assertEquals(45.29f, h[2], 0.01f)
    }
}
