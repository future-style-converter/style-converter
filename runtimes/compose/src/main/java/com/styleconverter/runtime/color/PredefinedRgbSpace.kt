package com.styleconverter.runtime.color

import kotlin.math.pow

/**
 * The predefined RGB spaces of css-color-4 §10 that a gradient can blend in besides sRGB:
 * display-p3, display-p3-linear, a98-rgb, prophoto-rgb and rec2020 (wave 57, lane L13 U1).
 *
 * Each one is a transfer curve plus a matrix between its linear light and XYZ. The matrices are
 * the css-color-4 "Sample code for color conversions" constants, written as the spec's own
 * fractions. Before this file the runtime did not know these spaces and blended in sRGB, so
 * `linear-gradient(in display-p3, red, lime)` was (128,128,0) in the middle and not (180,150,26).
 *
 * Twin of iOS `StyleEngine/background/PredefinedRgbSpace.swift`; keep the constants in step.
 */
internal class PredefinedRgbSpace private constructor(
    /** Linear light of this space → XYZ, and back. Relative to D50 when [d50]. */
    private val linToXyz: Array<DoubleArray>,
    private val xyzToLin: Array<DoubleArray>,
    /** ProPhoto has a D50 white; the runtime's hub is XYZ D65. */
    private val d50: Boolean,
    /** Encoded component → linear light, and back, for magnitudes (sign is kept outside). */
    private val decode: (Double) -> Double,
    private val encode: (Double) -> Double
) {
    /** XYZ D65 → the encoded components a gradient blends. */
    fun fromXyz(xyz: GradientColorMath.Triple3): GradientColorMath.Triple3 {
        val hub = if (d50) GradientColorMath.mul(GradientColorMath.d65ToD50, xyz) else xyz
        return each(GradientColorMath.mul(xyzToLin, hub), encode)
    }

    /** The encoded components → XYZ D65. */
    fun toXyz(v: GradientColorMath.Triple3): GradientColorMath.Triple3 {
        val hub = GradientColorMath.mul(linToXyz, each(v, decode))
        return if (d50) GradientColorMath.mul(GradientColorMath.d50ToD65, hub) else hub
    }

    companion object {
        /** Apply a curve per channel, mirrored for negative values as the spec's sample code
         *  does: a colour outside the space must stay continuous through the round trip. */
        private fun each(v: GradientColorMath.Triple3, f: (Double) -> Double): GradientColorMath.Triple3 {
            fun one(c: Double) = if (c < 0) -f(-c) else f(c)
            return GradientColorMath.Triple3(one(v.c0), one(v.c1), one(v.c2))
        }

        private val P3_TO_XYZ = arrayOf(
            doubleArrayOf(608311.0 / 1250200, 189793.0 / 714400, 198249.0 / 1000160),
            doubleArrayOf(35783.0 / 156275, 247089.0 / 357200, 198249.0 / 2500400),
            doubleArrayOf(0.0, 32229.0 / 714400, 5220557.0 / 5000800))
        private val XYZ_TO_P3 = arrayOf(
            doubleArrayOf(446124.0 / 178915, -333277.0 / 357830, -72051.0 / 178915),
            doubleArrayOf(-14852.0 / 17905, 63121.0 / 35810, 423.0 / 17905),
            doubleArrayOf(11844.0 / 330415, -50337.0 / 660830, 316169.0 / 330415))
        private val A98_TO_XYZ = arrayOf(
            doubleArrayOf(573536.0 / 994567, 263643.0 / 1420810, 187206.0 / 994567),
            doubleArrayOf(591459.0 / 1989134, 6239551.0 / 9945670, 374412.0 / 4972835),
            doubleArrayOf(53769.0 / 1989134, 351524.0 / 4972835, 4929758.0 / 4972835))
        private val XYZ_TO_A98 = arrayOf(
            doubleArrayOf(1829569.0 / 896150, -506331.0 / 896150, -308931.0 / 896150),
            doubleArrayOf(-851781.0 / 878810, 1648619.0 / 878810, 36519.0 / 878810),
            doubleArrayOf(16779.0 / 1248040, -147721.0 / 1248040, 1266979.0 / 1248040))
        private val PROPHOTO_TO_XYZ_D50 = arrayOf(
            doubleArrayOf(0.79776664490064230, 0.13518129740053308, 0.03134773412839220),
            doubleArrayOf(0.28807482881940130, 0.71183523424187300, 0.00008993693872564),
            doubleArrayOf(0.0, 0.0, 0.82510460251046020))
        private val XYZ_D50_TO_PROPHOTO = arrayOf(
            doubleArrayOf(1.34578688164715830, -0.25557208737979464, -0.05110186497554526),
            doubleArrayOf(-0.54463070512490190, 1.50824774284514680, 0.02052744743642139),
            doubleArrayOf(0.0, 0.0, 1.21196754563894520))
        private val REC2020_TO_XYZ = arrayOf(
            doubleArrayOf(63426534.0 / 99577255, 20160776.0 / 139408157, 47086771.0 / 278816314),
            doubleArrayOf(26158966.0 / 99577255, 472592308.0 / 697040785, 8267143.0 / 139408157),
            doubleArrayOf(0.0, 19567812.0 / 697040785, 295819943.0 / 278816314))
        private val XYZ_TO_REC2020 = arrayOf(
            doubleArrayOf(30757411.0 / 17917100, -6372589.0 / 17917100, -4539589.0 / 17917100),
            doubleArrayOf(-19765991.0 / 29648200, 47925759.0 / 29648200, 467509.0 / 29648200),
            doubleArrayOf(792561.0 / 44930125, -1921689.0 / 44930125, 42328811.0 / 44930125))

        // rec2020 keeps the two-part BT.2020 camera curve: a pure 2.4 power, which newer spec
        // drafts use, gives (197,158,16) where Chrome's reference picture shows (197,160,16).
        private const val REC_ALPHA = 1.09929682680944
        private const val REC_BETA = 0.018053968510807

        /** Display P3 has sRGB's own curve on wider primaries. */
        private val P3 = PredefinedRgbSpace(P3_TO_XYZ, XYZ_TO_P3, false,
            GradientColorMath::srgbToLinear, GradientColorMath::linearToSrgb)
        /** The same primaries without a curve. */
        private val P3_LINEAR = PredefinedRgbSpace(P3_TO_XYZ, XYZ_TO_P3, false, { it }, { it })
        /** Adobe RGB (1998): a pure power of 563/256. */
        private val A98 = PredefinedRgbSpace(A98_TO_XYZ, XYZ_TO_A98, false,
            { it.pow(563.0 / 256) }, { it.pow(256.0 / 563) })
        /** ProPhoto: a power of 1.8 with a straight piece near black. */
        private val PROPHOTO = PredefinedRgbSpace(PROPHOTO_TO_XYZ_D50, XYZ_D50_TO_PROPHOTO, true,
            { if (it <= 16.0 / 512) it / 16 else it.pow(1.8) },
            { if (it >= 1.0 / 512) it.pow(1 / 1.8) else it * 16 })
        private val REC = PredefinedRgbSpace(REC2020_TO_XYZ, XYZ_TO_REC2020, false,
            { if (it < REC_BETA * 4.5) it / 4.5 else ((it + REC_ALPHA - 1) / REC_ALPHA).pow(1 / 0.45) },
            { if (it > REC_BETA) REC_ALPHA * it.pow(0.45) - (REC_ALPHA - 1) else it * 4.5 })

        /** The space behind a gradient's `in <space>`, or null when it is not one of these. */
        fun of(space: GradientInterpolation.Space): PredefinedRgbSpace? = when (space) {
            GradientInterpolation.Space.DISPLAY_P3 -> P3
            GradientInterpolation.Space.DISPLAY_P3_LINEAR -> P3_LINEAR
            GradientInterpolation.Space.A98_RGB -> A98
            GradientInterpolation.Space.PROPHOTO_RGB -> PROPHOTO
            GradientInterpolation.Space.REC2020 -> REC
            else -> null
        }
    }
}
