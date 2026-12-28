package com.styleconverter.runtime.page

// Wave 60, round 8 (lane android): the corner of a dotted side, the tiles of a border picture, dashes in a gap.
// Every document is a sample of the property gallery as the converter writes it; each test was seen failing without its rule.

import com.styleconverter.runtime.borders.image.BorderImageExtractor
import com.styleconverter.runtime.borders.image.BorderImageRepeatValue
import com.styleconverter.runtime.borders.image.BorderImageTiles
import com.styleconverter.runtime.borders.sides.BorderSideExtractor
import com.styleconverter.runtime.borders.sides.MixedBorderMitre
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleBordersTest {

    private fun root(doc: String) = PageExcerpts.root(doc)

    private fun cuts(doc: String) = MixedBorderMitre.cuts(BorderSideExtractor.extractBorderConfig(root(doc).properties.map { it.type to it.data }))

    /** css-backgrounds-3 §4.4: a dotted side shares its two corners with the solid ones; other mixes are not cut. */
    @Test fun aDottedSideSharesItsCorners() {
        assertEquals(listOf(true, true, false, false), cuts(dottedTop))
        assertEquals(listOf(false, true, true, false), cuts(dottedEnd))
        assertEquals(listOf(false, false, false, false), cuts(dashedTop))
    }

    /** css-backgrounds-3 §5.5: `round` fits a whole number of tiles, `space` spreads the room, `repeat` starts in the middle. */
    @Test fun theTilesOfABorderPicture() {
        val config = BorderImageExtractor.extractBorderImageConfig(root(rounded).properties.map { it.type to it.data })
        assertEquals(BorderImageRepeatValue.ROUND, config.repeatHorizontal)
        val tiles = BorderImageTiles.along(90f, 20f, config.repeatHorizontal)
        assertEquals(5, tiles.size)
        assertEquals(90f, tiles.last().endInclusive, 0.01f)
        assertEquals(18f, tiles[1].start, 0.01f)
        assertEquals(listOf(2f, 24f, 46f, 68f), BorderImageTiles.along(90f, 20f, BorderImageRepeatValue.SPACE).map { it.start })
        assertTrue(BorderImageTiles.along(90f, 20f, BorderImageRepeatValue.REPEAT).any { it.start == 35f })
    }

    private val dottedTop = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-10-with__0__10__0-1302","name":"gallery-10-with__0__10__0","properties":[{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Width","data":{"type":"length","px":130}},{"type":"Height","data":{"type":"length","px":80}},{"type":"BorderTopWidth","data":{"px":8}},{"type":"BorderRightWidth","data":{"px":8}},{"type":"BorderBottomWidth","data":{"px":8}},{"type":"BorderLeftWidth","data":{"px":8}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.2,"g":0.2549019607843137,"b":0.3333333333333333},"original":"#334155"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.2,"g":0.2549019607843137,"b":0.3333333333333333},"original":"#334155"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.2,"g":0.2549019607843137,"b":0.3333333333333333},"original":"#334155"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.2,"g":0.2549019607843137,"b":0.3333333333333333},"original":"#334155"}},{"type":"BorderBlockStartStyle","data":"DOTTED"}]}]}
"""
    private val dottedEnd = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-11-with__0__5__0-1352","name":"gallery-11-with__0__5__0","properties":[{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Width","data":{"type":"length","px":130}},{"type":"Height","data":{"type":"length","px":80}},{"type":"BorderTopWidth","data":{"px":8}},{"type":"BorderRightWidth","data":{"px":8}},{"type":"BorderBottomWidth","data":{"px":8}},{"type":"BorderLeftWidth","data":{"px":8}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.2,"g":0.2549019607843137,"b":0.3333333333333333},"original":"#334155"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.2,"g":0.2549019607843137,"b":0.3333333333333333},"original":"#334155"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.2,"g":0.2549019607843137,"b":0.3333333333333333},"original":"#334155"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.2,"g":0.2549019607843137,"b":0.3333333333333333},"original":"#334155"}},{"type":"BorderInlineEndStyle","data":"DOTTED"}]}]}
"""
    private val dashedTop = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-10-with__0__7__0-1296","name":"gallery-10-with__0__7__0","properties":[{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Width","data":{"type":"length","px":130}},{"type":"Height","data":{"type":"length","px":80}},{"type":"BorderTopWidth","data":{"px":8}},{"type":"BorderRightWidth","data":{"px":8}},{"type":"BorderBottomWidth","data":{"px":8}},{"type":"BorderLeftWidth","data":{"px":8}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"DASHED"},{"type":"BorderTopColor","data":{"srgb":{"r":0.2,"g":0.2549019607843137,"b":0.3333333333333333},"original":"#334155"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.2,"g":0.2549019607843137,"b":0.3333333333333333},"original":"#334155"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.2,"g":0.2549019607843137,"b":0.3333333333333333},"original":"#334155"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.2,"g":0.2549019607843137,"b":0.3333333333333333},"original":"#334155"}}]}]}
"""
    private val rounded = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-13-with__0__6__0-1483","name":"gallery-13-with__0__6__0","properties":[{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Width","data":{"type":"length","px":130}},{"type":"Height","data":{"type":"length","px":80}},{"type":"BorderTopWidth","data":{"px":20}},{"type":"BorderRightWidth","data":{"px":20}},{"type":"BorderBottomWidth","data":{"px":20}},{"type":"BorderLeftWidth","data":{"px":20}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"BorderImageSlice","data":{"top":{"type":"number","value":100},"right":{"type":"number","value":100},"bottom":{"type":"number","value":100},"left":{"type":"number","value":100}}},{"type":"BorderImageSource","data":{"type":"url","url":"data:image/png,"}},{"type":"BorderImageRepeat","data":"ROUND"}]}]}
"""
}
