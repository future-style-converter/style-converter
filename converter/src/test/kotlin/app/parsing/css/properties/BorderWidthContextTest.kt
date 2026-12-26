package app.parsing.css.properties

// Wave 56, lane L8 U3: `em` border widths and `border-width: inherit` need the element's font
// size and its parent. The first document is the extracted fixture of WPT
// CSS2/cascade/inherit-computed-002, verbatim: both borders are 16px there, because `inherit`
// takes the parent's COMPUTED 16px and not `1em` again on the child's own 32px font.

import app.irmodels.IRComponent
import app.irmodels.IRPropertySerializer
import app.parsing.css.cssParsing
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class BorderWidthContextTest {

    private val sides = listOf("BorderTopWidth", "BorderRightWidth", "BorderBottomWidth", "BorderLeftWidth")

    private fun roots(components: String): List<IRComponent> =
        cssParsing(Json.parseToJsonElement("""{"components":{$components}}""").jsonObject).components

    /** The wire `data` of one property, as every runtime reads it. */
    private fun data(c: IRComponent, type: String): JsonObject = c.properties
        .map { Json.encodeToJsonElement(IRPropertySerializer, it).jsonObject }
        .last { it["type"]!!.jsonPrimitive.content == type }["data"]!!.jsonObject

    private fun px(c: IRComponent, type: String = "BorderTopWidth"): Double = data(c, type)["px"]!!.jsonPrimitive.double

    @Test
    fun `inherit-computed-002 has 16px borders on the box and on the paragraph`() {
        val div = roots(
            """"wpt__CSS2__cascade__inherit-computed-002__0":{"properties":{"border-width":"1em","border-style":"solid",
               "padding":"0.5em"},"children":{"cascade__inherit-computed-002__0__0":{"properties":{"font-size":"2em",
               "border-width":"inherit","border-style":"solid"},"_text":"All borders are the same thickness.","_tag":"p"}}}"""
        ).single()
        val p = div.children!!.single()
        sides.forEach { assertEquals(16.0, px(div, it), it); assertEquals(16.0, px(p, it), it) }
        // The author's spelling stays beside the number.
        assertEquals("""{"original":{"v":1.0,"u":"EM"}}""", data(div, "BorderTopWidth")["original"].toString())
        assertEquals("inherit", data(p, "BorderTopWidth")["original"]!!.jsonPrimitive.content)
    }

    @Test
    fun `em counts from the element's own computed font size, through the tree`() {
        val outer = roots(
            """"a":{"properties":{"font-size":"20px"},"children":{"b":{"properties":{"font-size":"150%"},
               "children":{"c":{"properties":{"border":"0.5em solid red","border-inline-start-width":"1em"}}}}}}"""
        ).single()
        val c = outer.children!!.single().children!!.single()
        assertEquals(15.0, px(c))                             // 20px * 150% * 0.5
        assertEquals(30.0, px(c, "BorderInlineStartWidth"))   // logical longhands resolve em too
    }

    @Test
    fun `rem counts from the root and not from the element`() {
        // fixtures/properties/borders/border-widths.json, Width_Rem_0_25: 4px, was 0 (wave 57).
        val a = roots(""""a":{"properties":{"font-size":"40px","border-width":"0.25rem","border-style":"solid"}}""").single()
        sides.forEach { assertEquals(4.0, px(a, it), it) }
        assertEquals("""{"original":{"v":0.25,"u":"REM"}}""", data(a, "BorderTopWidth")["original"].toString())
        // The font size of an h1 is not known here, but `rem` does not need it.
        assertEquals(8.0, px(roots(""""a":{"properties":{"border-top-width":"0.5rem"},"_tag":"h1"}""").single()))
    }

    @Test
    fun `an unknown font size or an undrawn parent border leaves the parser's value`() {
        // `larger` and a UA-sized tag are not decidable here; nothing is guessed.
        assertEquals(0.0, px(roots(""""a":{"properties":{"font-size":"larger","border-top-width":"1em"}}""").single()))
        assertEquals(0.0, px(roots(""""a":{"properties":{"border-top-width":"1em"},"_tag":"h1"}""").single()))
        // The parent declares a width but no style, so it draws no border to inherit from.
        val a = roots(""""a":{"properties":{"border-width":"9px"},"children":{"b":{"properties":{"border-width":"inherit"}}}}""")
        assertEquals(3.0, px(a.single().children!!.single()))
    }

    @Test
    fun `widths that were already final are untouched`() {
        val a = roots(""""a":{"properties":{"border-width":"thin 2px 3pt 0","font-size":"40px"}}""").single()
        assertEquals(listOf(1.0, 2.0, 4.0, 0.0), sides.map { px(a, it) })
    }
}
