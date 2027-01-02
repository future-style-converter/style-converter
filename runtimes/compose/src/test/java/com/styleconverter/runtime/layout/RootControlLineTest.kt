package com.styleconverter.runtime.layout

// Wave 58 (lane L29, U4) — controls that are children of <body> share a line.
// Twin: RootControlLineTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class RootControlLineTest {
    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    @Test fun `two buttons are one line between the roots around them`() {
        val roots = roots(BUTTONS)
        val out = RootControlLine.rewrite(roots)
        assertEquals(listOf(roots[0].id, roots[1].id + "#line", roots[3].id), out.map { it.id })
        assertEquals(listOf(roots[1], roots[2]), out[1].children)
        assertSame("once", out, RootControlLine.rewrite(out))
    }

    @Test fun `a hidden input takes no place in the line`() {
        val roots = roots(INPUTS)
        // The composer drops it (wave 64), so the two others alone are roots.
        assertEquals(listOf("image", "file"), roots.map { it.attrs?.type })
        assertEquals(roots, RootControlLine.rewrite(roots).single().children)
    }

    @Test fun `a flex body and a lone control keep their roots`() {
        val roots = roots(BUTTONS)
        val flex = listOf(roots[0].copy(properties = listOf(IRProperty("Display", JsonPrimitive("FLEX"))))) + roots.drop(1)
        assertSame(flex, RootControlLine.rewrite(flex))
        val lone = listOf(roots[0], roots[1], roots[3], roots[2])
        assertSame(lone, RootControlLine.rewrite(lone))
    }

    private companion object {
        /** css-position/overlay/overlay-button-appearance, verbatim converter wire. */
        const val BUTTONS = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__overlay__overlay-button-appearance__0-031","name":"wpt__css-position__overlay__overlay-button-appearance__0","properties":[{"type":"Overlay","data":"AUTO"}],"meta":{"role":"body-root"}},{"id":"wpt__css-position__overlay__overlay-button-appearance__1-032","name":"wpt__css-position__overlay__overlay-button-appearance__1","properties":[{"type":"Overlay","data":"AUTO"}],"text":"one","meta":{"sourceTag":"button","role":"ws-after"}},{"id":"wpt__css-position__overlay__overlay-button-appearance__2-033","name":"wpt__css-position__overlay__overlay-button-appearance__2","properties":[{"type":"Overlay","data":"AUTO"}],"text":"two","meta":{"sourceTag":"button","role":"ws-after"}},{"id":"wpt__css-position__overlay__overlay-button-appearance__3-034","name":"wpt__css-position__overlay__overlay-button-appearance__3","properties":[{"type":"Overlay","data":"AUTO"}],"text":"popover"}]}"""
        /** css-ui/appearance-auto-input-non-widget-001, verbatim converter wire. */
        const val INPUTS = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-ui__appearance-auto-input-non-widget-001__0-028","name":"wpt__css-ui__appearance-auto-input-non-widget-001__0","properties":[{"type":"Appearance","data":{"type":"auto"}}],"meta":{"sourceTag":"input","role":"ws-after","attrs":{"type":"hidden","value":"abc"}}},{"id":"wpt__css-ui__appearance-auto-input-non-widget-001__1-029","name":"wpt__css-ui__appearance-auto-input-non-widget-001__1","properties":[{"type":"Appearance","data":{"type":"auto"}}],"meta":{"sourceTag":"input","role":"ws-after","attrs":{"type":"image","value":"def"}}},{"id":"wpt__css-ui__appearance-auto-input-non-widget-001__2-030","name":"wpt__css-ui__appearance-auto-input-non-widget-001__2","properties":[{"type":"Appearance","data":{"type":"auto"}}],"meta":{"sourceTag":"input","attrs":{"type":"file"}}}]}"""
    }
}
