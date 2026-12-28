package com.styleconverter.runtime.page

// Wave 60, round 8 (lane android): offset-path, and what goes with it.
// Every document is a sample of the property gallery as the converter writes it; each test was seen failing without its rule.

import com.styleconverter.runtime.layout.advanced.MotionPath
import com.styleconverter.runtime.layout.advanced.OffsetPathExtractor
import com.styleconverter.runtime.layout.advanced.OffsetPathValue
import com.styleconverter.runtime.layout.advanced.OffsetRotateValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleMotionPathTest {

    private fun root(doc: String) = PageExcerpts.root(doc)

    private fun config(doc: String) = OffsetPathExtractor.extractOffsetPathConfig(root(doc).let { it.children?.firstOrNull { c -> c.properties.any { p -> p.type.startsWith("Offset") } } ?: it }
        .properties.map { it.type to it.data })

    /** css-motion-1 §2.1: the shape of `path()` is read as written. */
    @Test fun aPathIsRead() = assertTrue(config(path).toString().contains("M 30 90 L 120 30"))

    /** §2.2: a distance in per cent is a share of the whole path; an open path ends at its end. */
    @Test fun aDistanceIsAShare() {
        assertEquals(70f, MotionPath.along(config(distance), 100f, closed = false), 0.01f)
    }

    /** §2.3: `offset-rotate: 0deg` keeps the box upright, `auto` turns it with the path. */
    @Test fun aFixedAngleDoesNotTurn() {
        assertEquals(0f, MotionPath.turn(config(upright).offsetRotate, 33f), 0.01f)
        assertEquals(33f, MotionPath.turn(config(path).offsetRotate, 33f), 0.01f)
    }

    private val path = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-07-with__0__0__0-1015","name":"gallery-07-with__0__0__0","properties":[{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"Width","data":{"type":"length","px":150}},{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":112}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}}]},
{"id":"gallery-07-with__0__0__0__0-1016","name":"gallery-07-with__0__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":34}},{"type":"Height","data":{"type":"length","px":18}},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.7686274509803922},"original":"#3b82c4"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":"#fff"}},{"type":"OffsetPath","data":{"type":"path-string","path":"M 30 90 L 120 30"}}],"slot":{"parent":"gallery-07-with__0__0__0-1015"},"text":"Go"}]}
"""
    private val distance = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-07-with__0__1__0-1018","name":"gallery-07-with__0__1__0","properties":[{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"Width","data":{"type":"length","px":150}},{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":112}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}}]},
{"id":"gallery-07-with__0__1__0__0-1019","name":"gallery-07-with__0__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":34}},{"type":"Height","data":{"type":"length","px":18}},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.7686274509803922},"original":"#3b82c4"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":"#fff"}},{"type":"OffsetPath","data":{"type":"path-string","path":"M 20 60 H 130"}},{"type":"OffsetDistance","data":{"type":"percentage","value":70}}],"slot":{"parent":"gallery-07-with__0__1__0-1018"},"text":"Go"}]}
"""
    private val upright = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-07-with__0__2__0-1021","name":"gallery-07-with__0__2__0","properties":[{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"Width","data":{"type":"length","px":150}},{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":112}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}}]},
{"id":"gallery-07-with__0__2__0__0-1022","name":"gallery-07-with__0__2__0__0","properties":[{"type":"Width","data":{"type":"length","px":34}},{"type":"Height","data":{"type":"length","px":18}},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.7686274509803922},"original":"#3b82c4"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":"#fff"}},{"type":"OffsetPath","data":{"type":"path-string","path":"M 30 20 L 130 100"}},{"type":"OffsetDistance","data":{"type":"percentage","value":50}},{"type":"OffsetRotate","data":{"type":"angle","deg":0}}],"slot":{"parent":"gallery-07-with__0__2__0-1021"},"text":"Go"}]}
"""
}
