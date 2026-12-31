package com.styleconverter.runtime.layout.position

import androidx.compose.ui.unit.Density
import com.styleconverter.runtime.page.PlacedRows.box
import com.styleconverter.runtime.page.PlacedRows.tree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Wave 62 — the width of an absolute box that declares none (CSS 2.1 §10.3.7, §10.4). */
class AbsoluteWidthTest {

    private fun mount(tip: String, host: String = "", inner: String? = null) = AbsoluteLayer.split(tree(*listOfNotNull(
        box("host", null, """Position="RELATIVE";$host"""), box("tip", "host", """Position="ABSOLUTE";Right={"px":6};Bottom={"px":6};$tip""", if (inner == null) """"text":"Your file"""" else ""),
        inner?.let { box("in", "tip", it, """"text":"Your file"""") }).toTypedArray()))!!.above.single()

    @Test fun `the width goes from the longest piece to the whole line`() {
        assertEquals(60, AbsoluteLayer.shrinkToFit(least = 40, words = 90, room = 60, most = null))
        assertEquals(40, AbsoluteLayer.shrinkToFit(least = 40, words = 90, room = 0, most = null))
        assertEquals(90, AbsoluteLayer.shrinkToFit(least = 40, words = 90, room = 200, most = null))
        assertEquals(50, AbsoluteLayer.shrinkToFit(least = 40, words = 90, room = 200, most = 50))
    }

    @Test fun `a line that may not break is one piece`() {
        assertTrue(mount("""WhiteSpace="NOWRAP"""").unbroken)
        assertTrue(mount("", host = """WhiteSpace="NOWRAP"""").unbroken)
        assertFalse(mount("").unbroken)
        assertFalse(mount("""WhiteSpace="NOWRAP"""", inner = """WhiteSpace="NORMAL"""").unbroken)
    }

    @Test fun `a share as the largest width counts from the containing block`() {
        val density = Density(2f)
        // 60% of 200 px, and around the content of 6 + 6 dp of padding.
        val content = mount("""MaxWidth={"type":"percentage","value":60};PaddingLeft={"px":6};PaddingRight={"px":6}""")
        assertEquals(120 + 24, content.most(200, density))
        // The box itself would take the share of what it is given.
        assertTrue(content.child.properties.none { it.type == "MaxWidth" })
        assertEquals(120, mount("""BoxSizing="BORDER_BOX";MaxWidth={"type":"percentage","value":60};PaddingLeft={"px":6}""").most(200, density))
        // One in px, and one of a box that two insets stretch or that has a width, stay with the box.
        assertNull(mount("""MaxWidth={"type":"length","px":60}""").most(200, density))
        assertNull(mount("""Width={"type":"length","px":60};MaxWidth={"type":"percentage","value":60}""").most(200, density))
    }

    @Test fun `an auto margin counts only between two insets and a size`() {
        fun split(css: String) = AbsoluteLayer.split(tree(box("host", null, """Position="RELATIVE""""), box("tip", "host", """Position="ABSOLUTE";$css""", """"text":"x"""")))
        val auto = """MarginLeft="auto";MarginTop="auto""""
        // One inset per axis: the margin is 0, and nothing in the box centres it any more.
        val corner = split("""Right={"px":0};Bottom={"px":0};$auto""")!!.above.single()
        assertTrue(corner.child.properties.none { it.type.startsWith("Margin") })
        val none = false to false
        assertEquals(none, corner.autoX)
        assertEquals(none, corner.autoY)
        // Between two insets they share what the size leaves.
        val across = split("""Left={"px":0};Right={"px":0};Top={"px":0};Width={"type":"length","px":40};$auto;MarginRight="auto"""")!!.above.single()
        assertEquals(true to true, across.autoX)
        assertEquals(none, across.autoY)
        val down = split("""Left={"px":0};Top={"px":0};Bottom={"px":0};Height={"type":"length","px":40};$auto""")!!.above.single()
        assertEquals(none, down.autoX)
        assertEquals(true to false, down.autoY)
        // Which side these are on, the layer does not know.
        val both = """Left={"px":0};Right={"px":0};Top={"px":0};Width={"type":"length","px":40};MarginInlineStart="auto""""
        assertNull(split(both))
        assertNotNull(split("""$both;MarginInlineEnd="auto""""))
        assertNull(split("""$both;MarginInlineEnd="auto";WritingMode="VERTICAL_RL""""))
        // A table is as wide as its content between them (position-absolute-center-007).
        assertNull(split("""Display="TABLE";Left={"px":0};Right={"px":0};Top={"px":0};$auto"""))
    }

    @Test fun `a stretched box keeps to its limits`() {
        val density = Density(2f)
        val room = """Left={"px":0};Right={"px":0};Top={"px":0};Bottom={"px":0}"""
        fun tip(css: String) = AbsoluteLayer.split(tree(box("host", null, """Position="RELATIVE""""), box("tip", "host", """Position="ABSOLUTE";$room;$css""", """"text":"x"""")))?.above?.single()
        // 100 px of content and 2 x 4 of padding, twice as many pixels; the declaration goes, the layer hands out the size.
        val most = tip("""MaxWidth={"type":"length","px":100};PaddingLeft={"px":4};PaddingRight={"px":4};MarginLeft="auto";MarginRight="auto"""")!!
        assertEquals(216, most.limitsX.of(600, 600, density))
        assertEquals(150, most.limitsX.of(150, 600, density))
        assertTrue(most.child.properties.none { it.type == "MaxWidth" })
        assertEquals(true to true, most.autoX)
        assertEquals(600, most.limitsY.of(600, 600, density))
        // A share counts from the containing block, and the minimum wins.
        assertEquals(300, tip("""MaxWidth={"type":"percentage","value":50}""")!!.limitsX.of(500, 600, density))
        assertEquals(400, tip("""MinHeight={"type":"length","px":200};MaxHeight={"type":"length","px":50}""")!!.limitsY.of(300, 300, density))
        assertEquals(200, tip("""BoxSizing="BORDER_BOX";MaxWidth={"type":"length","px":100};PaddingLeft={"px":4}""")!!.limitsX.of(600, 600, density))
        // A calc() below 0 is 0, not a negative size, on which Compose stops the app.
        assertEquals(0, tip("""MaxWidth={"type":"length","expr":"calc(50% - 300px)"}""")!!.limitsX.of(600, 600, density))
        // A negative side margin is the layer's: the box keeps its limit and stands further out. Down the page the older branch does it.
        val out = tip("""MaxWidth={"type":"length","px":20};MarginLeft={"px":-50};MarginRight={"px":4}""")!!
        assertEquals(-50f to 0f, out.pullX)
        assertEquals(listOf("MarginRight"), out.child.properties.map { it.type }.filter { it.startsWith("Margin") })
        assertEquals(48, out.limitsX.of(700, 600, density))
        assertNull(tip("""MaxHeight={"type":"length","px":20};MarginTop={"px":-50}"""))
        // Which axis a logical limit is for, a vertical box decides.
        assertNull(tip("""WritingMode="VERTICAL_RL";MaxBlockSize={"type":"length","px":100}"""))
        // The same for a box with one edge. Its negative margin takes nothing off the limit.
        val one = """Position="ABSOLUTE";Left={"px":0};Top={"px":0}"""
        fun loose(css: String) = AbsoluteLayer.split(tree(box("host", null, """Position="RELATIVE""""), box("tip", "host", "$one;$css", """"text":"x"""")))?.above?.single()
        assertEquals(60, loose("""MaxWidth={"type":"percentage","value":10};MarginLeft={"px":-100}""")!!.most(600, density))
        assertEquals(0f to -10f, loose("""MarginRight={"px":-10}""")!!.pullX)
        assertEquals(0, loose("""MaxWidth={"type":"length","expr":"calc(50% - 400px)"}""")!!.most(600, density))
        assertEquals(0, AbsoluteLayer.shrinkToFit(-40, -40, 600, null))
        // Not known in px: the older branch.
        assertNull(tip("""MaxWidth={"type":"fit-content"}"""))
        assertNull(tip("""MaxWidth={"type":"length","px":100};PaddingLeft={"original":{"v":10,"u":"PERCENT"}}"""))
        // `fit-content` is no stretch: it hugs its content, and the margins share the rest.
        val dialog = tip("""Width={"type":"fit-content"};Height={"type":"fit-content"};MarginTop="auto";MarginBottom="auto"""")!!
        assertEquals(AbsoluteMount.Extent.HUG, dialog.width)
        assertEquals(true to true, dialog.autoY)
    }

    @Test fun `a margin in a media block stays with the older branch`() {
        fun split(base: String, media: String) = AbsoluteLayer.split(tree(box("host", null, """Position="RELATIVE""""), box("tip", "host", """Position="ABSOLUTE";Left={"px":0};Right={"px":0};Top={"px":0};Width={"type":"length","px":40};$base""",
            """"text":"x","media":[{"query":"(min-width: 1px)","properties":[{"type":"MarginLeft","data":$media}]}]""")))
        assertNull(split("", "\"auto\""))
        assertNull(split("""MarginLeft="auto"""", """{"px":0}"""))
        assertNotNull(split("", """{"px":4}"""))
    }

    @Test fun `what is left goes to the auto margins`() {
        assertEquals(0, AbsoluteMount.startMargin(false to true, 40, across = true))
        assertEquals(40, AbsoluteMount.startMargin(true to false, 40, across = true))
        assertEquals(20, AbsoluteMount.startMargin(true to true, 40, across = true))
        // Too large: across it keeps its start edge, down it hangs out at both ends.
        assertEquals(0, AbsoluteMount.startMargin(true to true, -40, across = true))
        assertEquals(-20, AbsoluteMount.startMargin(true to true, -40, across = false))
        // From right to left it keeps the right one.
        assertEquals(-40, AbsoluteMount.startMargin(true to true, -40, across = true, rtl = true))
    }

    @Test fun `a box of the page around blocks is as wide as they need`() {
        fun tip(css: String, inner: String) = CanvasRootHoist.hugsBlocks(tree(box("t", null, """Position="ABSOLUTE";$css"""), box("in", "t", "", """"text":"Saved","meta":{"sourceTag":"$inner"}""")))
        assertTrue(tip("""Left={"px":20}""", "p"))
        // A line has its own width, two insets stretch the box, a width is a width.
        assertFalse(tip("""Left={"px":20}""", "span"))
        assertFalse(tip("""Left={"px":20};Right={"px":20}""", "p"))
        assertFalse(tip("""Width={"type":"length","px":60}""", "p"))
    }

    /** A label says one letter unless it is asked for whole words: "Help" beside a dot of 30px was cut. The call needs a device; its place is pinned. */
    @Test fun `the layer asks its boxes for whole words`() {
        val source = File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt").readText()
        val start = source.indexOf("AbsoluteLayer.LocalMounted provides mount.child.id")
        val end = source.indexOf("RenderComponent(mount.drawn", start)
        assertTrue("the mount of the layer was not found", start in 0 until end)
        val mount = source.substring(start, end)
        assertTrue(mount.contains("LocalWholeWords provides true"))
    }
}
