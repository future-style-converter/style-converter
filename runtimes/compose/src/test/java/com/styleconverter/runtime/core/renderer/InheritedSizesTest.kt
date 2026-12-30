package com.styleconverter.runtime.core.renderer

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Wave 61 — `inherit` on a size, in every form the converter writes. Twin: InheritedSizesTests.swift. */
class InheritedSizesTest {

    private fun box(vararg own: Pair<String, String>, child: IRComponent? = null) = IRComponent(id = "b", name = "b",
        properties = own.map { IRProperty(it.first, Json.parseToJsonElement(it.second)) }, children = child?.let(::listOf))

    private fun generic(name: String, word: String = "inherit") = "Generic" to """{"propertyName":"$name","rawValue":"$word","_unmapped":true}"""

    /** What the child says in the end, after the pass that gives em its pixels. */
    private fun child(parent: List<Pair<String, String>>, vararg own: Pair<String, String>): List<String> =
        InheritedSizes.applied(ComputedLengths.resolved(box(*parent.toTypedArray(), child = box(*own)))).children!![0].properties.map { "${it.type} ${it.data}" }

    private val word = "\"inherit\""
    private val expr = """{"expr":"inherit"}"""

    @Test fun theParentsValue() {
        assertEquals(listOf("""Height {"type":"length","px":100.0}"""), child(listOf("Height" to """{"type":"length","px":100.0}"""), "BlockSize" to word))
        assertEquals(listOf("""InlineSize {"px":60.0}"""), child(listOf("InlineSize" to """{"px":60.0}"""), generic("width")))
        assertEquals(listOf("""MaxHeight {"type":"percentage","value":50.0}"""),
            child(listOf("MaxHeight" to """{"type":"percentage","value":50.0}"""), generic("max-block-size")))
        assertEquals(listOf("""PaddingInlineStart {"px":7.0}"""), child(listOf("PaddingLeft" to """{"px":7.0}"""), "PaddingInlineStart" to word))
        assertEquals(listOf("""Top {"px":9.0}"""), child(listOf("InsetBlockStart" to """{"px":9.0}"""), "Top" to expr))
        assertEquals(listOf("FlexBasis 30.0"), child(listOf("FlexBasis" to "30.0"), "FlexBasis" to word))
        assertEquals(listOf("""BoxSizing "BORDER_BOX""""), child(listOf("BoxSizing" to "\"BORDER_BOX\""), generic("box-sizing")))
        // The last of two names of one property counts.
        assertEquals(listOf("""BlockSize {"px":2.0}"""), child(listOf("Height" to """{"px":1.0}""", "BlockSize" to """{"px":2.0}"""), "BlockSize" to word))
    }

    @Test fun theSideOfAFlowFromTheRight() {
        val parent = listOf("Direction" to "\"RTL\"", "MarginRight" to """{"px":5.0}""", "MarginLeft" to """{"px":6.0}""")
        assertEquals(listOf("""MarginInlineStart {"px":5.0}"""), child(parent, "MarginInlineStart" to expr))
        val upright = listOf("WritingMode" to "\"VERTICAL_RL\"", "Width" to """{"px":5.0}""")
        assertEquals(listOf("""Width {"px":5.0}"""), child(upright, "BlockSize" to word))
    }

    @Test fun emOfTheParentIsPixels() {
        val parent = listOf("FontSize" to """{"px":20.0,"original":{"type":"length","px":20.0}}""", "PaddingTop" to """{"original":{"v":2.0,"u":"EM"}}""")
        val own = child(parent, "FontSize" to """{"px":10.0,"original":{"type":"length","px":10.0}}""", "PaddingTop" to word)
        assertEquals(true, own.last().contains("\"px\":40.0"))
    }

    @Test fun aParentWithoutOneHasTheInitialValue() {
        assertEquals(emptyList<String>(), child(emptyList(), "BlockSize" to word, "Top" to expr, generic("max-width")))
        assertEquals(listOf("""MarginTop {"px":0.0}""", """PaddingLeft {"px":0.0}"""), child(emptyList(), "MarginTop" to expr, "PaddingLeft" to word))
        val parent = listOf("Width" to """{"px":1.0}""", "MarginTop" to """{"px":1.0}""")
        assertEquals(listOf("""MarginTop {"px":0.0}"""), child(parent, generic("width", "initial"), "MarginTop" to """{"expr":"unset"}"""))
        assertEquals(emptyList<String>(), child(parent, generic("width", "revert"), "MarginTop" to """{"expr":"revert-layer"}"""))
    }

    @Test fun aBorderWithoutAStyleHasNoWidth() {
        val own = "BorderTopWidth" to """{"px":3.0,"original":"inherit"}"""
        val width = "BorderTopWidth" to """{"px":8.0}"""
        assertEquals(listOf("""BorderTopWidth {"px":8.0}"""), child(listOf(width, "BorderTopStyle" to "\"SOLID\""), own))
        assertEquals(listOf("""BorderTopWidth {"px":0.0}"""), child(listOf(width), own))
    }

    @Test fun nothingToDoIsTheSameObject() {
        val tree = box("Width" to """{"px":1.0}""", child = box("Color" to """{"original":"inherit"}""", "Top" to """{"expr":"calc(1px + 2%)"}"""))
        assertSame(tree, InheritedSizes.applied(tree))
    }
}
