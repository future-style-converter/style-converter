package com.styleconverter.runtime.borders.sides

import kotlin.math.floor

/**
 * css-values-4 §6.1.1 "snap a length as a border width": a border is a whole number of DEVICE pixels, rounded down, but
 * never thinner than one. On a 3x screen 0.5px is one device pixel (a third of a CSS px), not a whole CSS px.
 *
 * Border widths are read in many places (paint, content inset, sizing, clip, margin collapse) by an extractor that has
 * no density, and all of them must agree, so the scale is one value of the process. ComponentRenderer binds it before
 * it reads a property. Twin: BorderPixelSnap.swift.
 */
internal object BorderPixelSnap {

    /** Device pixels per CSS px; 1 until a renderer says otherwise. */
    @Volatile
    var scale: Float = 1f
        private set

    /**
     * The WPT pages are compared at one device pixel per CSS px, whatever the screen has. [device]: an app's
     * page (StylePageMetrics), which has the browser's rules too, but the pixels of its own screen.
     */
    fun bind(density: Float, wptCaptureMode: Boolean, device: Boolean = false) {
        scale = if (wptCaptureMode && !device || !(density > 0f)) 1f else density
    }

    /** [width] in CSS px, snapped for [scale] device pixels per CSS px. */
    fun snap(width: Float, scale: Float = this.scale): Float {
        if (width <= 0f) return width
        // The small addition keeps a width that IS whole (n / scale * scale) from losing a pixel to rounding.
        val device = floor(width * scale + 1e-3f).coerceAtLeast(1f)
        return device / scale
    }
}
