package com.styleconverter.runtime.page

// Wave 60, round 8 (lane android): markers inside, with a picture, and in the letters of their item.
// Every document is a sample of the property gallery as the converter writes it; each test was seen failing without its rule.

import com.styleconverter.runtime.lists.InsideSymbolMarker
import com.styleconverter.runtime.lists.ListMarkerOwnStyle
import com.styleconverter.runtime.lists.ListMarkerPicture
import com.styleconverter.runtime.lists.ListStyleExtractor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleListsTest {

    private fun root(doc: String) = PageExcerpts.root(doc)

    private fun config(list: com.styleconverter.runtime.core.ir.IRComponent) = ListStyleExtractor.extractListStyleConfig(list.properties.map { it.type to it.data })

    /** css-lists-3 §3.1.1: the marker inherits from its item, so it stands on the item's own line. */
    @Test fun aMarkerHasTheLettersOfItsItem() {
        val item = root(numbers).children!!.first()
        val style = ListMarkerOwnStyle.applied(TextStyle(fontSize = 16.sp, lineHeight = 30.sp), item)
        assertEquals(PageExcerpts.px(item, "FontSize") ?: 16.0, style.fontSize.value.toDouble(), 0.01)
        assertTrue(style.lineHeight != 30.sp)
    }

    /** css-lists-3 §3.5: a disc inside is the first thing in the first line; the text begins behind it. */
    @Test fun aDiscInsideMovesTheFirstLine() {
        val list = root(inside)
        val item = list.children!!.first()
        val advance = InsideSymbolMarker.advance(config(list), "\u2022", 13f)!!
        assertTrue(advance > 10f)
        val plan = InsideSymbolMarker.plan(config(list), item, advance)!!
        assertEquals(advance.toDouble(), PageExcerpts.px(plan.item, "TextIndent")!!, 0.01)
        // A number is joined to the text, and a marker outside takes no room.
        assertNull(InsideSymbolMarker.advance(config(list), "1.", 13f))
        assertNull(InsideSymbolMarker.plan(config(root(numbers)), item, advance))
    }

    /** css-lists-3 §3.3: the picture of the list is the marker of its items, and its line is as high as it. */
    @Test fun aPictureIsTheMarker() {
        val list = root(picture)
        val item = list.children!!.first()
        assertTrue(ListMarkerPicture.url(item, list.properties.map { it.type to it.data })!!.startsWith("data:image/"))
        assertNull(ListMarkerPicture.url(item, emptyList()))
        assertEquals(27f, ListMarkerPicture.drop(42f, 15f), 0f)
        assertEquals(27.0 + (PageExcerpts.px(item, "PaddingTop") ?: 0.0), PageExcerpts.px(ListMarkerPicture.lowered(item, 27f), "PaddingTop")!!, 0.01)
    }

    private val numbers = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-29-with__0__10__0-2965","name":"gallery-29-with__0__10__0","properties":[{"type":"Width","data":{"type":"length","px":110}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":30}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"ListStyleType","data":"decimal"}],"meta":{"sourceTag":"ul"}},
{"id":"gallery-29-with__0__10__0__0-2966","name":"gallery-29-with__0__10__0__0","properties":[{"type":"LineHeight","data":{"original":{"type":"length","px":22}}}],"slot":{"parent":"gallery-29-with__0__10__0-2965"},"text":"Apples","meta":{"sourceTag":"li","markerText":"1."}},
{"id":"gallery-29-with__0__10__0__1-2967","name":"gallery-29-with__0__10__0__1","properties":[{"type":"LineHeight","data":{"original":{"type":"length","px":22}}}],"slot":{"parent":"gallery-29-with__0__10__0-2965"},"text":"Pears","meta":{"sourceTag":"li","markerText":"2."}},
{"id":"gallery-29-with__0__10__0__2-2968","name":"gallery-29-with__0__10__0__2","properties":[{"type":"LineHeight","data":{"original":{"type":"length","px":22}}}],"slot":{"parent":"gallery-29-with__0__10__0-2965"},"text":"Plums","meta":{"sourceTag":"li","markerText":"3."}}]}
"""
    private val inside = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-29-with__0__13__0-2980","name":"gallery-29-with__0__13__0","properties":[{"type":"Width","data":{"type":"length","px":110}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":24}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"ListStylePosition","data":"INSIDE"}],"meta":{"sourceTag":"ul"}},
{"id":"gallery-29-with__0__13__0__0-2981","name":"gallery-29-with__0__13__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8588235294117647,"g":0.9176470588235294,"b":0.996078431372549},"original":"#dbeafe"}},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":4}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"gallery-29-with__0__13__0-2980"},"text":"Apples","meta":{"sourceTag":"li"}},
{"id":"gallery-29-with__0__13__0__1-2982","name":"gallery-29-with__0__13__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8588235294117647,"g":0.9176470588235294,"b":0.996078431372549},"original":"#dbeafe"}},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":4}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"gallery-29-with__0__13__0-2980"},"text":"Pears","meta":{"sourceTag":"li"}},
{"id":"gallery-29-with__0__13__0__2-2983","name":"gallery-29-with__0__13__0__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8588235294117647,"g":0.9176470588235294,"b":0.996078431372549},"original":"#dbeafe"}},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":4}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"gallery-29-with__0__13__0-2980"},"text":"Plums","meta":{"sourceTag":"li"}}]}
"""
    private val picture = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-29-with__0__12__0-2975","name":"gallery-29-with__0__12__0","properties":[{"type":"Width","data":{"type":"length","px":90}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":60}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"ListStyleImage","data":{"type":"url","url":"data:image/png,"}}],"meta":{"sourceTag":"ul"}},
{"id":"gallery-29-with__0__12__0__0-2976","name":"gallery-29-with__0__12__0__0","properties":[{"type":"LineHeight","data":{"original":{"type":"length","px":36}}},{"type":"Height","data":{"type":"length","px":36}}],"slot":{"parent":"gallery-29-with__0__12__0-2975"},"text":"Apples","meta":{"sourceTag":"li"}},
{"id":"gallery-29-with__0__12__0__1-2977","name":"gallery-29-with__0__12__0__1","properties":[{"type":"LineHeight","data":{"original":{"type":"length","px":36}}},{"type":"Height","data":{"type":"length","px":36}}],"slot":{"parent":"gallery-29-with__0__12__0-2975"},"text":"Pears","meta":{"sourceTag":"li"}},
{"id":"gallery-29-with__0__12__0__2-2978","name":"gallery-29-with__0__12__0__2","properties":[{"type":"LineHeight","data":{"original":{"type":"length","px":36}}},{"type":"Height","data":{"type":"length","px":36}}],"slot":{"parent":"gallery-29-with__0__12__0-2975"},"text":"Plums","meta":{"sourceTag":"li"}}]}
"""
}
