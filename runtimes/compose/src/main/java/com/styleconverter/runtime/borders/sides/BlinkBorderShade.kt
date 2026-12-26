package com.styleconverter.runtime.borders.sides

// Compose Color is pure Kotlin (packed-ULong channels), so this whole file
// runs in the JVM unit suite; BorderShadeBlinkGateTest pins the palette.
import androidx.compose.ui.graphics.Color

/**
 * Blink's two-tone palette for the 3D border styles (groove/ridge/inset/
 * outset), the ONE Compose implementation; twin of the iOS
 * `StyleEngine/borders/sides/BlinkBorderShade.swift`, pinned with the same
 * table (BordersTests.testBlinkBorderPalette). 3D shading is UA-defined
 * (css-backgrounds-3 §3.2 only names the styles), so the reference browser's own
 * arithmetic is the contract.
 *
 * Wave 58 (lane L7, U5): the browser changed it, and the former port drew
 * `<table border>` in 84 and 0 where Chrome paints 168 and 84. The rule below was
 * read off Chrome 155's pixels for 12,000 colours; it depends on the colour's
 * luminance (WCAG) only:
 *
 *  | luminance               | dark edge | light edge     |
 *  |-------------------------|-----------|----------------|
 *  | up to that of grey 32   | Light(c)  | Light(Light(c)) |
 *  | between                 | Dark(c)   | Light(c)       |
 *  | above that of grey 235  | Dark(c)   | c              |
 *
 * Dark() and Light() are color.cc's: 0.33 less or more on the largest channel,
 * the others in proportion; Light(black) is rgb(84, 84, 84).
 */
internal object BlinkBorderShade {

    /**
     * The band colour for [base]: the light edge when [lighten], else the dark
     * edge. Alpha is carried over. Compose packs every sRGB channel to k/255 at
     * construction, so the thresholds see 8-bit values as Blink's do.
     */
    fun shade(base: Color, lighten: Boolean): Color {
        val luminance = relativeLuminance(base.red.toDouble(), base.green.toDouble(), base.blue.toDouble())
        // EPSILON: k/255 as a float and as a double differ in the 8th digit.
        if (luminance <= DARK_LIMIT + EPSILON) return light(base).let { if (lighten) light(it) else it }
        return when {
            !lighten -> dark(base)
            luminance > BRIGHT_LIMIT + EPSILON -> base
            else -> light(base)
        }
    }

    /** Color::Dark(): every channel scaled by one multiplier, so the hue stays. */
    private fun dark(c: Color): Color = scaled(c, darkMultiplier(maxOf(c.red, c.green, c.blue)))

    /** Color::Light(): the largest channel gains 0.33, up to 1; black has none to scale. */
    private fun light(c: Color): Color {
        val v = maxOf(c.red, c.green, c.blue)
        if (v <= 0f) return Color(84 / 255f, 84 / 255f, 84 / 255f, c.alpha)
        return scaled(c, minOf(1f, v + 0.33f) / v)
    }

    private fun scaled(c: Color, m: Float) =
        Color(red = c.red * m, green = c.green * m, blue = c.blue * m, alpha = c.alpha)

    /** Color::Dark()'s multiplier for a largest channel of [v]; 0 up to v = 0.33. */
    fun darkMultiplier(v: Float): Float =
        if (v <= 0f) 0f else ((v - 0.33f) / v).coerceAtLeast(0f)

    /**
     * ui/gfx/color_utils.cc GetRelativeLuminance4f: WCAG's relative luminance, with
     * the 0.04045 knee of sRGB (not the 0.03928 of the WCAG 2.0 text).
     */
    fun relativeLuminance(r: Double, g: Double, b: Double): Double {
        fun linearize(c: Double): Double =
            if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        return 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)
    }

    private val DARK_LIMIT = (32 / 255.0).let { relativeLuminance(it, it, it) }
    private val BRIGHT_LIMIT = (235 / 255.0).let { relativeLuminance(it, it, it) }
    private const val EPSILON = 1e-7
}
