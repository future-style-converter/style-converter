// TextShadowPixels.kt
// Typography — wave 60: the shadow of letters on a screen with more than one pixel in a css px.
package com.styleconverter.runtime.typography

import androidx.compose.ui.graphics.Shadow
import com.styleconverter.runtime.effects.shadow.ShadowApplier

/**
 * Compose takes a text's shadow in pixels, the extractor reads it in css px. The
 * blur goes back to the css number first, since the way from it to Skia's radius
 * is no product (ShadowApplier.blurMaskRadius).
 */
internal fun Shadow.inPixels(density: Float): Shadow {
    if (density == 1f) return this
    val blur = if (blurRadius > 0f) ShadowApplier.blurMaskRadius(ShadowApplier.cssBlur(blurRadius) * density) else 0f
    return copy(offset = offset * density, blurRadius = blur)
}
