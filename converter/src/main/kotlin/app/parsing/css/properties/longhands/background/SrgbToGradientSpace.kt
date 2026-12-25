package app.parsing.css.properties.longhands.background

import app.irmodels.SRGB
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * sRGB to a gradient's blend space, for [GradientMissingComponents]: a stop that says `none`
 * borrows a component of its neighbour, and the neighbour (`red`, `#00f`) is usually written in
 * another syntax. The opposite direction lives in `ColorConversion`; formulas and matrices are
 * the css-color-4 sample code, the same numbers as the runtimes' `GradientColorMath`.
 */
internal object SrgbToGradientSpace {

    /**
     * The three components of [c] in [space], or null for a space without a formula here (the
     * wide-gamut and XYZ ones). A hue that means nothing, because the colour is grey, comes back
     * as a null component: css-color-4 §13.2 counts it as missing after a conversion.
     */
    fun convert(c: SRGB, space: String): Array<Double?>? = when (space) {
        "srgb" -> arrayOf(c.r, c.g, c.b)
        "srgb-linear" -> arrayOf(linear(c.r), linear(c.g), linear(c.b))
        "hsl" -> hsl(c)
        // §8: the hue of hsl, then how much white and how much black, in percent.
        "hwb" -> arrayOf(hsl(c)[0], min(c.r, min(c.g, c.b)) * 100, (1 - max(c.r, max(c.g, c.b))) * 100)
        "lab" -> lab(c).let { arrayOf(it[0], it[1], it[2]) }
        "oklab" -> oklab(c).let { arrayOf(it[0], it[1], it[2]) }
        // The chroma limits below which a hue is noise are the runtimes' (hueIsPowerless).
        "lch" -> polar(lab(c), 0.02)
        "oklch" -> polar(oklab(c), 2e-4)
        else -> null
    }

    /** §10.2: undo the sRGB transfer curve. */
    private fun linear(v: Double): Double {
        // Mirrored for the slightly negative channels a conversion can leave behind.
        val a = abs(v)
        val out = if (a <= 0.04045) a / 12.92 else ((a + 0.055) / 1.055).pow(2.4)
        return if (v < 0) -out else out
    }

    /** §7.1: hue in degrees (null for a grey), saturation and lightness in percent. */
    private fun hsl(c: SRGB): Array<Double?> {
        val hi = max(c.r, max(c.g, c.b))
        val lo = min(c.r, min(c.g, c.b))
        val d = hi - lo
        val l = (hi + lo) / 2
        // Equal channels: no hue at all.
        if (d < 1e-9) return arrayOf(null, 0.0, l * 100)
        // The sector of the colour wheel is named by the largest channel.
        val sector = when (hi) {
            c.r -> (c.g - c.b) / d + (if (c.g < c.b) 6 else 0)
            c.g -> (c.b - c.r) / d + 2
            else -> (c.r - c.g) / d + 4
        }
        return arrayOf(sector * 60, (hi - l) / min(l, 1 - l) * 100, l * 100)
    }

    /** §9.3: lightness, chroma and hue of a lab-like triple; no hue under [noise] chroma. */
    private fun polar(v: DoubleArray, noise: Double): Array<Double?> {
        val chroma = hypot(v[1], v[2])
        // atan2 answers -180..180, CSS hues run 0..360.
        val hue = (atan2(v[2], v[1]) * 180 / PI + 360) % 360
        return arrayOf(v[0], chroma, if (chroma < noise) null else hue)
    }

    /** §9.1: CIE Lab, which is defined against the D50 white. */
    private fun lab(c: SRGB): DoubleArray {
        val d50 = mul(D65_TO_D50, mul(RGB_TO_XYZ, linear(c.r), linear(c.g), linear(c.b)))
        // Cube root above the CIE threshold, a straight line under it.
        fun f(t: Double) = if (t > 216.0 / 24389) cbrt(t) else (24389.0 / 27 * t + 16) / 116
        val x = f(d50[0] / (0.3457 / 0.3585))
        val y = f(d50[1])
        val z = f(d50[2] / ((1.0 - 0.3457 - 0.3585) / 0.3585))
        return doubleArrayOf(116 * y - 16, 500 * (x - y), 200 * (y - z))
    }

    /** §9.2: Oklab, through the cone responses. */
    private fun oklab(c: SRGB): DoubleArray {
        val lms = mul(XYZ_TO_LMS, mul(RGB_TO_XYZ, linear(c.r), linear(c.g), linear(c.b)))
        return mul(LMS_TO_OKLAB, cbrt(lms[0]), cbrt(lms[1]), cbrt(lms[2]))
    }

    /** Row-major 3x3 matrix times a column vector. */
    private fun mul(m: Array<DoubleArray>, x: Double, y: Double, z: Double) =
        DoubleArray(3) { m[it][0] * x + m[it][1] * y + m[it][2] * z }

    /** The same for a vector that is already an array. */
    private fun mul(m: Array<DoubleArray>, v: DoubleArray) = mul(m, v[0], v[1], v[2])

    /** Linear sRGB to XYZ (D65). */
    private val RGB_TO_XYZ = arrayOf(
        doubleArrayOf(0.41239079926595934, 0.357584339383878, 0.1804807884018343),
        doubleArrayOf(0.21263900587151027, 0.715168678767756, 0.07219231536073371),
        doubleArrayOf(0.01933081871559182, 0.11919477979462598, 0.9505321522496607),
    )

    /** Bradford adaptation from the D65 to the D50 white. */
    private val D65_TO_D50 = arrayOf(
        doubleArrayOf(1.0479298208405488, 0.022946793341019088, -0.05019222954313557),
        doubleArrayOf(0.029627815688159344, 0.990434484573249, -0.01707382502938514),
        doubleArrayOf(-0.009243058152591178, 0.015055144896577895, 0.7518742899580008),
    )

    /** XYZ (D65) to cone responses. */
    private val XYZ_TO_LMS = arrayOf(
        doubleArrayOf(0.8190224379967030, 0.3619062600528904, -0.1288737815209879),
        doubleArrayOf(0.0329836539323885, 0.9292868615863434, 0.0361446663126290),
        doubleArrayOf(0.0481771893596242, 0.2642395317527308, 0.6335478284694309),
    )

    /** Cube roots of the cone responses to Oklab. */
    private val LMS_TO_OKLAB = arrayOf(
        doubleArrayOf(0.2104542683093140, 0.7936177747023054, -0.0040720430116193),
        doubleArrayOf(1.9779985324311684, -2.4285922420485799, 0.4505937096174110),
        doubleArrayOf(0.0259040424655478, 0.7827717124575296, -0.8086757549230774),
    )
}
