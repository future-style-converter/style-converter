package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.page.PlacedRows.box
import com.styleconverter.runtime.page.PlacedRows.tree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

/** Wave 62 — `Cart <em style="position:absolute;top:0">3</em>` in an inline-block laid itself out for ever, and the app stood still. */
class StaticPlaceReportTest {

    /** The layer places the box: the box below it no longer looks for its place. */
    @Test fun `what the layer draws has no place to find`() {
        val host = tree(box("card", null, """Position="RELATIVE""""), box("body", "card"),
            box("badge", "body", """Position="ABSOLUTE";Top={"px":0}""", """"text":"3""""))
        val mount = AbsoluteLayer.split(AncestorLift.resolve(host, layered = true))!!.above.single()
        assertNotNull(mount.child.staticPlace)
        assertNull(mount.drawn.staticPlace)
        assertEquals(mount.child.id, mount.drawn.id)
    }

    @Test fun `a share of the box lies before its corner`() {
        val place = StaticPlace(x = true, y = true)
        assertEquals(40, place.begin(corner = 40f, share = 0f, size = 20))
        assertEquals(30, place.begin(corner = 40f, share = 0.5f, size = 20))
        assertEquals(20, place.begin(corner = 40f, share = 1f, size = 20))
    }

    /** The loop needs a device to show; what set it off is kept out of the layer here. */
    @Test fun `the layer reads no coordinates while it places`() {
        val layer = File("src/main/java/com/styleconverter/runtime/layout/position/AbsoluteLayer.kt").readText()
        assertFalse(Regex("\\bcoordinates\\b").containsMatchIn(layer.substringAfter("fun Render(").substringBefore("fun shrinkToFit")))
    }
}
