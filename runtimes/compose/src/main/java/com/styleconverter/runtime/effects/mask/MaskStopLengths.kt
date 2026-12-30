package com.styleconverter.runtime.effects.mask

// ── Wave 61 — stops of a mask at a length ────────────────────────────────
//
// `linear-gradient(to right, #000 calc(100% - 40px), transparent)` fades the last 40px of
// a row. The stops were read in percent only, and one at a length was spread evenly. The
// place of such a stop is known where the box is: there the whole list goes through the
// rules of css-images-4 §3.5.3 (GradientStopResolver) and comes back in shares of the line.
// A mask whose stops are all percentages does not come here.

import androidx.compose.ui.geometry.Size
import com.styleconverter.runtime.color.ColorApplier
import com.styleconverter.runtime.color.ColorStop
import com.styleconverter.runtime.color.GradientInterpolation
import com.styleconverter.runtime.color.GradientStopResolver
import com.styleconverter.runtime.core.variables.SideShare
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object MaskStopLengths {

    /** `40px` or `calc(100% - 40px)` of the wire's `positionLength`; null for a stop in percent. */
    fun text(length: JsonElement?): String? = SideShare.readable(length)
        ?: ((length as? JsonObject)?.get("px") as? JsonPrimitive)?.contentOrNull?.let { "${it}px" }

    /** [gradient] on a box of [size] with shares for all stops, or as it is when it has them. */
    fun placed(gradient: MaskGradientConfig, size: Size, density: Float): MaskGradientConfig = when (gradient) {
        is MaskGradientConfig.Linear ->
            on(ColorApplier.lineLengthPx(gradient.angle, size) / density, gradient.colorStops, gradient.repeating)
                ?.let { gradient.copy(colorStops = it, repeating = false) }
        is MaskGradientConfig.Radial ->
            on(MaskApplier.radialMaskRadii(gradient.shape, gradient.centerX, gradient.centerY, size.width, size.height).first / density,
                gradient.colorStops, gradient.repeating)?.let { gradient.copy(colorStops = it, repeating = false) }
        // Its stops are angles.
        is MaskGradientConfig.Conic -> null
    } ?: gradient

    private fun on(line: Float, stops: List<MaskColorStop>, repeating: Boolean): List<MaskColorStop>? {
        if (stops.none { it.length != null }) return null
        val read = stops.map { ColorStop(it.color, it.position, it.position.takeIf { _ -> it.isDeclared }, positionText = it.length) }
        return GradientStopResolver.resolvedRamp(read, line, repeating, GradientInterpolation.LEGACY).map { MaskColorStop(it.toColor(), it.loc) }
    }
}
