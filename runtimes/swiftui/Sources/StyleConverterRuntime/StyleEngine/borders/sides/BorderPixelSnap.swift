//
//  BorderPixelSnap.swift
//  StyleEngine/borders/sides — wave 58.
//
//  css-values-4 §6.1.1 "snap a length as a border width": a border is a whole
//  number of DEVICE pixels, rounded down, but never thinner than one. On a 3x
//  screen 0.5px is one device pixel (a third of a CSS px), not a whole CSS px.
//
//  Border widths are read in many places (paint, content inset, sizing, clip)
//  by an extractor that has no environment, and all of them must agree, so the
//  scale is one value of the process. ComponentRenderer binds it before it
//  reads a property. Twin: BorderPixelSnap.kt.
//

import CoreGraphics

enum BorderPixelSnap {

    /// Device pixels per CSS px; 1 until a renderer says otherwise.
    private(set) static var scale: CGFloat = 1

    /// The WPT pages are compared at one device pixel per CSS px, whatever the
    /// screen has. An app's page follows the same browser rules (`wptCaptureMode`)
    /// but lies on a real screen: `metrics` is `device` there (StylePageMetrics).
    static func bind(displayScale: CGFloat, wptCaptureMode: Bool, metrics: StylePageMetrics = .reference) {
        let isPicture = wptCaptureMode && metrics == .reference
        scale = isPicture || !(displayScale > 0) ? 1 : displayScale
    }

    /// `width` in CSS px, snapped for `scale` device pixels per CSS px.
    static func snap(_ width: CGFloat, scale: CGFloat = BorderPixelSnap.scale) -> CGFloat {
        if width <= 0 { return width }
        // The small addition keeps a width that IS whole (n / scale * scale)
        // from losing a pixel to rounding.
        let device = max(1, (width * scale + 1e-3).rounded(.down))
        return device / scale
    }
}
