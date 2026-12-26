package com.styleconverter.runtime.typography

// Wave 58 (L2 U6). Must fail when a text box is left out of the rule.

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Test

class LtrInsideRtlTest {

    /** wave57-final css-contain/contain-body-dir-001: an rtl body, an ltr paragraph; names shortened. */
    private val body = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"bd__0-011","name":"bd__0","properties":[{"type":"Width","data":{"type":"length","px":200}},{"type":"Direction","data":"RTL"}],"meta":{"role":"body-root","lang":"en"},"pseudos":{"before":{"properties":{"content":"\"\"","width":"100px","height":"100px","background":"orange","display":"block"}}}},{"id":"bd__0-012","name":"bd__0","properties":[{"type":"Direction","data":"LTR"}],"slot":{"parent":"bd__0-011"},"text":"Test passes if the orange square is in the upper-left corner.","meta":{"sourceTag":"p","lang":"en"}}]}"""))[0]

    @Test
    fun `an ltr paragraph in an rtl body turns the direction back`() {
        val text = body.children!!.single()
        assertEquals(true, LtrInsideRtl.applies(text, ltr = true, insideRtl = true))
        assertEquals("nothing to turn", false, LtrInsideRtl.applies(text, ltr = true, insideRtl = false))
        assertEquals("rtl itself", false, LtrInsideRtl.applies(body, ltr = false, insideRtl = true))
        assertEquals("inherits", false, LtrInsideRtl.applies(
            text.copy(properties = emptyList()), ltr = true, insideRtl = true))
    }
}
