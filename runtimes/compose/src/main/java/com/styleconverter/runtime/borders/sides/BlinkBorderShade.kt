package com.styleconverter.runtime.borders.sides

import androidx.compose.ui.graphics.Color

/**
 * The two shades of the 3D border styles (groove / ridge / inset / outset).
 *
 * css-backgrounds-3 §3.2 only names the styles; the shades are the browser's own, so the
 * browser of the reference pictures is the contract. Measured in Chrome 155 (wave 58, lane L28:
 * 8000 random colours and the 180 nearest each limit, no exception):
 *
 *  - a normal colour: the dark edge is [darker] and the light edge is [lighter] — a `#008000`
 *    groove is (0,44,0) and (0,212,0). The light edge used to stay the declared colour, which
 *    is what older versions of the browser did;
 *  - a colour lighter than rgb(235,235,235) cannot get lighter: its light edge is itself;
 *  - a colour as dark as rgb(32,32,32) or darker cannot get darker: its dark edge is [lighter]
 *    and its light edge is that, lightened again. Black gives (84,84,84) and (168,168,168).
 *
 * "Lighter" and "darker" compare WCAG relative luminance. Pinned with one table on both
 * natives (BorderShadeBlinkGateTest / BordersTests.testBorderShadesOfChrome); twin of iOS
 * `StyleEngine/borders/sides/BlinkBorderShade.swift`.
 *
 * Channels are packed to 8 bits first ([pack8]). A Compose sRGB Color already is; the Swift
 * twin reads raw floats, and a colour next to a limit must not differ between the two.
 */
internal object BlinkBorderShade {

    /** The colour of one edge of [base]: the light one when [lighten], else the dark one. */
    fun shade(base: Color, lighten: Boolean): Color {
        val luminance = relativeLuminance(pack8(base.red), pack8(base.green), pack8(base.blue))
        if (luminance <= DARK_LIMIT) return if (lighten) lighter(lighter(base)) else lighter(base)
        if (!lighten) return darker(base)
        return if (luminance > LIGHT_LIMIT) base else lighter(base)
    }

    /** Every channel times (v + 0.33) / v, v being the largest one and the result at most 1. */
    private fun lighter(c: Color): Color {
        val v = maxOf(c.red, c.green, c.blue)
        // Black has no hue to scale: a fixed grey.
        if (v <= 0f) return Color(84 / 255f, 84 / 255f, 84 / 255f, c.alpha)
        return scaled(c, kotlin.math.min(1f, v + 0.33f) / v)
    }

    /** Every channel times (v − 0.33) / v, at least 0. */
    private fun darker(c: Color): Color = scaled(c, darkMultiplier(maxOf(c.red, c.green, c.blue)))

    private fun scaled(c: Color, m: Float) =
        Color(red = c.red * m, green = c.green * m, blue = c.blue * m, alpha = c.alpha)

    /** The factor of [darker] for a colour whose largest channel is [v]. */
    fun darkMultiplier(v: Float): Float =
        if (v <= 0f) 0f else ((v - 0.33f) / v).coerceAtLeast(0f)

    /** A channel as Compose stores it: round(c · 255) / 255. */
    fun pack8(c: Float): Double = Math.round(c.toDouble() * 255.0) / 255.0

    /** WCAG relative luminance, with the sRGB knee at 0.04045 as the browser has it. */
    fun relativeLuminance(r: Double, g: Double, b: Double): Double {
        fun linearize(c: Double): Double =
            if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        return 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)
    }

    private val DARK_LIMIT = (32 / 255.0).let { relativeLuminance(it, it, it) }
    private val LIGHT_LIMIT = (235 / 255.0).let { relativeLuminance(it, it, it) }
}
