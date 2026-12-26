package com.styleconverter.runtime.borders

import com.styleconverter.runtime.borders.radius.commonShape
import org.junit.Assert.assertEquals
import org.junit.Test

/** Wave 58: the inner edge of a border when `Path.op` cannot compute a cut. Sets stand for areas. */
class CommonShapeTest {

    private val box = (1..9).toSet()
    private val cuts = listOf(box, box - 1, box - 3, box - 9)

    @Test
    fun `the shapes are cut with each other`() {
        assertEquals(box - 1 - 3 - 9, commonShape(cuts) { a, b -> a intersect b })
        assertEquals(box, commonShape(listOf(box)) { _, _ -> error("one shape has no cut") })
    }

    @Test
    fun `a failed cut leaves the shape as it was`() {
        // One corner fails: the others still count.
        assertEquals(box - 1 - 9, commonShape(cuts) { a, b -> if (3 !in b) null else a intersect b })
        // All fail: the plain inner box, never an empty shape.
        assertEquals(box, commonShape(cuts) { _, _ -> null })
    }
}
