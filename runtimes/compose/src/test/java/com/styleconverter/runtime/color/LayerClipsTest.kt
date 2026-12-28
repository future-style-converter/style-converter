package com.styleconverter.runtime.color

import androidx.compose.ui.Modifier
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.page.PageExcerpts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 60 (lane android): every background layer has a box of its own, on rows of a page as the converter writes them. */
class LayerClipsTest {

    private fun pairs(c: IRComponent) = c.properties.map { it.type to it.data }
    private fun config(doc: String) = ColorExtractor.extractColorConfig(pairs(PageExcerpts.root(doc)))

    /** css-backgrounds-3 §2.4: the one gradient of a box that does not clip is cut at its padding box. */
    @Test fun oneLayerIsCutAtItsBox() {
        val box = config(LayerRows.paddingBox)
        assertTrue(box.backgroundClipInsets!!.hasInsets)
        fun nodes(c: ColorConfig) = ColorApplier.applyColors(Modifier, c).foldIn(0) { n, _ -> n + 1 }
        assertEquals(nodes(box.copy(backgroundClipInsets = null)) + 2, nodes(box))
    }

    /** `background-clip: text, border-box`: the letters take the first layer, the box keeps the second. */
    @Test fun lettersAndABox() {
        val root = PageExcerpts.root(LayerRows.overBox)
        val box = ColorExtractor.extractColorConfig(pairs(root))
        assertFalse(box.suppressBackgroundImage)
        assertEquals(BackgroundImageConfig.None, box.backgroundImages[0])
        assertTrue(box.backgroundImages[1] is BackgroundImageConfig.LinearGradient)
        assertNotNull(LayerClips.letterImage(root.properties))
        assertNull(LayerClips.letterImage(PageExcerpts.root(LayerRows.paddingBox).properties))
    }
}
