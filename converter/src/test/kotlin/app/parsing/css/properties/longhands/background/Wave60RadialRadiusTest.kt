package app.parsing.css.properties.longhands.background

import app.irmodels.properties.background.BackgroundImageProperty
import app.irmodels.properties.background.BackgroundImageProperty.BackgroundImage.RadialGradient
import app.parsing.css.properties.longhands.effects.MaskImagePropertyParser
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A circle with a stated radius (css-images-3 §3.2.1): its stops stand at lengths. */
class Wave60RadialRadiusTest {
    private fun gradient(value: String) =
        ((BackgroundImagePropertyParser.parse(value) as BackgroundImageProperty).images.single() as RadialGradient)

    @Test fun `the percentages of a stated radius become lengths`() {
        val g = gradient("radial-gradient(circle 45px at 55px 50px, #000 98%, transparent)")
        assertEquals(listOf(44.1, 45.0), g.colorStops.map { it.positionLength?.pixels })
        assertEquals(listOf(null, null), g.colorStops.map { it.position })
        assertEquals(BackgroundImageProperty.GradientShape.CIRCLE, g.shape)
    }

    @Test fun `a radius without the word circle, and a middle stop that has no place`() {
        val g = gradient("radial-gradient(20px, red, lime, blue)")
        assertEquals(3, g.colorStops.size)
        assertEquals(listOf(0.0, null, 20.0), g.colorStops.map { it.positionLength?.pixels })
    }

    @Test fun `other sizes are left as they were`() {
        assertEquals(listOf(null, 60.0), gradient("radial-gradient(circle closest-side, red, blue 60%)").colorStops.map { it.position?.value })
        assertEquals(listOf(null, 60.0), gradient("radial-gradient(ellipse 20px 40px at center, red, blue 60%)").colorStops.map { it.position?.value })
    }

    @Test fun `a mask keeps the percentage beside the length`() {
        val wire = Json.encodeToString(app.irmodels.properties.effects.MaskImageProperty.serializer(),
            MaskImagePropertyParser.parse("radial-gradient(circle 50px, #000 40%, transparent 100%)") as app.irmodels.properties.effects.MaskImageProperty)
        assertTrue("\"position\":40.0" in wire && "\"positionLength\":{\"px\":20.0}" in wire, wire)
    }
}
