package com.styleconverter.runtime.color

// Wave 56, lane L8 U7 — `background-origin` on image layers (css-backgrounds-3 §2.5).
//
// Boxes are the VERBATIM per-test IR of css-images/gradient-content-box (200px content, 40px
// padding, `content-box`) and the box of css-backgrounds/background-334 (100px content, 25px
// padding, 5px dotted border, no origin). Expected geometry is read from the reference
// pictures: tile seams at x=56 and x=256 (box starts at 16), green from x=21 to x=170.

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackgroundOriginBoxTest {

    private fun p(t: String, s: String) = t to Json.parseToJsonElement(s)
    private val SIDES = listOf("Top", "Right", "Bottom", "Left")
    private fun padding(px: Int) = SIDES.map { p("Padding$it", """{"px":$px}""") }
    private fun border(px: Int) = SIDES.flatMap {
        listOf(p("Border${it}Width", """{"px":$px}"""), p("Border${it}Style", "\"DOTTED\""))
    }
    private val GRADIENT = p("BackgroundImage", """[{"type":"repeating-linear-gradient","angle":{"deg":135},"stops":[
        {"color":{"srgb":{"r":1,"g":1,"b":1},"original":"white"},"position":null},
        {"color":{"srgb":{"r":0,"g":0,"b":0},"original":"black"},"position":null},
        {"color":{"srgb":{"r":1,"g":1,"b":1},"original":"white"},"position":null,"positionLength":{"px":30}}]}]""")
    private val CONTENT = p("BackgroundOrigin", """[{"type":"content-box"}]""")
    private val REPEAT = BackgroundRepeatAxes(AxisRepeat.REPEAT, AxisRepeat.REPEAT)

    private fun boxes(props: List<Pair<String, kotlinx.serialization.json.JsonElement>>) =
        ColorExtractor.extractColorConfig(props).backgroundOrigin!!

    @Test
    fun `gradient-content-box draws a 200px tile from the padding edge and repeats it outward`() {
        val insets = boxes(listOf(CONTENT, GRADIENT) + padding(40)).forLayer(0)
        assertEquals(BackgroundClipInsets(40.dp, 40.dp, 40.dp, 40.dp), insets)
        val box = Size(280f, 280f)
        val area = BackgroundOriginBox.area(box, insets) { it.value }
        assertEquals(BackgroundArea(Offset(40f, 40f), Size(200f, 200f)), area)
        val pass = ColorApplier.planTilePass(box, area.size.width, area.size.height, 0f, 0f, REPEAT, area)
        assertEquals(listOf(-160f, 40f, 240f), pass.origins.map { it.x }.distinct())
        assertEquals(listOf(-160f, 40f, 240f), pass.origins.map { it.y }.distinct())
        assertEquals(Size(200f, 200f), pass.tileSize)
        assertEquals(box, pass.clip)              // still painted over the whole border box
    }

    @Test
    fun `background-334 image fills the padding box and leaves the border band grey`() {
        val url = p("BackgroundImage", """[{"url":"data:image/png,x"}]""")
        val insets = boxes(listOf(url) + border(5) + padding(25)).forLayer(0)
        val area = BackgroundOriginBox.area(Size(160f, 160f), insets) { it.value }
        // `background-size: 100% auto` of a square image: 150px wide at 5px in.
        assertEquals(BackgroundArea(Offset(5f, 5f), Size(150f, 150f)), area)
    }

    @Test
    fun `a gradient without an authored origin starts at the padding box - background-image-004`() {
        // Pinned the other way round until wave 57. One 50x100px column fragment of css-break/
        // background-image-004: 10px border, `linear-gradient(green 80px, red 80px)`. The page
        // shows no red, because the area is 80px high and the red stop lies at its very end.
        val g = p("BackgroundImage", """[{"type":"linear-gradient","stops":[
            {"color":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"},"position":null,"positionLength":{"px":80}},
            {"color":{"srgb":{"r":1,"g":0,"b":0},"original":"red"},"position":null,"positionLength":{"px":80}}]}]""")
        val insets = boxes(listOf(g) + border(10) + padding(10)).forLayer(0)
        assertEquals(BackgroundArea(Offset(10f, 10f), Size(30f, 80f)),
            BackgroundOriginBox.area(Size(50f, 100f), insets) { it.value })
        // Without a border the two boxes are one, and the plain full-box fill stays.
        assertNull(boxes(listOf(g) + padding(10)).forLayer(0))
    }

    @Test
    fun `an authored border-box is the whole box - gradient-border-box`() {
        val o = p("BackgroundOrigin", """[{"type":"border-box"}]""")
        assertNull(boxes(listOf(o, GRADIENT) + border(40)).forLayer(0))
    }

    @Test
    fun `fixed attachment ignores the origin on its own layer only`() {
        val all = BackgroundClipInsets(40.dp, 40.dp, 40.dp, 40.dp)
        fun insets(attachment: String) = boxes(
            listOf(CONTENT, GRADIENT, p("BackgroundAttachment", attachment)) + padding(40)
        ).let { b -> List(3) { b.forLayer(it) } }
        assertEquals(listOf(null, null, null), insets("""[{"type":"fixed"}]"""))
        // The verbatim wire of background-attachment-margin-root-001; layer 2 cycles to `scroll`.
        assertEquals(listOf(all, null, all), insets("""[{"type":"scroll"},{"type":"fixed"}]"""))
        assertEquals(listOf(null, all, null), insets("""[{"type":"fixed"},{"type":"scroll"}]"""))
    }

    @Test
    fun `round and space fit the area and continue to the box edges`() {
        // 60px box, 40px area from 10: `round` refits 15px tiles to 40/3, `space` keeps 15 + a 10px gap.
        val round = BackgroundOriginBox.axisPlan(60f, 10f, 40f, 15f, 0f, AxisRepeat.ROUND)
        assertEquals(40f / 3, round.tileSize, 1e-4f)
        assertEquals(listOf(-3f, 10f, 23f, 37f, 50f), round.origins)
        val space = BackgroundOriginBox.axisPlan(60f, 10f, 40f, 15f, 0f, AxisRepeat.SPACE)
        assertEquals(listOf(-15f, 10f, 35f), space.origins)
    }
}
