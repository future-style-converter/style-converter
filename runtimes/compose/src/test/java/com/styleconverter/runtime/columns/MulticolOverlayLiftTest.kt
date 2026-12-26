package com.styleconverter.runtime.columns

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Wave 59 lane L1 (U4) — an absolute child of a static multicol container
 * becomes a child of its containing block ([MulticolOverlayLift]). The rows of
 * MulticolOverlayLiftTests.swift, on the same document:
 * css-anchor-position/anchor-position-multicol-002 as the wave 59 page reader
 * writes it, cut to the boxes this rule reads; without the prose line and
 * declarations at their initial values, the test's name in ids shortened to "t".
 */
class MulticolOverlayLiftTest {

    private fun root(json: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(json)).first()
    private fun ids(c: IRComponent) = c.children.orEmpty().map { it.id }

    @Test
    fun `the boxes go to the transformed parent in tree order`() {
        val whole = MulticolOverlayLift.resolve(root(M002))
        assertEquals(listOf("t__1__0", "t__1__1", "t__1__1__2", "t__1__1__3", "t__1__1__5", "t__1__2"), ids(whole))
        assertEquals(listOf("t__1__1__0"), ids(whole.children!![1]))
        // Nothing is left to lift.
        assertSame(whole, MulticolOverlayLift.resolve(whole))
    }

    @Test
    fun `a positioned parent holds the absolute ones only`() {
        val identity = """{"type":"functions","list":[{"fn":"matrix","a":1,"b":0,"c":0,"d":1,"e":0,"f":0}]}"""
        val relative = M002.replace("""{"type":"Transform","data":$identity}""", """{"type":"Position","data":"RELATIVE"}""")
        assertEquals(listOf("t__1__0", "t__1__1", "t__1__1__2", "t__1__2"), ids(MulticolOverlayLift.resolve(root(relative))))
    }

    @Test
    fun `a multicol that is the containing block keeps them`() {
        val columns = """{"type":"ColumnCount","data":3}"""
        val positioned = root(M002.replace(columns, """$columns,{"type":"Position","data":"RELATIVE"}"""))
        assertSame(positioned, MulticolOverlayLift.resolve(positioned))
    }

    private companion object {
        const val M002 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1","name":"t__1","properties":[{"type":"Transform","data":{"type":"functions","list":[{"fn":"matrix","a":1,"b":0,"c":0,"d":1,"e":0,"f":0}]}},{"type":"Width","data":{"type":"length","px":330}},{"type":"Height","data":{"type":"length","px":100}},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":6}},{"type":"PaddingBottom","data":{"px":7}},{"type":"PaddingLeft","data":{"px":8}},{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":6}},{"type":"BorderBottomWidth","data":{"px":7}},{"type":"BorderLeftWidth","data":{"px":8}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0}}}]},{"id":"t__1__0","name":"t__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}},{"type":"Left","data":{"px":144}},{"type":"Width","data":{"type":"length","px":160}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Top","data":{"px":5}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0}}}],"slot":{"parent":"t__1"}},{"id":"t__1__1","name":"t__1__1","properties":[{"type":"ColumnCount","data":3},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":320}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1"}},{"id":"t__1__1__0","name":"t__1__1__0","properties":[{"type":"Height","data":{"type":"length","px":30}},{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__2","name":"t__1__1__2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":144}},{"type":"Top","data":{"px":5}},{"type":"Width","data":{"type":"length","px":160}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__3","name":"t__1__1__3","properties":[{"type":"Position","data":"FIXED"},{"type":"Left","data":{"px":144}},{"type":"Top","data":{"px":5}},{"type":"Width","data":{"type":"length","px":160}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__5","name":"t__1__1__5","properties":[{"type":"Position","data":"FIXED"},{"type":"Width","data":{"type":"length","px":10}},{"type":"Height","data":{"type":"length","px":10}},{"type":"Top","data":{"px":95}},{"type":"Left","data":{"px":294}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__2","name":"t__1__2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":144}},{"type":"Top","data":{"px":5}},{"type":"Width","data":{"type":"length","px":160}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1"}}]}"""
    }
}
