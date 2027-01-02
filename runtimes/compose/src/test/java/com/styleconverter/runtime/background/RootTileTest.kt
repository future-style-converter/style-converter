package com.styleconverter.runtime.background

import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.color.BackgroundImageConfig
import com.styleconverter.runtime.color.BackgroundSizeConfig
import com.styleconverter.runtime.color.BackgroundSizeConfig.Dimensions
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/** Wave 64: a page's background picture is as high as <html>, not as the screen. SEEN FAILING without RootTile. */
class RootTileTest {
    private val gradient = BackgroundImageConfig.SolidColor(androidx.compose.ui.graphics.Color.Red)
    private val file = BackgroundImageConfig.Url("a.png")

    @Test fun `a gradient fills the box of the root`() {
        for (size in listOf(null, BackgroundSizeConfig.Auto, BackgroundSizeConfig.Cover, BackgroundSizeConfig.Contain))
            assertEquals(Dimensions(widthPercent = 1f, height = 200.dp), RootTile.size(size, gradient, 200f))
        assertEquals(Dimensions(width = 40.dp, height = 200.dp), RootTile.size(Dimensions(width = 40.dp), gradient, 200f))
    }

    @Test fun `a share of the height counts from the root, a length stays`() {
        assertEquals(Dimensions(widthPercent = 1f, height = 100.dp), RootTile.size(Dimensions(widthPercent = 1f, heightPercent = 0.5f), file, 200f))
        assertEquals(Dimensions(height = 30.dp), RootTile.size(Dimensions(height = 30.dp), gradient, 200f))
    }

    @Test fun `a file without a height keeps its own`() {
        assertEquals(BackgroundSizeConfig.Cover, RootTile.size(BackgroundSizeConfig.Cover, file, 200f))
        assertEquals(Dimensions(width = 40.dp), RootTile.size(Dimensions(width = 40.dp), file, 200f))
    }

    @Test fun `only an app's page says how high the root is, and a fixed layer never asks`() {
        fun sizes(attachment: String, high: Float?): List<BackgroundSizeConfig> {
            val props = listOf(
                IRProperty("BackgroundImage", Json.parseToJsonElement("""[{"type":"linear-gradient","angle":{"deg":180},"stops":[{"color":{"srgb":{"r":1,"g":1,"b":1}},"position":null},{"color":{"srgb":{"r":0,"g":0,"b":0}},"position":null}]}]""")),
                IRProperty("BackgroundAttachment", Json.parseToJsonElement("""[{"type":"$attachment"}]""")))
            val plan = RootBackgroundPropagation.plan(props, 0f, 0f, contained = false)!!
            return RootBackgroundPropagation.layerConfigs(props, plan, 0f, high).single().backgroundSizes
        }
        assertEquals(listOf(Dimensions(widthPercent = 1f, height = 200.dp)), sizes("scroll", 200f))
        assertEquals(emptyList<BackgroundSizeConfig>(), sizes("scroll", null))
        assertEquals(emptyList<BackgroundSizeConfig>(), sizes("fixed", 200f))
    }
}
