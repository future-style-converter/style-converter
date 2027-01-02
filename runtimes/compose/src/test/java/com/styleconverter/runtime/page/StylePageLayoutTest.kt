package com.styleconverter.runtime.page

import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.page.StylePageExample.box
import com.styleconverter.runtime.page.StylePageExample.number
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Wave 60: the arithmetic of a page against the shared example numbers. Twin: SwiftUI StylePageLayoutTests.swift. */
class StylePageLayoutTest {

    @Test
    fun testExampleAInEveryGeometry() {
        val all = StylePageExample.expected("a")
        val roots = StylePageExample.roots("a")
        for (mode in listOf("capture", "page", "host")) {
            val want = all.getValue(mode).jsonObject
            val geometry = StylePageExample.geometry(mode, want)
            val layout = StylePageExample.layout(roots, geometry)
            assertEquals(mode, want.number("icbWidth"), layout.icbWidth.value, 0f)
            assertEquals(mode, want.number("flowWidth"), layout.flowWidth.value, 0f)
            // The flow is .hero (100) and .main (900).
            val page = layout.pageHeight(1000.dp)
            assertEquals(mode, want.number("pageHeight"), page.value, 0f)
            val viewport = layout.viewportHeight(page)
            assertEquals(mode, want.number("viewportHeight"), viewport.value, 0f)
            assertEquals(mode, want.box("hero").take(2), listOf(layout.flowOrigin.x.value, layout.flowOrigin.y.value))
            // .tag: right 10, bottom 10, 50 x 20 in the first screen.
            val tag = want.box("tag")
            assertEquals(mode, tag[0], (geometry.frame + layout.icbWidth - 60.dp).value, 0f)
            assertEquals(mode, tag[1], (geometry.frame + viewport - 30.dp).value, 0f)
        }
        // Without .main a page fills the screen, a hosted one ends with its content.
        val short = all.getValue("withoutMain").jsonObject
        for (mode in listOf("page", "host")) {
            val geometry = StylePageExample.geometry(mode, all.getValue(mode).jsonObject)
            val height = StylePageExample.layout(roots, geometry).pageHeight(100.dp)
            assertEquals(mode, short.getValue(mode).jsonObject.number("pageHeight"), height.value, 0f)
        }
    }

    @Test
    fun testExampleBTakesVhFromTheVisibleHeight() {
        val all = StylePageExample.expected("b")
        val roots = StylePageExample.roots("b")
        for ((key, mode) in listOf("page" to "page", "pageRotated" to "page", "capture" to "capture")) {
            val want = all.getValue(key).jsonObject
            val layout = StylePageExample.layout(roots, StylePageExample.geometry(mode, want))
            assertEquals(key, want.number("flowWidth"), layout.flowWidth.value, 0f)
            // .hero is 50vh; before the first measurement a picture is at its floor.
            val hero = want.box("hero")
            assertEquals(key, hero[3], layout.viewportHeight(0.dp).value / 2, 0f)
            // The body: h1 (40) and .hero inside padding 20, which comes on top of at least 100vh in an app.
            val flow = (40 + hero[3]).dp
            assertEquals(key, want.number("bodyHeight"), layout.bodyHeight(flow).value, 0f)
            assertEquals(key, want.number("pageHeight"), layout.pageHeight(flow).value, 0f)
        }
    }

    @Test
    fun testThePictureFollowsItsContentAndAnAppDoesNot() {
        val roots = StylePageExample.roots("b")
        val picture = StylePageExample.layout(roots, StylePageGeometry.capture())
        assertEquals(568f, picture.viewportHeight(400.dp).value, 0f)
        assertEquals(1000f, picture.viewportHeight(1032.dp).value, 0f)
        assertNull(picture.fixedViewportHeight)
        val page = StylePageExample.layout(roots, StylePageGeometry.page(360.dp, 640.dp))
        assertEquals(640f, page.viewportHeight(1032.dp).value, 0f)
        assertEquals(640.dp, page.fixedViewportHeight)
    }

    @Test
    fun testAnAppsPageIsCutAtItsBottomEdge() {
        assertEquals(1060f, StylePageGeometry.page(360.dp, 640.dp).clipBottomPx(1060f, 0f), 0f)
        assertEquals(1060f, StylePageGeometry.host(360.dp, 640.dp).clipBottomPx(1060f, 0f), 0f)
        assertEquals(1_001_060f, StylePageGeometry.capture().clipBottomPx(1060f, 16f), 0f)
    }
}
