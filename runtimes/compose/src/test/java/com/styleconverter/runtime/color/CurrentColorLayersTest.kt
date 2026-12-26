package com.styleconverter.runtime.color

// Wave 58 (lane L11) — css-color-4 §5: `currentcolor` inside shadows, drop-shadow() and gradients is the element's own
// colour (css-color/currentcolor-003). Twin: CurrentColorLayersTests.swift.

import androidx.compose.ui.graphics.Color
import com.styleconverter.runtime.layout.flexbox.VerticalFlexAxes
import com.styleconverter.runtime.typography.TextStyleApplier
import com.styleconverter.runtime.typography.inline.FirstLetterLaneDocs as Docs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrentColorLayersTest {
    @Test fun `every layer gets the green of the element`() {
        val span = Docs.root(Docs.currentColor003).children!!.single()
        val layers = setOf("BoxShadow", "TextShadow", "Filter", "BackgroundImage")
        assertEquals(4, span.properties.count { it.type in layers && "currentColor" in it.data.toString() })
        CurrentColorLayers.resolve(span.properties).filter { it.type in layers }.forEach {
            assertFalse(it.type, "\"original\":\"currentColor\"" in it.data.toString().replace(" ", ""))
            assertTrue(it.type, "0.5019607843137255" in it.data.toString())
        }
    }

    @Test fun `the list the text is painted from has the colour too`() {
        val span = Docs.root(Docs.currentColor003).children!!.single()
        val list = VerticalFlexAxes.flowList(span, span.properties)
        val green = Color(0f, 0.5019607843137255f, 0f)
        assertEquals(green, TextStyleApplier.extractTextStyle(list).shadow?.color)
    }
}
