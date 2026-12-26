package com.styleconverter.runtime.content

// Wave 58, lane L25, U6: the hidden item of WPT css-lists/
// counter-reset-reversed-display-none (per-test IR). Its generated number
// inherits `visibility: hidden` only as the item's own text.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class BeforeAsOwnTextHiddenTest {

    private val pseudos = Json.parseToJsonElement(
        """{"before":{"properties":{"content":"\"2\""},"_text":"2","_lossy":true,
           "_lossyReasons":["generated-content-baked"]}}""").jsonObject
    private val counter = IRProperty("CounterIncrement", Json.parseToJsonElement("""[{"name":"foo","value":-1}]"""))
    private fun item(vararg more: IRProperty) =
        IRComponent(id = "i", name = "i", properties = listOf(counter) + more, pseudos = pseudos, role = "ws-after")

    @Test
    fun `the number of a hidden item is the item's own text`() {
        val out = BeforeAsOwnText.resolve(item(IRProperty("Visibility", Json.parseToJsonElement("\"HIDDEN\""))), pseudos)
        assertEquals("2", out._text)
        assertNull(out.pseudos!!["before"])
    }

    @Test
    fun `a visible sibling keeps the wrapper`() {
        val visible = item()
        assertSame(visible, BeforeAsOwnText.resolve(visible, pseudos))
    }
}
