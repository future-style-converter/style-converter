package com.styleconverter.runtime.sizing

import androidx.compose.ui.unit.Density
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.DynamicValueResolver
import com.styleconverter.runtime.layout.flexbox.FlexFlowItem
import com.styleconverter.runtime.layout.position.AbsoluteMount
import com.styleconverter.runtime.layout.position.InlineSides
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Wave 61 — sizes, bases and insets that hold a share and a length together. Twin: BoxSizeMathTests.swift. */
class BoxSizeMathTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun expr(type: String, text: String) = p(type, """{"expr":"$text"}""")
    private fun box(vararg own: IRProperty) = IRComponent(id = "b", name = "b", properties = own.toList())

    private fun resolved(type: String, text: String, width: Float?, height: Float?): String? =
        DynamicValueResolver.resolve(listOf(expr(type, text)), emptyMap(),
            DynamicValueResolver.Context(containingBlockWidthPx = width, containingBlockHeightPx = height)).properties.singleOrNull()?.data?.toString()

    @Test fun aHeightCountsFromTheHeight() {
        assertEquals("""{"px":60.0}""", resolved("Height", "calc(100% - 40px)", 150f, 100f))
        assertEquals("""{"px":30.0}""", resolved("MinHeight", "max(30px, 20%)", 150f, 100f))
        assertEquals("""{"px":25.0}""", resolved("MaxBlockSize", "clamp(10px, 30%, 25px)", 150f, 100f))
    }

    /** CSS 2.1 §10.5 and §10.7: `auto`, `none`, and a minimum without its share. */
    @Test fun withoutAHeightToCountFrom() {
        for (type in listOf("Height", "BlockSize", "MaxHeight", "MaxBlockSize")) assertNull(type, resolved(type, "calc(100% - 40px)", 150f, null))
        assertEquals("""{"px":40.0}""", resolved("MinHeight", "calc(50% + 40px)", 150f, null))
        assertEquals("""{"expr":"calc(50% + 4px)"}""", resolved("Width", "calc(50% + 4px)", null, null))
    }

    /** The same for a percentage alone; `height: 50%` stays with the layout. */
    @Test fun aLimitInPerCentCountsFromTheHeight() {
        fun limit(type: String, height: Float?) = DynamicValueResolver.resolve(listOf(p(type, """{"type":"percentage","value":50}""")), emptyMap(),
            DynamicValueResolver.Context(containingBlockWidthPx = 150f, containingBlockHeightPx = height)).properties.singleOrNull()?.data?.toString()
        for (type in listOf("MinHeight", "MaxHeight")) {
            assertEquals("""{"type":"length","px":40.0}""", limit(type, 80f))
            assertNull(type, limit(type, null))
        }
        assertEquals("""{"type":"percentage","value":50}""", limit("Height", 80f))
        assertEquals("""{"type":"length","px":75.0}""", limit("MinWidth", null))
    }

    /** CSS 2.1 §10.5: a percentage height in a box whose height is `auto`. */
    @Test fun aHeightInPerCentOfAnAutoHeight() {
        val half = p("Height", """{"type":"percentage","value":50}""")
        fun drawn(auto: Boolean) = DynamicValueResolver.resolve(listOf(half), emptyMap(), DynamicValueResolver.Context(autoHeight = auto)).properties
        assertEquals(listOf(half), drawn(false))
        assertEquals(emptyList<IRProperty>(), drawn(true))
        fun auto(vararg own: IRProperty, tag: String = "div", isItem: Boolean = false) =
            com.styleconverter.runtime.core.variables.AutoHeightBlock.of(box(*own).copy(_tag = tag), own.toList(), isItem)
        assertEquals(listOf(true, true, true), listOf(auto(), auto(p("Height", "\"auto\"")), auto(p("MinHeight", """{"px":9}"""), p("Display", "\"FLEX\""))))
        assertEquals(listOf(false, false, false, false, false), listOf(auto(p("Height", """{"px":9}""")), auto(absolute), auto(isItem = true),
            auto(tag = "td"), auto(p("Display", "\"GRID\""))))
    }

    /** css-env-1 §3: a page is laid out inside the safe area, so its insets are 0. The usual padding of a page on a phone. */
    @Test fun theSafeAreaOfTheScreen() {
        assertEquals("""{"px":16.0}""", resolved("PaddingLeft", "max(16px, env(safe-area-inset-left))", 150f, 100f))
        assertEquals("""{"px":12.0}""", resolved("PaddingBottom", "calc(12px + env(safe-area-inset-bottom, 20px))", 150f, 100f))
        assertEquals("""{"px":100.0}""", resolved("Height", "calc(100% - env(safe-area-inset-top))", 150f, 100f))
        assertEquals("""{"px":7.0}""", resolved("MarginLeft", "env(nobody-knows, 7px)", 150f, 100f))
        assertNull(resolved("MarginLeft", "env(nobody-knows)", 150f, 100f))
        // Alone, and in the text of a property that no size reader sees.
        fun pass(json: String) = com.styleconverter.runtime.core.renderer.LengthText.inPixels(json, com.styleconverter.runtime.core.renderer.LengthText.Bases(16.0))
        assertEquals("0px 9px", pass("env(safe-area-inset-top) max(9px, env(safe-area-inset-left))"))
    }

    /** css-contain-3 §5.1: without a container its units count from the page. */
    @Test fun containerUnitsWithoutAContainer() {
        fun page(text: String) = DynamicValueResolver.resolve(listOf(expr("Width", text)), emptyMap(),
            DynamicValueResolver.Context(viewportWidthPx = 400f, viewportHeightPx = 800f)).properties.singleOrNull()?.data?.toString()
        assertEquals(listOf("""{"px":80.0}""", """{"px":40.0}""", """{"px":40.0}""", """{"px":80.0}"""),
            listOf("max(50px, 10cqh)", "calc(10cqw + 0px)", "calc(10cqmin + 0px)", "calc(10cqmax + 0px)").map(::page))
    }

    @Test fun whatNobodyReadsIsNoDeclaration() {
        for (type in listOf("Width", "MinHeight", "PaddingLeft", "MarginTop")) assertNull(type, resolved(type, "calc(1foo + 2%)", 150f, 100f))
    }

    /** css-flexbox-1 §7.2.3, with the frame of the item around it. */
    @Test fun aFlexBasisCountsFromTheLine() {
        fun basis(text: String, vararg own: IRProperty) =
            FlexFlowItem.of(box(expr("FlexBasis", text), *own), row = true, alignItems = FlexFlowItem.Align.START).basis!!
        assertEquals(70f, basis("max(70px, 30%)").used(150f))
        assertEquals(90f, basis("max(70px, 30%)").used(300f))
        assertNull(basis("max(70px, 30%)").used(null))
        assertEquals(65f, basis("calc(50% - 10px)").used(150f))
        val padded = arrayOf(p("PaddingLeft", """{"px":5.0}"""), p("MarginRight", """{"px":3.0}"""))
        assertEquals(78f, basis("max(70px, 30%)", *padded).used(150f))
        assertEquals(73f, basis("max(70px, 30%)", *padded, p("BoxSizing", "\"BORDER_BOX\"")).used(150f))
        // On a screen with two pixels in one of CSS.
        assertEquals(156f, basis("max(70px, 30%)", *padded).scaled(2f).used(300f))
    }

    private val absolute = p("Position", "\"ABSOLUTE\"")

    @Test fun anInsetCountsWhenTheRoomIsKnown() {
        val mount = AbsoluteMount.of(box(absolute, expr("Top", "max(18px, 15%)"), expr("Left", "min(40px, 50%)")), first = false)!!
        assertEquals(18, mount.top!!.of(100, Density(1f)))
        assertEquals(30, mount.top!!.of(200, Density(1f)))
        assertEquals(60, mount.top!!.of(400, Density(2f)))
        assertEquals(40, mount.left!!.of(150, Density(1f)))
        assertNotNull(AbsoluteMount.of(box(absolute, expr("Bottom", "calc(10% + 4px)"), expr("Right", "0px")), first = true))
    }

    /** css-logical-1 §4.3, in both directions; a box in the flow keeps its names. */
    @Test fun theInlineSidesOfAnAbsoluteBox() {
        fun names(vararg own: IRProperty) = InlineSides.applied(box(*own)).properties.map { it.type } - "Position" - "Direction"
        val sides = arrayOf(expr("InsetInlineStart", "calc(1% + 1px)"), expr("InsetInlineEnd", "calc(1% + 1px)"))
        assertEquals(listOf("Left", "Right"), names(absolute, *sides))
        assertEquals(listOf("Right", "Left"), names(absolute, p("Direction", "\"RTL\""), *sides))
        assertEquals(listOf("InsetInlineStart", "InsetInlineEnd"), names(IRProperty("Position", JsonPrimitive("RELATIVE")), *sides))
        assertEquals(listOf("Float"), names(p("Float", "\"INLINE_START\"")))
    }
}
