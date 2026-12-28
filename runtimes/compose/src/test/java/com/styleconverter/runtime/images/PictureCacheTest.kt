package com.styleconverter.runtime.images

// Wave 60, round 9: the decoded pictures of an app's pages have a limit, and a picture that comes later is found.

import com.styleconverter.runtime.core.ir.IRAttrs
import com.styleconverter.runtime.core.ir.IRComponent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class PictureCacheTest {

    private fun cache(limit: Long) = PictureCache<Int>(limit) { _, bytes -> bytes.toLong() }

    @Test fun theLeastUsedGoesFirst() {
        val c = cache(100)
        c["a"] = 40; c["b"] = 40
        assertEquals(40, c["a"])
        c["c"] = 40
        assertNull(c["b"])
        assertEquals(listOf(40, 40), listOf(c["a"], c["c"]))
        assertEquals(80L, c.size)
    }

    @Test fun fiftyPicturesStayWithinTheLimit() {
        val c = cache(100)
        repeat(50) { c["p$it"] = 30 }
        assertEquals(3, c.count)
        assertTrue(c.size <= 100)
    }

    /** The newest one stays, however large: it is on screen. Setting a key twice counts it once. */
    @Test fun oneLargePictureStays() {
        val c = cache(100)
        c["a"] = 50; c["big"] = 500
        assertEquals(1, c.count)
        assertEquals(500, c["big"])
        c["big"] = 60
        assertEquals(60L, c.size)
        c.clear()
        assertEquals(0L, c.size)
    }

    @Test fun theLimitIsAShareOfTheMemory() {
        assertEquals(32L shl 20, PictureCache.limit(256L shl 20))
        assertEquals(64L shl 20, PictureCache.limit(4L shl 30))
    }

    /** A file that was not there is looked for again, and asked for once as long as nothing changes. */
    @Test fun aPictureThatComesLaterIsTried() {
        val dir = Files.createTempDirectory("pictures").toFile()
        try {
            DocumentImageRegistry.configure(dir)
            repeat(3) { assertNull(DocumentImageRegistry.resolve("late.txt")) }
            assertEquals(1, DocumentImageRegistry.lastReport.requested)
            File(dir, "late.txt").writeText("no picture")
            repeat(3) { assertNull(DocumentImageRegistry.resolve("late.txt")) }
            assertEquals(2, DocumentImageRegistry.lastReport.requested)
            assertEquals(listOf("late.txt"), DocumentImageRegistry.lastReport.declined)
        } finally {
            DocumentImageRegistry.clear()
            dir.deleteRecursively()
        }
    }

    /** What a screen reader says of a picture is its `alt` text. */
    @Test fun aPictureHasItsAltText() {
        fun picture(alt: String?, text: String? = null) =
            IRComponent(id = "p", name = "p", properties = emptyList(), attrs = IRAttrs(src = "a.png", alt = alt), _text = text)
        assertEquals("A red kite", ReplacedImageContent.description(picture(" A red kite ")))
        assertEquals("A red kite", ReplacedImageContent.description(picture(null, "A red kite")))
        assertNull(ReplacedImageContent.description(picture("")))
        assertNull(ReplacedImageContent.description(picture(null)))
    }
}
