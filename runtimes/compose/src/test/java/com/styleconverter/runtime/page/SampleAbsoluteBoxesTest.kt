package com.styleconverter.runtime.page

// Wave 60, round 8 (lane android): absolute boxes, their order and their containing block.
// Every document is a sample of the property gallery as the converter writes it; each test was seen failing without its rule.

import com.styleconverter.runtime.layout.position.AbsoluteLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleAbsoluteBoxesTest {

    /** CSS 2.2 appendix E: the box with the higher `z-index` is painted later, wherever it stands in the document. */
    @Test fun theHigherLevelIsPaintedLater() {
        val mounts = AbsoluteLayer.split(PageExcerpts.root(levels))!!.above
        assertEquals(2, mounts.size)
        assertTrue(mounts[0].level > mounts[1].level)
    }

    /** css-will-change-1 §3: `will-change: transform` makes a box the containing block of its absolute children. */
    @Test fun willChangeHoldsAbsoluteChildren() {
        val card = PageExcerpts.root(willChange).children!!.single()
        assertEquals(1, AbsoluteLayer.split(card)!!.above.size)
        // Without an absolute child the box keeps its own path.
        assertNull(AbsoluteLayer.split(card.copy(children = card.children!!.filterNot { c -> c.properties.any { it.type == "Position" } })))
    }

    private val levels = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-06-with__0__5__0-928","name":"gallery-06-with__0__5__0","properties":[{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"Width","data":{"type":"length","px":150}},{"type":"Position","data":"RELATIVE"},{"type":"ZIndex","data":{"value":0,"original":{"type":"integer","value":0}}},{"type":"Height","data":{"type":"length","px":100}}]},
{"id":"gallery-06-with__0__5__0__0-929","name":"gallery-06-with__0__5__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":10}},{"type":"Left","data":{"px":10}},{"type":"Width","data":{"type":"length","px":80}},{"type":"Height","data":{"type":"length","px":55}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9490196078431372,"g":0.6941176470588235,"b":0.20392156862745098},"original":"#f2b134"}},{"type":"ZIndex","data":{"value":2,"original":{"type":"integer","value":2}}}],"slot":{"parent":"gallery-06-with__0__5__0-928"},"text":"First"},
{"id":"gallery-06-with__0__5__0__1-930","name":"gallery-06-with__0__5__0__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"ZIndex","data":{"value":1,"original":{"type":"integer","value":1}}},{"type":"Top","data":{"px":40}},{"type":"Left","data":{"px":50}},{"type":"Width","data":{"type":"length","px":80}},{"type":"Height","data":{"type":"length","px":55}},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.7686274509803922},"original":"#3b82c4"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":"#fff"}}],"slot":{"parent":"gallery-06-with__0__5__0-928"},"text":"Second"}]}
"""
    private val willChange = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-08-with__0__2__0-1133","name":"gallery-08-with__0__2__0","properties":[{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"Width","data":{"type":"length","px":150}},{"type":"Position","data":"RELATIVE"},{"type":"ZIndex","data":{"value":0,"original":{"type":"integer","value":0}}},{"type":"Height","data":{"type":"length","px":110}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"MarginTop","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"}]},
{"id":"gallery-08-with__0__2__0__0-1134","name":"gallery-08-with__0__2__0__0","properties":[{"type":"Width","data":{"type":"length","px":90}},{"type":"Height","data":{"type":"length","px":50}},{"type":"WillChange","data":[{"type":"property-name","name":"transform"}]},{"type":"MarginTop","data":{"px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.8666666666666667,"g":0.8666666666666667,"b":0.8666666666666667},"original":{"r":221,"g":221,"b":221}}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"gallery-08-with__0__2__0-1133"},"text":"Card","meta":{"runs":[{"text":"Card"},{"child":"gallery-08-with__0__2__0__0__0"}]}},
{"id":"gallery-08-with__0__2__0__0__0-1135","name":"gallery-08-with__0__2__0__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Right","data":{"px":0}},{"type":"Bottom","data":{"px":0}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":"#fff"}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":6}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":6}},{"type":"Width","data":{"type":"length","px":26.0156}},{"type":"Height","data":{"type":"length","px":16}},{"type":"MarginTop","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.7686274509803922,"g":0.3333333333333333,"b":0.23137254901960785},"original":{"r":196,"g":85,"b":59}}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"gallery-08-with__0__2__0__0-1134"},"text":"New"}]}
"""
}
