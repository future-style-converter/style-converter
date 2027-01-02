package com.styleconverter.runtime.content

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.layout.FloatFlowItems
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Wave 64: found beside page bodies. Twin: PseudoStripesTests.swift. */
class PseudoStripesTest {

    private fun layer(css: String) = PseudoDeclarations.one("background", css, JsonObject(emptyMap()))
        ?.singleOrNull { it.type == "BackgroundImage" }?.let { (it.data as JsonArray).single() as JsonObject }

    /** css-images-3 §3.3, §3.4: `body::after` as a striped bar. */
    @Test fun `stripes with stops in px`() {
        val bar = layer("repeating-linear-gradient(90deg,#e53935 0,#e53935 20px,#fff 20px,#fff 40px)")!!
        assertEquals("repeating-linear-gradient", (bar["type"] as JsonPrimitive).content)
        assertEquals(listOf(0.0, 20.0, 20.0, 40.0), (bar["stops"] as JsonArray).map {
            (((it as JsonObject)["positionLength"] as JsonObject)["px"] as JsonPrimitive).content.toDouble() })
        assertEquals("linear-gradient", (layer("linear-gradient(red, blue 50%)")!!["type"] as JsonPrimitive).content)
        assertNull(layer("repeating-linear-gradient(red, blue 3nonsense)"))
    }

    /** HTML §15.3.7: the browser's 40px are padding of the list, on the side its lines begin. */
    @Test fun `a list without a padding of its own stands in by forty`() {
        fun insets(tag: String, rtl: Boolean, vararg own: IRProperty) =
            FloatFlowItems.edges(IRComponent(id = "l", name = "l", properties = own.toList(), _tag = tag), 300.0, rtl).second.let { it.left to it.right }
        assertEquals(40.0 to 0.0, insets("ul", false))
        assertEquals(0.0 to 40.0, insets("ol", true))
        assertEquals(0.0 to 0.0, insets("div", false))
        assertEquals(6.0 to 0.0, insets("ul", false, IRProperty("PaddingLeft", JsonObject(mapOf("px" to JsonPrimitive(6))))))
    }
}
