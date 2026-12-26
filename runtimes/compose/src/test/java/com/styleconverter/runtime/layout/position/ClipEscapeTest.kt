package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Test

/** Wave 58 (lane L1): a clip does not cut a positioned box that a box outside the clip contains. Twin: SwiftUI ClipEscapeTests.swift. */
class ClipEscapeTest {

    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    private val outOfFlow = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-color__clip-opacity-out-of-flow__0-092","name":"wpt__css-color__clip-opacity-out-of-flow__0","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":250}},{"type":"Height","data":{"type":"length","px":250}},{"type":"WillChange","data":[{"type":"property-name","name":"transform"}]}]},
        {"id":"clip-opacity-out-of-flow__0__0-093","name":"clip-opacity-out-of-flow__0__0","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":300}},{"type":"Height","data":{"type":"length","px":300}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"translateX","x":{"px":0}}]}}],"slot":{"parent":"wpt__css-color__clip-opacity-out-of-flow__0-092"}},
        {"id":"clip-opacity-out-of-flow__0__0__0-094","name":"clip-opacity-out-of-flow__0__0__0","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}}],"slot":{"parent":"clip-opacity-out-of-flow__0__0-093"}},
        {"id":"clip-opacity-out-of-flow__0__0__0__0-095","name":"clip-opacity-out-of-flow__0__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":300}},{"type":"Height","data":{"type":"length","px":300}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Opacity","data":{"alpha":0.5,"original":{"type":"number","value":0.5}}}],"slot":{"parent":"clip-opacity-out-of-flow__0__0__0-094"}},
        {"id":"clip-opacity-out-of-flow__0__0__0__0__0-096","name":"clip-opacity-out-of-flow__0__0__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":400}},{"type":"Height","data":{"type":"length","px":400}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"clip-opacity-out-of-flow__0__0__0__0-095"}},
        {"id":"clip-opacity-out-of-flow__0__0__0__0__0__0-097","name":"clip-opacity-out-of-flow__0__0__0__0__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":400}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"clip-opacity-out-of-flow__0__0__0__0__0-096"},"meta":{"role":"ws-after"}},
        {"id":"clip-opacity-out-of-flow__0__0__0__0__0__1-098","name":"clip-opacity-out-of-flow__0__0__0__0__0__1","properties":[{"type":"Position","data":"FIXED"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":400}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"clip-opacity-out-of-flow__0__0__0__0__0-096"}}
        ]}
    """.trimIndent()

    /** The clipping box is two levels down, below a box that must stay as it is. */
    private fun clipOf(roots: List<IRComponent>) = roots[0].children!!.single().children!!.single()

    @Test
    fun `the clip moves below the positioned boxes`() {
        val before = roots(outOfFlow)
        val after = PagePlacement.rewrite(before)
        // Nothing else moved: the transformed box above still clips.
        assertEquals(before[0].properties, after[0].properties)
        assertEquals(before[0].children!!.single().properties, after[0].children!!.single().properties)
        val clip = clipOf(after)
        assertEquals(listOf("Width", "Height"), clip.properties.map { it.type })
        val group = clip.children!!.single()
        // One opacity group around both halves; the red paint went into the clipped copy.
        assertEquals(listOf("Width", "Height", "Opacity"), group.properties.map { it.type })
        val (layer, blue, green) = group.children!!
        assertEquals(clipOf(before).properties + layer.properties.last(), layer.properties)
        val red = layer.children!!.single()
        assertEquals(listOf("Width", "Height", "BackgroundColor"), red.properties.map { it.type })
        // The yellow copy is empty, and the escaping boxes follow it unchanged.
        assertEquals(null, red.children!!.single().children)
        val escaping = clipOf(before).children!!.single().children!!.single().children!!
        assertEquals(escaping, listOf(blue, green))
    }

    @Test
    fun `a box with an inset, or a clip with padding, stays as it is`() {
        for (doc in listOf(
            outOfFlow.replace("""{"type":"Position","data":"FIXED"}""", """{"type":"Position","data":"FIXED"},{"type":"Top","data":{"px":5}}"""),
            outOfFlow.replace(""""px":200}}]""", """"px":200}},{"type":"PaddingTop","data":{"px":5}}]"""),
        )) {
            assertEquals(roots(doc), ClipEscape.rewrite(roots(doc)))
        }
    }
}
