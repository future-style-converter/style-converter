//
//  BlinkBorderShade.swift
//  StyleConverterRuntime — borders/sides
//
//  Blink's two-tone palette for the 3D border styles (groove/ridge/inset/
//  outset), the ONE iOS implementation; twin of the Compose BlinkBorderShade.kt,
//  pinned with the same table (BorderShadeBlinkGateTest). 3D shading is
//  UA-defined (css-backgrounds-3 §3.2 only names the styles), so the reference
//  browser's own arithmetic is the contract.
//
//  Wave 58 (lane L7, U5): the browser changed it, and the former port drew
//  `<table border>` in 84 and 0 where Chrome paints 168 and 84. The rule below was
//  read off Chrome 155's pixels for 12,000 colours; it depends on the colour's
//  luminance (WCAG) only:
//
//    luminance                 dark edge   light edge
//    up to that of grey 32     Light(c)    Light(Light(c))
//    between                   Dark(c)     Light(c)
//    above that of grey 235    Dark(c)     c
//
//  Dark() and Light() are color.cc's: 0.33 less or more on the largest channel,
//  the others in proportion; Light(black) is rgb(84, 84, 84).
//

import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

enum BlinkBorderShade {

    private typealias RGB = (r: CGFloat, g: CGFloat, b: CGFloat)

    /// The band colour for `base`: the light edge when `light`, else the dark
    /// edge. Alpha is carried over. A colour UIColor cannot turn into RGB
    /// (dynamic, catalog) stays as it is rather than guessing.
    static func shade(_ base: Color, light: Bool) -> Color {
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        guard UIColor(base).getRed(&r, green: &g, blue: &b, alpha: &a) else { return base }
        // Compose stores k/255 per channel; the same values here, so that a
        // colour near a threshold gets one verdict on both platforms.
        let c: RGB = (pack8(r), pack8(g), pack8(b))
        let luminance = relativeLuminance(Double(c.r), Double(c.g), Double(c.b))
        let out: RGB
        if luminance <= darkLimit + epsilon {
            let once = lighter(c)
            out = light ? lighter(once) : once
        } else if !light {
            out = scaled(c, darkMultiplier(max(c.r, max(c.g, c.b))))
        } else if luminance > brightLimit + epsilon {
            return base
        } else {
            out = lighter(c)
        }
        return Color(red: out.r, green: out.g, blue: out.b, opacity: a)
    }

    /// Color::Light(): the largest channel gains 0.33, up to 1; black has none to scale.
    private static func lighter(_ c: RGB) -> RGB {
        let v = max(c.r, max(c.g, c.b))
        if v <= 0 { return (84.0 / 255.0, 84.0 / 255.0, 84.0 / 255.0) }
        return scaled(c, min(1, v + 0.33) / v)
    }

    private static func scaled(_ c: RGB, _ m: CGFloat) -> RGB { (c.r * m, c.g * m, c.b * m) }

    /// Color::Dark()'s multiplier for a largest channel of `v`; 0 up to v = 0.33.
    static func darkMultiplier(_ v: CGFloat) -> CGFloat {
        v <= 0 ? 0 : max(0, (v - 0.33) / v)
    }

    /// Compose's channel store: `((c · 255) + 0.5).toInt()`, round half up.
    static func pack8(_ c: CGFloat) -> CGFloat {
        (c * 255).rounded() / 255
    }

    /// ui/gfx/color_utils.cc GetRelativeLuminance4f: WCAG's relative luminance, with
    /// the 0.04045 knee of sRGB (not the 0.03928 of the WCAG 2.0 text).
    static func relativeLuminance(_ r: Double, _ g: Double, _ b: Double) -> Double {
        func linearize(_ c: Double) -> Double {
            c <= 0.04045 ? c / 12.92 : pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)
    }

    private static let darkLimit = relativeLuminance(32 / 255.0, 32 / 255.0, 32 / 255.0)
    private static let brightLimit = relativeLuminance(235 / 255.0, 235 / 255.0, 235 / 255.0)
    private static let epsilon = 1e-7
}
