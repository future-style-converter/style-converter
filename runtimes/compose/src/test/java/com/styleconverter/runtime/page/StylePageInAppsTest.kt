package com.styleconverter.runtime.page

// Wave 60, round 9: what an app meets and a test picture does not.

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.color.PageWindow
import com.styleconverter.runtime.layout.position.PagePlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StylePageInAppsTest {

    /** A document without blocks is an empty page: no block, one gap of nothing, a page as high as the screen. */
    @Test fun anEmptyDocumentIsAnEmptyPage() {
        val page = StylePageDocument.parse("""{"irVersion":2,"minReaderVersion":2,"components":[]}""")
        assertTrue(page.roots.isEmpty())
        assertEquals(Color.White, page.canvasColor)
        assertTrue(StylePageRefusal.of(PagePlacement.rewrite(page.roots), true, null).isEmpty())
        val walk = RootWalk.of(page.roots, emptyList(), collapsedRootStackGapsPx(emptyList()))
        assertEquals(listOf(0f), walk.pulls.gapsPx)
        assertEquals(0f, walk.pulls.totalPx, 0f)
        val layout = StylePageExample.layout(page.roots, StylePageGeometry.page(390.dp, 800.dp))
        assertEquals(800f, layout.pageHeight(0.dp).value, 0f)
    }

    /** css-backgrounds-3 §2.4: the window stays where it is while the page moves under it; the place on the sheet does not change. */
    @Test fun aFixedBackgroundUsesTheVisibleWindow() {
        val screen = Size(390f, 800f)
        for (scrolled in listOf(0, 250, 1000)) {
            // A box 1200px down the sheet, seen in the window.
            val corner = PageWindow.onSheet(Offset(20f, 1200f - scrolled), scrolled)
            assertEquals(Offset(20f, 1200f), corner)
            val area = PageWindow.area(corner, screen, scrolled)
            assertEquals(screen, area.size)
            assertEquals(Offset(-20f, scrolled - 1200f), area.offset)
        }
    }
}
