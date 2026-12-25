package com.styleconverter.runtime.effects.clip

// Wave 56 (L9 U3) — a clipped box wider than its parent must resolve its
// clip-path against the width it PAINTS, not the clamped width it reports.
// Every property list is verbatim per-test IR of the wave56-open run
// (sections/css-masking/per-test-ir), minus colour and zero bands, and goes
// through the real StyleApplier.applyProperties, so removing the call site in
// step 3 fails the first two tests. The 358px node is the composed canvas's
// content width, which is what the layout hands the clip on device.

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.StyleApplier
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ClipDeclaredWidthTest {

    private val density = Density(1f)
    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))

    /** The one ClipRefBox captured anywhere in the modifier chain, found by type. */
    private fun clipBox(props: List<IRProperty>): ClipPathApplier.ClipRefBox {
        val found = mutableListOf<ClipPathApplier.ClipRefBox>()
        fun scan(obj: Any, depth: Int) {
            if (obj is ClipPathApplier.ClipRefBox) { found += obj; return }
            if (depth == 0 || obj.javaClass.name.startsWith("java.") || obj.javaClass.name.startsWith("kotlin.")) return
            for (f in obj.javaClass.declaredFields) {
                if (java.lang.reflect.Modifier.isStatic(f.modifiers) || f.type.isPrimitive) continue
                val v = runCatching { f.isAccessible = true; f.get(obj) }.getOrNull() ?: continue
                scan(v, depth - 1)
            }
        }
        // The effective chain a WPT capture builds for this element.
        val chain: Modifier = StyleApplier.applyProperties(props, wptCaptureMode = true)
        chain.foldIn(Unit) { _, element -> scan(element, 2) }
        assertEquals("exactly one clip reference box", 1, found.size)
        return found.single()
    }

    private val circle007 = listOf(
        prop("Width", """{"type":"length","px":400}"""),
        prop("Height", """{"type":"length","px":200}"""),
        prop("ClipPath", """{"type":"circle","r":"closest-side"}"""),
    )

    @Test
    fun `circle-007 resolves against its declared 400px, centring the circle at 200`() {
        val box = clipBox(circle007).frame(Size(358f, 200f), density).rect
        assertEquals(Rect(0f, 0f, 400f, 200f), box)
        // circle(closest-side) at the default 50% 50%: centre 200, radius 100 —
        // the reference's circle. The clamped width put the centre at 179.
        val r = ClipRadialShapes.resolveCircleRadius(ClipRadius.ClosestSide, box.size, 200f, 100f, density)
        assertEquals(100f, r, 0f)
    }

    @Test
    fun `inset-round-rendering keeps its 661px box`() {
        val pct = """{"original":{"v":11.2923,"u":"PERCENT"}}"""
        val box = clipBox(listOf(
            prop("Display", "\"INLINE_BLOCK\""),
            prop("Width", """{"type":"length","px":661}"""),
            prop("Height", """{"type":"length","px":445}"""),
            prop("ClipPath", """{"type":"inset","t":$pct,"r":$pct,"b":$pct,"l":$pct}"""),
        )).frame(Size(358f, 445f), density).rect
        assertEquals(661f, box.width, 0f)
        // 11.2923% of 661 is the reference's 74.64px left inset.
        assertEquals(74.64f, box.width * 0.112923f, 0.01f)
    }

    @Test
    fun `content-box padding and margins still resolve around the declared width`() {
        // 400 content + 2x10 padding = 420 painted; the 5px margins stay outside.
        val box = clipBox(circle007 + listOf(
            prop("PaddingLeft", """{"px":10}"""), prop("PaddingRight", """{"px":10}"""),
            prop("MarginLeft", """{"px":5}"""), prop("MarginRight", """{"px":5}"""),
        )).frame(Size(358f, 200f), density).rect
        assertEquals(5f, box.left, 0f)
        assertEquals(425f, box.right, 0f)
    }

    @Test
    fun `a fitting box and an unbounded measure keep the node rect`() {
        // css-scale-of-clip-path: 620x671, absolutely positioned, measured
        // unbounded — the node already IS the declared width.
        val scale = clipBox(listOf(
            prop("Position", "\"ABSOLUTE\""),
            prop("Width", """{"type":"length","px":620}"""),
            prop("Height", """{"type":"length","px":671}"""),
            prop("ClipPath", """{"type":"circle","original":{"v":50,"u":"PERCENT"}}"""),
        ))
        assertEquals(Rect(0f, 0f, 620f, 671f), scale.frame(Size(620f, 671f), density).rect)
        // A max-width clamps the painted width too, so nothing is widened.
        val clamped = clipBox(circle007 + prop("MaxWidth", """{"type":"length","px":300}"""))
        assertEquals(300f, clamped.frame(Size(300f, 200f), density).rect.width, 0f)
        // Percent widths take the fill path, which reports what it paints.
        val percent = clipBox(listOf(
            prop("Width", """{"type":"percentage","value":50}"""),
            prop("ClipPath", """{"type":"circle"}"""),
        ))
        assertEquals(179f, percent.frame(Size(179f, 80f), density).rect.width, 0f)
    }

    @Test
    fun `an RTL box spills to the left`() {
        val box = clipBox(circle007).frame(Size(358f, 200f), density, LayoutDirection.Rtl).rect
        assertEquals(-42f, box.left, 0f)
        assertEquals(358f, box.right, 0f)
    }
}
