package com.styleconverter.runtime.spacing

// Wave 57, lane L9 (U7) - a container with its own text and block children.
// Real wire (wave57-open per-test IR): css-lists/counter-list-item, its third
// root with the first item of each list, otherwise verbatim. Twin: swiftui
// TextAmongBlocksTests.swift, same inputs, same numbers.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TextAmongBlocksTest {

    /** "Unordered lists", `<ul>`, a space, `<ul>`, in a 200px float. */
    private val lists = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-lists__counter-list-item__3-157","name":"wpt__css-lists__counter-list-item__3","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":200}}],"text":"Unordered lists","meta":{"runs":[{"text":"Unordered lists "},{"child":"counter-list-item__3__0"},{"text":" "},{"child":"counter-list-item__3__1"}]}},{"id":"counter-list-item__3__0-158","name":"counter-list-item__3__0","properties":[],"slot":{"parent":"wpt__css-lists__counter-list-item__3-157"},"meta":{"sourceTag":"ul","role":"ws-after"}},{"id":"counter-list-item__3__0__0-159","name":"counter-list-item__3__0__0","properties":[],"slot":{"parent":"counter-list-item__3__0-158"},"text":"a","pseudos":{"before":{"properties":{"content":"\"1\" \" \""},"_text":"1 ","_lossy":true,"_lossyReasons":["generated-content-baked"]},"after":{"properties":{"content":"\" \" \"1\""},"_text":" 1","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"counter-list-item__3__1-162","name":"counter-list-item__3__1","properties":[],"slot":{"parent":"wpt__css-lists__counter-list-item__3-157"},"meta":{"sourceTag":"ul"}},{"id":"counter-list-item__3__1__0-163","name":"counter-list-item__3__1__0","properties":[],"slot":{"parent":"counter-list-item__3__1-162"},"text":"a","pseudos":{"before":{"properties":{"content":"\"1\" \" \""},"_text":"1 ","_lossy":true,"_lossyReasons":["generated-content-baked"]},"after":{"properties":{"content":"\" \" \"1\""},"_text":" 1","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}}]}"""

    /** css-text-decor/text-decoration-propagation-04, verbatim. */
    private val words = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text-decor__text-decoration-propagation-04__0-219","name":"wpt__css-text-decor__text-decoration-propagation-04__0","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["UNDERLINE"]}],"text":"lorem dolor consectetur","meta":{"runs":[{"text":"lorem "},{"child":"text-decoration-propagation-04__0__0"},{"text":" dolor "},{"child":"text-decoration-propagation-04__0__1"},{"text":" consectetur"}]}},{"id":"text-decoration-propagation-04__0__0-220","name":"text-decoration-propagation-04__0__0","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["OVERLINE"]}],"slot":{"parent":"wpt__css-text-decor__text-decoration-propagation-04__0-219"},"text":"ipsum","meta":{"role":"ws-after"}},{"id":"text-decoration-propagation-04__0__1-221","name":"text-decoration-propagation-04__0__1","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["OVERLINE"]}],"slot":{"parent":"wpt__css-text-decor__text-decoration-propagation-04__0-219"},"text":"sit amet","meta":{"runs":[{"text":"sit "},{"child":"text-decoration-propagation-04__0__1__0"},{"text":" amet"}]}},{"id":"text-decoration-propagation-04__0__1__0-222","name":"text-decoration-propagation-04__0__1__0","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["LINE_THROUGH"]}],"slot":{"parent":"text-decoration-propagation-04__0__1-221"}},{"id":"wpt__css-text-decor__text-decoration-propagation-04__1-223","name":"wpt__css-text-decor__text-decoration-propagation-04__1","properties":[],"text":"adipiscing"}]}"""

    private fun root(json: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(json)).first()

    /** What the renderer walks: the ordered runs without the block gaps. */
    private fun entries(c: IRComponent) =
        TextAmongBlocks.withoutBlockGaps(requireNotNull(InlineRunPlan.resolve(c.runs, c.children)), c).entries

    @Test
    fun `the space between two lists makes no line`() {
        assertEquals(
            listOf(InlineRunPlan.Entry.Text("Unordered lists "), InlineRunPlan.Entry.Child(0), InlineRunPlan.Entry.Child(1)),
            entries(root(lists)))
        // Kept spaces make a line, and a no-break space is a character.
        val pre = lists.replace("""{"type":"Float"""", """{"type":"WhiteSpace","data":"PRE"},{"type":"Float"""")
        assertEquals(4, entries(root(pre)).size)
        assertEquals(4, entries(root(lists.replace("""{"text":" "}""", """{"text":"\u00a0"}"""))).size)
    }

    @Test
    fun `lists below a line of text have their browser margins`() {
        val plan = requireNotNull(ComponentRenderer.blockCollapsePlanFor(root(lists), true).plan)
        // 16 under the text, one 16 between the lists, 16 inside the float.
        assertEquals(listOf(CollapsedMargin(16f, 0f), CollapsedMargin(16f, 16f)), plan.perChild)
        assertEquals(0f, plan.hoistTopPx, 0f)
        assertEquals(0f, plan.hoistBottomPx, 0f)
        // Outside WPT capture a container with text has no plan, as before.
        assertNull(ComponentRenderer.blockCollapsePlanFor(root(lists), false).plan)
    }

    @Test
    fun `text between two lists keeps their margins apart`() {
        val mid = root(lists.replace("""{"text":" "}""", """{"text":" and "}"""))
        assertEquals(setOf(0, 1), TextAmongBlocks.breaks(mid))
        val plan = requireNotNull(ComponentRenderer.blockCollapsePlanFor(mid, true).plan)
        assertEquals(listOf(CollapsedMargin(16f, 16f), CollapsedMargin(16f, 16f)), plan.perChild)
    }

    @Test
    fun `a sentence with blocks in it is unchanged`() {
        // Text on both ends and between: nothing collapses, nothing is dropped.
        val c = root(words)
        assertEquals(setOf(0, 1, 2), TextAmongBlocks.breaks(c))
        assertEquals(5, entries(c).size)
        // Its em margins are known since wave 60, and every one of them stays.
        assertEquals(listOf(CollapsedMargin(16f, 16f), CollapsedMargin(16f, 16f)),
            ComponentRenderer.blockCollapsePlanFor(c, true).plan?.perChild)
    }

    /** css-lists/counter-reset-reversed-nested: `ol > [li, li > "Two" + ol, li]`, `li { display: block }`. */
    private val nested = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-lists__counter-reset-reversed-nested__0-227","name":"wpt__css-lists__counter-reset-reversed-nested__0","properties":[{"type":"CounterReset","data":[{"name":"reversed(foo)"}]}],"meta":{"sourceTag":"ol"}},{"id":"counter-reset-reversed-nested__0__0-228","name":"counter-reset-reversed-nested__0__0","properties":[{"type":"Display","data":"BLOCK"}],"slot":{"parent":"wpt__css-lists__counter-reset-reversed-nested__0-227"},"text":"Three","pseudos":{"before":{"properties":{"counter-increment":"foo -1","content":"\"3\" \". \""},"_text":"3. ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"counter-reset-reversed-nested__0__1-229","name":"counter-reset-reversed-nested__0__1","properties":[{"type":"Display","data":"BLOCK"}],"slot":{"parent":"wpt__css-lists__counter-reset-reversed-nested__0-227"},"text":"Two","pseudos":{"before":{"properties":{"counter-increment":"foo -1","content":"\"2\" \". \""},"_text":"2. ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after","runs":[{"text":"Two "},{"child":"counter-reset-reversed-nested__0__1__0"}]}},{"id":"counter-reset-reversed-nested__0__1__0-230","name":"counter-reset-reversed-nested__0__1__0","properties":[{"type":"CounterReset","data":[{"name":"reversed(foo)"}]}],"slot":{"parent":"counter-reset-reversed-nested__0__1-229"},"meta":{"sourceTag":"ol"}},{"id":"counter-reset-reversed-nested__0__1__0__0-231","name":"counter-reset-reversed-nested__0__1__0__0","properties":[{"type":"Display","data":"BLOCK"}],"slot":{"parent":"counter-reset-reversed-nested__0__1__0-230"},"text":"Eleven","pseudos":{"before":{"properties":{"counter-increment":"foo -1","content":"\"11\" \". \""},"_text":"11. ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"counter-reset-reversed-nested__0__1__0__1-232","name":"counter-reset-reversed-nested__0__1__0__1","properties":[{"type":"Display","data":"BLOCK"},{"type":"CounterSet","data":[{"name":"foo","value":10}]}],"slot":{"parent":"counter-reset-reversed-nested__0__1__0-230"},"text":"Nine","pseudos":{"before":{"properties":{"counter-increment":"foo -1","content":"\"9\" \". \""},"_text":"9. ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"counter-reset-reversed-nested__0__1__0__2-233","name":"counter-reset-reversed-nested__0__1__0__2","properties":[{"type":"Display","data":"BLOCK"}],"slot":{"parent":"counter-reset-reversed-nested__0__1__0-230"},"text":"Eight","pseudos":{"before":{"properties":{"counter-increment":"foo -1","content":"\"8\" \". \""},"_text":"8. ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li"}},{"id":"counter-reset-reversed-nested__0__2-234","name":"counter-reset-reversed-nested__0__2","properties":[{"type":"Display","data":"BLOCK"}],"slot":{"parent":"wpt__css-lists__counter-reset-reversed-nested__0-227"},"text":"One","pseudos":{"before":{"properties":{"counter-increment":"foo -1","content":"\"1\" \". \""},"_text":"1. ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li"}}]}"""

    @Test
    fun `a margin escapes from a container with text only on the side without text`() {
        // The margins around the item (the second child of the outer list).
        fun around(json: String) = ComponentRenderer.blockCollapsePlanFor(root(json), true).plan?.perChild?.get(1)
        // The inner list has a margin of [side]; its item's text stands before or after it.
        fun doc(side: String, textFirst: Boolean): String {
            val inner = """{"type":"CounterReset","data":[{"name":"reversed(foo)"}]}],"slot":"""
            val runs = """{"text":"Two "},{"child":"counter-reset-reversed-nested__0__1__0"}"""
            val swapped = """{"child":"counter-reset-reversed-nested__0__1__0"},{"text":"Two "}"""
            check(nested.contains(inner) && nested.contains(runs))
            return nested.replace(inner, """{"type":"$side","data":{"px":10}},$inner""")
                .replace(runs, if (textFirst) runs else swapped)
        }
        // As written, no margin at all: a list in a list has none.
        assertNull(around(nested))
        // Past the text the margin leaves the item, and the plan has it since wave 60 (BlockMarginRun).
        // It is the gap to the next item, whose top carries it.
        assertEquals(CollapsedMargin(0f, 0f, ownsBands = true), around(doc("MarginBottom", textFirst = true)))
        assertEquals(10f, ComponentRenderer.blockCollapsePlanFor(root(doc("MarginBottom", textFirst = true)), true).plan!!.perChild[2].topPx, 0f)
        assertEquals(CollapsedMargin(10f, 0f, ownsBands = true), around(doc("MarginTop", textFirst = false)))
        // Against the text it stays inside: a line box is in the way (CSS 2.1 8.3.1).
        assertNull(around(doc("MarginTop", textFirst = true)))
        assertNull(around(doc("MarginBottom", textFirst = false)))
    }

    @Test
    fun `an inline child leaves the container without a plan`() {
        // A `<span>` shares the line with the text: not the picture modelled here.
        assertNull(TextAmongBlocks.breaks(root(lists.replace("\"sourceTag\":\"ul\"", "\"sourceTag\":\"span\""))))
    }
}
