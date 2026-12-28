// GradientInCssPx.kt
// Color — wave 60: gradients on a screen with more than one pixel in a css px.
package com.styleconverter.runtime.color

import android.graphics.Matrix
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush

/**
 * The lengths of a gradient (`#000 0 10px`, `circle at 20px 20px`) are css px,
 * the box it fills is measured in pixels of the screen. So the shader is made for
 * the box in css px and then drawn [density] times as large (css-images-3 §3.4:
 * a stop's place is a length on the gradient line). Without it the stripes of an app
 * on a phone with three pixels in a css px are a third as wide as in the pictures.
 * With one pixel in a css px it is this very brush.
 */
internal fun Brush.inCssPx(density: Float): Brush {
    if (density == 1f || this !is ShaderBrush) return this
    val inner = this
    return object : ShaderBrush() {
        override fun createShader(size: Size): Shader = inner.createShader(size / density).apply {
            val matrix = Matrix()
            getLocalMatrix(matrix)
            matrix.postScale(density, density)
            setLocalMatrix(matrix)
        }
    }
}
