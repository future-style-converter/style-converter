package com.styleconverter.runtime.color

// Wave 56, lane L8 U4 — `background-clip: inherit` (css-cascade-5 §7.3.2).
//
// The tree is the VERBATIM css-backgrounds/background-clip-006 per-test IR: a parent with
// `content-box` and a red child with `inherit`, a 5px transparent dotted border and 25px of
// padding. Unresolved, the child painted its whole 160px box red round the green square.

import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class BackgroundClipInheritanceTest {

    private fun p(t: String, s: String) = IRProperty(t, Json.parseToJsonElement(s))
    private fun c(id: String, props: List<IRProperty>, kids: List<IRComponent>? = null) =
        IRComponent(id = id, name = id, properties = props, children = kids)

    private val RED = """{"srgb":{"r":1,"g":0,"b":0},"original":"red"}"""

    private fun child(clip: String) = c("background-clip-006__1__0-107",
        listOf(p("BackgroundClip", clip), p("BackgroundColor", RED)) +
            listOf("Top", "Right", "Bottom", "Left").flatMap {
                listOf(p("Border${it}Width", """{"px":5}"""), p("Border${it}Style", "\"DOTTED\""),
                    p("Padding$it", """{"px":25}"""))
            })

    private fun insets(c: IRComponent) =
        ColorExtractor.extractColorConfig(c.properties.map { it.type to it.data }).backgroundClipInsets

    @Test
    fun `background-clip-006 child paints only its content box`() {
        val tree = c("wpt__css-backgrounds__background-clip-006__1-106",
            listOf(p("BackgroundClip", """["CONTENT_BOX"]""")), listOf(child("\"inherit\"")))
        val out = BackgroundColorInheritance.resolve(tree).children!!.single()
        // 5px border + 25px padding on every side, the area the green square covers.
        assertEquals(BackgroundClipInsets(30.dp, 30.dp, 30.dp, 30.dp), insets(out))
    }

    @Test
    fun `inherit from a parent without a clip is the initial border box`() {
        val tree = c("parent", listOf(p("BackgroundColor", RED)), listOf(child("\"inherit\"")))
        assertEquals(null, insets(BackgroundColorInheritance.resolve(tree).children!!.single()))
    }

    @Test
    fun `an authored clip is left alone`() {
        val tree = c("parent", listOf(p("BackgroundClip", """["CONTENT_BOX"]""")),
            listOf(child("""["PADDING_BOX"]""")))
        assertSame(tree, BackgroundColorInheritance.resolve(tree))
    }
}
