//
//  TypedStopColor.swift
//  StyleEngine/background — wave 56, lane L8 U6.
//
//  The authored components of a `lab()` / `lch()` / `oklab()` / `oklch()`
//  gradient stop. Every colour also travels as sRGB clipped to 0…1, and that
//  is what the ramp used to start from. For a colour outside sRGB the clip
//  already changed hue and chroma: `lch(50% 100% 0deg)` became a pink of
//  chroma 76 at 8deg, so the whole band came out washed out (WPT css-images
//  gradient-decreasing-hue-lch / gradient-increasing-hue-lch). css-color-4 §13
//  interpolates the colour the author wrote and only the painted result is
//  fitted to the screen, so the ramp needs these components, and clips its
//  output.
//
//  Byte-parallel twin of Compose `color/TypedStopColor.kt`; the web runtime
//  does the same by re-emitting the authored function (`typedLabOriginalCss`).
//

import Foundation

struct TypedStopColor: Equatable {
    /// The authored space: `.lab`, `.lch`, `.oklab` or `.oklch`.
    let space: GradientInterpolation.Space
    /// (l, a, b) or (l, c, h) — the order GradientColorMath uses.
    let c0: Double, c1: Double, c2: Double

    /// These components expressed in the ramp's space, NOT clipped, or nil when
    /// the ramp must keep reading the clipped sRGB value.
    func inRampSpace(_ ramp: GradientInterpolation.Space) -> GradientColorMath.Triple? {
        // Same space: the author's own numbers. No round trip, so two equal hues
        // stay equal and cannot turn into 0 against 359.99 under
        // `increasing` / `decreasing`.
        if ramp == space { return (c0, c1, c2) }
        switch ramp {
        // No clause: the historical ramp, left exactly as it was.
        case .legacy: return nil
        // hsl/hwb are defined on the sRGB cube; outside it they give negative
        // saturations that browsers normalise in their own way. No corpus test
        // has one, so nothing is claimed.
        case .hsl, .hwb: return nil
        // Every other space is reached through sRGB components that may leave 0…1.
        default:
            return GradientColorMath.fromSrgb(
                GradientColorMath.toSrgb((c0, c1, c2), from: space, clipped: false), to: ramp)
        }
    }

    /// Read the wire colour `{srgb:…, original:{type:"lch", l, c, h}}` (lab/oklab
    /// carry a/b). Nil for every other colour, which then keeps the sRGB path.
    static func fromWire(_ color: IRValue?) -> TypedStopColor? {
        guard let o = color?.objectValue?["original"]?.objectValue else { return nil }
        let space: GradientInterpolation.Space
        switch o["type"]?.stringValue {
        case "lab":   space = .lab
        case "lch":   space = .lch
        case "oklab": space = .oklab
        case "oklch": space = .oklch
        default: return nil                                 // rgb, hsl, named, color-mix, …
        }
        let polar = space == .lch || space == .oklch
        // A missing or non-numeric channel is not a usable triple; the caller falls back.
        guard let l = o["l"]?.doubleValue,
              let second = o[polar ? "c" : "a"]?.doubleValue,
              let third = o[polar ? "h" : "b"]?.doubleValue else { return nil }
        // The OK spaces count lightness 0…1. Documents converted before wave 48 carry
        // 0…100 there; those keep the clipped sRGB value (same guard as the web runtime).
        if (space == .oklab || space == .oklch) && l > 1.5 { return nil }
        return TypedStopColor(space: space, c0: l, c1: second, c2: third)
    }
}
