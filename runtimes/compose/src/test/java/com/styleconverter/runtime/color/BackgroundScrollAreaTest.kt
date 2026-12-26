package com.styleconverter.runtime.color

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import java.io.File
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 58 — `background-attachment: local` places its image in the scrolled
 * content (css-backgrounds-3 §2.4). The box is css-backgrounds/
 * background-attachment-350's, verbatim: 100 by 100, two 100px lines, a red
 * 100px image at `right bottom` that must stay out of sight. Swift twin:
 * BackgroundScrollAreaTests.
 */
class BackgroundScrollAreaTest {

    private val box: List<Pair<String, JsonElement?>> = IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[$BOX]}""")
        .components.first().properties.map { it.type to it.data }

    private fun origin(props: List<Pair<String, JsonElement?>>) =
        ColorExtractor.extractColorConfig(props).backgroundOrigin!!

    /** Lay the box out around content whose natural height is [natural] px. */
    private fun layOut(area: BackgroundScrollArea, natural: Int, laidOut: Int = 100) {
        val content = object : Measurable {
            override val parentData: Any? = null
            override fun measure(constraints: Constraints): Placeable = object : Placeable() {
                init { measuredSize = IntSize(constraints.maxWidth, laidOut) }
                override fun get(alignmentLine: AlignmentLine): Int = AlignmentLine.Unspecified
                override fun placeAt(position: IntOffset, zIndex: Float, layerBlock: (GraphicsLayerScope.() -> Unit)?) = Unit
            }
            override fun minIntrinsicWidth(height: Int) = 100
            override fun maxIntrinsicWidth(height: Int) = 100
            override fun minIntrinsicHeight(width: Int) = natural
            override fun maxIntrinsicHeight(width: Int) = natural
        }
        val scope = object : MeasureScope {
            override val density = 1f
            override val fontScale = 1f
            override val layoutDirection = LayoutDirection.Ltr
        }
        val node = (area.probe(Modifier) as ModifierNodeElement<*>).create() as LayoutModifierNode
        with(node) { scope.measure(content, Constraints.fixed(100, laidOut)) }
    }

    @Test
    fun `the image of 350 stands on the second line, below the box`() {
        val origin = origin(box)
        val scrolled = origin.scrollFor(0)!!
        layOut(scrolled, natural = 200)
        val painted = Size(100f, 100f)
        val area = BackgroundOriginBox.area(painted, origin.forLayer(0), scrolled.below(100f, 1f)) { it.value }
        assertEquals(BackgroundArea(Offset.Zero, Size(100f, 200f)), area)
        // `right bottom`: all of the free space, 100px of it below the box.
        val anchor = ColorApplier.tileAnchor(area.size, Size(100f, 100f),
            ColorExtractor.extractColorConfig(box).backgroundPosition) { it.value }
        assertEquals(Offset(0f, 100f), anchor)
    }

    @Test
    fun `content that fits leaves the image in the box`() {
        val scrolled = origin(box).scrollFor(0)!!
        layOut(scrolled, natural = 40)
        assertEquals(0f, scrolled.below(100f, 1f))
        // The padding belongs to what is scrolled (css-overflow-3 §2.2).
        val padded = BackgroundScrollArea(paddingPx = 20f)
        layOut(padded, natural = 100, laidOut = 80)
        assertEquals(20f, padded.below(100f, 1f))
    }

    @Test
    fun `only a local layer of a scroll container is measured`() {
        assertNotNull(origin(box).scrollFor(0))
        fun with(type: String, data: JsonElement) = box.map { if (it.first == type) type to data else it }
        val scroll = kotlinx.serialization.json.Json.parseToJsonElement("""[{"type":"scroll"}]""")
        assertNull(origin(with("BackgroundAttachment", scroll)).scrollArea)
        assertNull(origin(box.filterNot { it.first.startsWith("Overflow") }).scrollFor(0))
        assertNull(origin(box.filterNot { it.first.startsWith("Overflow") } +
            ("OverflowX" to JsonPrimitive("CLIP")) + ("OverflowY" to JsonPrimitive("CLIP"))).scrollFor(0))
    }

    @Test
    fun `both image painters and the chain read it`() {
        // Neither a draw scope nor the composable chain can run here.
        fun read(path: String): String {
            val full = "runtimes/compose/src/main/java/com/styleconverter/runtime/$path"
            var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
            while (dir != null && !File(dir, full).exists()) dir = dir.parentFile
            return File(requireNotNull(dir) { "repo root not found" }, full).readText()
        }
        assertEquals(2, Regex("""scrolled\?\.below\(this\.size\.height, density\)""").findAll(read("color/ColorApplier.kt")).count())
        assertTrue(read("StyleApplier.kt").contains("scrollArea?.probe(result)"))
    }

    private companion object {
        const val BOX = """
        {"id":"wpt__css-backgrounds__background-attachment-350__1-034","name":"wpt__css-backgrounds__background-attachment-350__1","properties":[{"type":"BackgroundAttachment","data":[{"type":"local"}]},{"type":"BackgroundImage","data":[{"url":"data:image/png,%89%50%4e%47%0d%0a%1a%0a%00%00%00%0d%49%48%44%52%00%00%00%64%00%00%00%64%08%06%00%00%00%70%e2%95%54%00%00%00%01%73%52%47%42%00%ae%ce%1c%e9%00%00%00%04%67%41%4d%41%00%00%b1%8f%0b%fc%61%05%00%00%00%20%63%48%52%4d%00%00%7a%26%00%00%80%84%00%00%fa%00%00%00%80%e8%00%00%75%30%00%00%ea%60%00%00%3a%98%00%00%17%70%9c%ba%51%3c%00%00%00%18%74%45%58%74%53%6f%66%74%77%61%72%65%00%50%61%69%6e%74%2e%4e%45%54%20%76%33%2e%30%38%65%72%9c%e1%00%00%01%58%49%44%41%54%78%5e%ed%d7%c1%6d%c3%40%14%43%41%b9%ff%a2%2d%cb%05%e8%b0%a7%47%60%82%a4%01%4d%48%fe%fd%7c%af%eb%f7%eb%27%f3%05%1e%10%7f%9d%6f%f0%c4%03%48%e8%1b%00%09%61%fc%e7%43%42%5a%0d%01%44%42%5a%ff%91%b5%86%90%10%09%91%90%b7%54%4a%88%84%48%88%84%c4%52%00%04%88%5a%3a%3d%a7%8d%7a%2c%3d%40%80%a8%33%a3%1e%4b%01%10%20%6a%c9%95%35%94%02%95%35%84%e5%ec%8d%61%01%01%62%f0%6d%48%2c%05%40%80%a8%25%ef%90%a1%14%a8%ac%21%2c%67%6f%0c%0b%08%10%83%6f%43%62%29%00%02%44%2d%79%87%0c%a5%40%65%0d%61%39%7b%63%58%40%80%18%7c%1b%12%4b%01%10%20%6a%c9%3b%64%28%05%2a%6b%08%cb%d9%1b%c3%02%02%c4%e0%db%90%58%0a%80%00%51%4b%de%21%43%29%50%59%43%58%ce%de%18%16%10%20%06%df%86%c4%52%00%04%88%5a%f2%0e%19%4a%81%ca%1a%c2%72%f6%c6%b0%80%00%31%f8%36%24%96%02%20%40%d4%92%77%c8%50%0a%54%d6%10%96%b3%37%86%05%04%88%c1%b7%21%b1%14%00%01%a2%96%bc%43%86%52%a0%b2%86%b0%9c%bd%31%2c%20%40%0c%be%0d%89%a5%00%08%10%b5%e4%1d%32%94%02%95%35%84%e5%ec%8d%61%01%01%62%f0%6d%48%2c%05%40%80%a8%25%ef%90%a1%14%a8%ac%21%2c%67%6f%0c%0b%08%10%83%6f%43%62%29%00%02%44%2d%9d%be%43%6e%2e%e4%11%2b%29%68%9b%b6%00%00%00%00%49%45%4e%44%ae%42%60%82","data":true}]},{"type":"BackgroundPositionX","data":{"type":"keyword","value":"RIGHT"}},{"type":"BackgroundPositionY","data":{"type":"keyword","value":"BOTTOM"}},{"type":"BackgroundRepeat","data":["no-repeat"]},{"type":"FontSize","data":{"px":100,"original":{"type":"length","px":100}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"Height","data":{"type":"length","px":100}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":100}}],"text":"\u00a0\u00a0\u00a0\u00a0","meta":{"runs":[{"text":"\u00a0\u00a0"},{"child":"background-attachment-350__1__0"},{"text":"\u00a0\u00a0"}]}},
        {"id":"background-attachment-350__1__0-035","name":"background-attachment-350__1__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-backgrounds__background-attachment-350__1-034"},"meta":{"sourceTag":"br","role":"line-break"}}
        """
    }
}
