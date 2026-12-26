//
//  BlinkBorderShade.swift
//  StyleConverterRuntime — borders/sides
//
//  The two shades of the 3D border styles (groove / ridge / inset / outset).
//
//  css-backgrounds-3 §3.2 only names the styles; the shades are the browser's
//  own, so the browser of the reference pictures is the contract. Measured in
//  Chrome 155 (wave 58, lane L28: 8000 random colours and the 180 nearest each
//  limit, no exception):
//
//   - a normal colour: the dark edge is `darker` and the light edge `lighter` —
//     a `#008000` groove is (0,44,0) and (0,212,0). The light edge used to stay
//     the declared colour, which is what older versions of the browser did;
//   - a colour lighter than rgb(235,235,235) cannot get lighter: its light edge
//     is itself;
//   - a colour as dark as rgb(32,32,32) or darker cannot get darker: its dark
//     edge is `lighter` and its light edge is that, lightened again. Black gives
//     (84,84,84) and (168,168,168).
//
//  "Lighter" and "darker" compare WCAG relative luminance. Pinned with one table
//  on both natives (BordersTests.testBorderShadesOfChrome /
//  BorderShadeBlinkGateTest); twin of Compose `BlinkBorderShade.kt`.
//

import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

enum BlinkBorderShade {

    /// The colour of one edge of `base`: the light one when `light`, else the
    /// dark one. A colour without RGB components is returned as it is.
    static func shade(_ base: Color, light: Bool) -> Color {
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        guard UIColor(base).getRed(&r, green: &g, blue: &b, alpha: &a) else { return base }
        // Compose packs every channel to 8 bits; a colour next to a limit must
        // not differ between the two natives.
        let c = Channels(r: pack8(r), g: pack8(g), b: pack8(b))
        let luminance = relativeLuminance(Double(c.r), Double(c.g), Double(c.b))
        if luminance <= darkLimit {
            let once = lighter(c)
            return (light ? lighter(once) : once).color(alpha: a)
        }
        if !light { return scaled(c, darkMultiplier(c.largest)).color(alpha: a) }
        return luminance > lightLimit ? base : lighter(c).color(alpha: a)
    }

    private struct Channels {
        let r: CGFloat, g: CGFloat, b: CGFloat
        var largest: CGFloat { max(r, max(g, b)) }
        func color(alpha: CGFloat) -> Color { Color(red: r, green: g, blue: b, opacity: alpha) }
    }

    /// Every channel times (v + 0.33) / v, v being the largest one and the
    /// result at most 1. Black has no hue to scale: a fixed grey.
    private static func lighter(_ c: Channels) -> Channels {
        let v = c.largest
        if v <= 0 {
            let grey: CGFloat = 84.0 / 255.0
            return Channels(r: grey, g: grey, b: grey)
        }
        return scaled(c, min(1, v + 0.33) / v)
    }

    private static func scaled(_ c: Channels, _ m: CGFloat) -> Channels {
        Channels(r: c.r * m, g: c.g * m, b: c.b * m)
    }

    /// The factor of the dark shade, (v − 0.33) / v and at least 0, for a colour
    /// whose largest channel is `v`.
    static func darkMultiplier(_ v: CGFloat) -> CGFloat {
        v <= 0 ? 0 : max(0, (v - 0.33) / v)
    }

    /// A channel as Compose stores it: round(c · 255) / 255.
    static func pack8(_ c: CGFloat) -> CGFloat {
        (c * 255).rounded() / 255
    }

    /// WCAG relative luminance, with the sRGB knee at 0.04045 as the browser has it.
    static func relativeLuminance(_ r: Double, _ g: Double, _ b: Double) -> Double {
        func linearize(_ c: Double) -> Double {
            c <= 0.04045 ? c / 12.92 : pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)
    }

    private static let darkLimit = greyLuminance(32)
    private static let lightLimit = greyLuminance(235)

    private static func greyLuminance(_ level: Double) -> Double {
        let v = level / 255
        return relativeLuminance(v, v, v)
    }
}
