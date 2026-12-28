package com.styleconverter.runtime.typography

// Wave 59 (lane L5, U1) — how high a line of `font-family: system-ui` is.
//
// `line-height: normal` is a metric of the used font (css-inline-3 §4.2). The
// reference machine's system font is SF, with an ascent of .967em and a
// descent of .211em; Chromium rounds each to a whole pixel and adds them. This
// device draws the family with its own system font, Roboto, whose natural line
// is taller: 19 px against 18 at 16 px, so the twelve lines of
// css-counter-styles/counter-style-at-rule/disclosure-styles ran away from the
// reference by a pixel each. The shapes of the letters stay Roboto's.
//
// That holds for the pictures. An app's page (StylePageMetrics.DEVICE) takes
// the metrics of the font it draws with.
// SwiftUI twin: StyleEngine/typography/font/SystemUiLine.swift.

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.TextUnit
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.page.LocalStylePageMetrics
import com.styleconverter.runtime.page.StylePageMetrics
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.math.floor
import kotlin.math.roundToInt

internal object SystemUiLine {

    /** Ascent and descent of a system font, in em. */
    data class Font(val ascentEm: Double, val descentEm: Double)

    /** SF's, as CoreText reports them at text sizes: the reference machine's. */
    val REFERENCE = Font(0.967, 0.211)

    /** This device's own, read once. */
    private val device: Font by lazy {
        val metrics = android.graphics.Paint().apply {
            typeface = android.graphics.Typeface.DEFAULT
            textSize = 1000f
        }.fontMetrics
        Font(-metrics.ascent / 1000.0, metrics.descent / 1000.0)
    }

    /** The font whose lines the page being composed has. */
    @Composable
    fun font(): Font = if (LocalStylePageMetrics.current == StylePageMetrics.DEVICE) device else REFERENCE

    /** The names that mean the system font in the reference browser (css-fonts-4 §2.1.3). */
    private val NAMES = setOf("system-ui", "blinkmacsystemfont")

    /** WebKit's own name for it. Chromium finds no font of that name and takes
     *  the next one in the list (css-fonts-4 §5.2), so it counts for nothing. */
    private const val WEBKIT_NAME = "-apple-system"

    /** Is the system font the FIRST choice of [properties]? Only then is the
     *  line its line: every machine has a system font, so nothing falls through. */
    fun isFirstFamily(properties: List<IRProperty>): Boolean =
        families(properties.lastOrNull { it.type == "FontFamily" }?.data)
            .firstOrNull { it != WEBKIT_NAME } in NAMES

    /** The length of ascent and descent together at [fontSizePx], in whole
     *  pixels: the `normal` line, and how far an upright glyph moves a vertical
     *  line down (css-writing-modes-4 §5.1, a font without vertical metrics). */
    fun linePx(fontSizePx: Double, font: Font = REFERENCE): Double =
        floor(font.ascentEm * fontSizePx + 0.5) + floor(font.descentEm * fontSizePx + 0.5)

    /**
     * [properties] with a declared `line-height: normal` as the number it is in
     * the system font; the same list when that is not what they ask for. A
     * number, because `normal` is inherited as a keyword and scales with the
     * size of each descendant.
     */
    fun apply(properties: List<IRProperty>, enabled: Boolean, font: Font = REFERENCE): List<IRProperty> {
        if (!enabled) return properties
        val at = properties.indexOfLast { it.type == LineHeightNormal.PROPERTY_TYPE }
        if (at < 0 || !LineHeightNormal.isDeclaredNormal(properties[at].data)) return properties
        if (!isFirstFamily(properties)) return properties
        val size = com.styleconverter.runtime.core.variables.DynamicValueResolver
            .fontSizePxOf(properties)?.toDouble() ?: 16.0
        if (size <= 0.0) return properties
        val ratio = linePx(size, font) / size
        return properties.toMutableList().also { it[at] = IRProperty(LineHeightNormal.PROPERTY_TYPE, number(ratio)) }
    }

    /** One line of generated text in this font is [lineHeight] high (CSS 2.1
     *  §10.8.1). Compose takes the taller line of the fallback face that a "▸"
     *  comes from. Any other font, or several lines: nothing changes. */
    fun lineBox(properties: List<IRProperty>, lineHeight: TextUnit, enabled: Boolean): Modifier =
        if (!enabled || !lineHeight.isSp || !isFirstFamily(properties)) Modifier
        else Modifier.layout { measurable, constraints ->
            val text = measurable.measure(constraints)
            val line = lineHeight.toPx().roundToInt()
            val height = if (text.height in line until 2 * line) line else text.height
            layout(text.width, height) { text.place(0, (height - text.height) / 2) }
        }

    /** The wire form of a unitless line-height. */
    private fun number(ratio: Double): JsonElement = buildJsonObject {
        put("multiplier", ratio)
        putJsonObject("original") {
            put("type", "number")
            put("value", ratio)
        }
    }

    /** A family list in lower case: the wire is an array of names. */
    private fun families(data: JsonElement?): List<String> =
        (data as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.lowercase() }
}
