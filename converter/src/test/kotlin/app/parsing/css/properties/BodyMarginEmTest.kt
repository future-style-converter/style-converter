package app.parsing.css.properties

// Wave 57, lane L1 U1: `body { margin-left: 5em }` reached the canvas readers without a px value and
// counted as 0. The first two documents are the extracted bodies of WPT
// css-pseudo/first-letter-exclude-block-child-marker and -inline-child-marker, verbatim.

import app.irmodels.IRComponent
import app.irmodels.IRPropertySerializer
import app.parsing.css.cssParsing
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class BodyMarginEmTest {

    private fun root(component: String): IRComponent =
        cssParsing(Json.parseToJsonElement("""{"components":{"b":$component}}""").jsonObject).components.single()

    /** The wire `data` of one property as text, exactly what a runtime decodes. */
    private fun data(c: IRComponent, type: String): String = c.properties
        .map { Json.encodeToJsonElement(IRPropertySerializer, it).jsonObject }
        .single { it["type"]!!.jsonPrimitive.content == type }["data"].toString()

    @Test
    fun `a body em margin counts from the body's own font size`() {
        val b = root("""{"properties":{"margin-left":"5em","font-size":"12px"},"_role":"body-root"}""")
        assertEquals("""{"px":60.0,"original":{"v":5.0,"u":"EM"}}""", data(b, "MarginLeft"))
    }

    @Test
    fun `a body without a font size uses the initial 16px`() {
        val b = root("""{"properties":{"margin-left":"5em"},"_role":"body-root"}""")
        assertEquals("""{"px":80.0,"original":{"v":5.0,"u":"EM"}}""", data(b, "MarginLeft"))
    }

    @Test
    fun `auto, percent and px body margins keep their form`() {
        // The eight css-contain documents with `margin-right: auto` on the body must not change.
        val b = root("""{"properties":{"margin-right":"auto","margin-top":"10%","margin-left":"8px"},"_role":"body-root"}""")
        assertEquals("\"auto\"", data(b, "MarginRight"))
        assertEquals("10.0", data(b, "MarginTop"))
        assertEquals("""{"px":8.0}""", data(b, "MarginLeft"))
    }

    @Test
    fun `an unknown body font size leaves the em alone`() {
        val b = root("""{"properties":{"margin-left":"5em","font-size":"larger"},"_role":"body-root"}""")
        assertEquals("""{"original":{"v":5.0,"u":"EM"}}""", data(b, "MarginLeft"))
    }

    @Test
    fun `an em margin of an ordinary element is not rewritten`() {
        val div = root("""{"properties":{"margin-left":"5em"},"_tag":"p"}""")
        assertEquals("""{"original":{"v":5.0,"u":"EM"}}""", data(div, "MarginLeft"))
    }
}
