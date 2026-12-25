package com.styleconverter.runtime.color

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * The authored components of a `lab()` / `lch()` / `oklab()` / `oklch()` gradient stop.
 *
 * Every colour also travels as sRGB clipped to 0..1, and that is what the ramp used to start
 * from. For a colour outside sRGB the clip already changed hue and chroma: `lch(50% 100% 0deg)`
 * became a 0.50/76/8deg pink, so the whole band came out washed out (WPT css-images
 * gradient-decreasing-hue-lch / gradient-increasing-hue-lch, wave 56 lane L8 U6). css-color-4
 * §13 interpolates the colour the author wrote and only the painted result is fitted to the
 * screen, so the ramp needs these components, and clips its output.
 *
 * Byte-parallel twin of iOS `StyleEngine/background/TypedStopColor.swift`; the web runtime does
 * the same by re-emitting the authored function (`typedLabOriginalCss`).
 */
data class TypedStopColor(
    /** LAB, LCH, OKLAB or OKLCH. */
    val space: GradientInterpolation.Space,
    /** (l, a, b) or (l, c, h) — the order GradientColorMath uses. */
    val c0: Double, val c1: Double, val c2: Double
) {
    /**
     * These components expressed in the ramp's space, NOT clipped, or null when the ramp must
     * keep reading the clipped sRGB value.
     */
    internal fun inRampSpace(ramp: GradientInterpolation.Space): GradientColorMath.Triple3? = when (ramp) {
        // Same space: the author's own numbers. No round trip, so two equal hues stay equal and
        // cannot turn into 0 against 359.99 under `increasing` / `decreasing`.
        space -> GradientColorMath.Triple3(c0, c1, c2)
        // No clause: the historical ramp, left exactly as it was.
        GradientInterpolation.Space.LEGACY -> null
        // hsl/hwb are defined on the sRGB cube; outside it they give negative saturations that
        // browsers normalise in their own way. No corpus test has one, so nothing is claimed.
        GradientInterpolation.Space.HSL, GradientInterpolation.Space.HWB -> null
        // Every other space is reached through sRGB components that may leave 0..1.
        else -> GradientColorMath.fromSrgb(
            GradientColorMath.toSrgb(GradientColorMath.Triple3(c0, c1, c2), space, clipped = false), ramp)
    }

    companion object {
        /**
         * Read the wire colour `{srgb:…, original:{type:"lch", l, c, h}}` (lab/oklab carry
         * a/b). Null for every other colour, which then keeps the sRGB path.
         */
        fun fromWire(color: JsonElement?): TypedStopColor? {
            val o = (color as? JsonObject)?.get("original") as? JsonObject ?: return null
            // A missing or non-numeric channel is not a usable triple; the caller falls back.
            fun num(k: String): Double? = (o[k] as? JsonPrimitive)?.doubleOrNull
            val space = when ((o["type"] as? JsonPrimitive)?.contentOrNull) {
                "lab" -> GradientInterpolation.Space.LAB
                "lch" -> GradientInterpolation.Space.LCH
                "oklab" -> GradientInterpolation.Space.OKLAB
                "oklch" -> GradientInterpolation.Space.OKLCH
                else -> return null                             // rgb, hsl, named, color-mix, …
            }
            // lab/oklab: (l, a, b); lch/oklch: (l, c, h) — the order GradientColorMath uses.
            val polar = space.isPolar
            val l = num("l") ?: return null
            val second = num(if (polar) "c" else "a") ?: return null
            val third = num(if (polar) "h" else "b") ?: return null
            // The OK spaces count lightness 0..1. Documents converted before wave 48 carry
            // 0..100 there; those keep the clipped sRGB value (same guard as the web runtime).
            val okSpace = space == GradientInterpolation.Space.OKLAB || space == GradientInterpolation.Space.OKLCH
            if (okSpace && l > 1.5) return null
            return TypedStopColor(space, l, second, third)
        }
    }
}
