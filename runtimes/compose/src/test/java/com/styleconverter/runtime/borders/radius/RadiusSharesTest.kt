package com.styleconverter.runtime.borders.radius

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** `border-radius: calc(50% - 8px)` counts its share from the box itself (css-backgrounds-3 section 4.1). */
class RadiusSharesTest {

    private fun config(wire: String) = BorderRadiusExtractor.extractRadiusConfig(listOf("BorderTopLeftRadius" to Json.parseToJsonElement(wire)))
    private fun corner(wire: String, density: Float = 1f) =
        RoundedBox.borderBox(Size(200f * density, 100f * density), config(wire), Density(density), LayoutDirection.Ltr).corners.topLeft

    @Test fun `the width gives one radius and the height the other`() {
        val c = corner("""{"expr":"calc(10% + 5px)"}""")
        assertEquals(25f, c.x, 0.01f); assertEquals(15f, c.y, 0.01f)
        assertEquals(50f, corner("""{"expr":"calc(10% + 5px)"}""", density = 2f).x, 0.01f)
    }

    @Test fun `min and a pair`() {
        val c = corner("""{"horizontal":{"expr":"min(50%, 24px)"},"vertical":{"px":7.0}}""")
        assertEquals(24f, c.x, 0.01f); assertEquals(7f, c.y, 0.01f)
    }

    @Test fun `below zero is zero, unreadable is no radius`() {
        assertEquals(0f, corner("""{"expr":"calc(1% - 50px)"}""").x, 0f)
        assertTrue(config("""{"expr":"calc(50% - 8px)"}""").hasRadius)
        assertFalse(config("""{"expr":"calc(1px * 1px)"}""").hasRadius)
    }
}
