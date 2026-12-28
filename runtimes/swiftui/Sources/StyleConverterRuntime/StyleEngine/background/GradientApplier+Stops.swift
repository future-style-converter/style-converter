//
//  GradientApplier+Stops.swift
//  StyleEngine/background — stop resolution, split out of
//  GradientApplier.swift in wave 46 (lane Y2) when the css-images-4
//  §3.4.3 pipeline (GradientStopResolver + GradientRamp) joined the
//  wave-5 sRGB subdivision. Same type, same internal API — XCTest and
//  the mask/tile painters keep calling `GradientApplier.toGradient`,
//  `srgbSubdivided` and `RGBAStop` unchanged. Retro P2b (A6#10) deleted
//  the `resolveStops` wrapper: every caller now goes straight to
//  `GradientStopResolver.fixup` (css-images-3 §3.4.3 / css-images-4 §3.5.3), which is what the
//  one-line wrapper forwarded to.
//

import SwiftUI

extension GradientApplier {

    // ── Stop resolution (sRGB space, wave 5) ──────────────────────────

    /// One resolved stop: concrete sRGB components + 0…1 location.
    /// Internal (not private) so XCTest can pin the interpolation.
    struct RGBAStop: Equatable {
        var r: Double, g: Double, b: Double, a: Double
        var loc: Double
        /// Set only on ramps that hold a lab-family stop: the same colour in
        /// the ramp's own interpolation space, before any clipping. When
        /// present the ramp maths reads it instead of converting the clipped
        /// r/g/b (see TypedStopColor).
        var comps: Components? = nil

        /// Three components in the ramp space (a tuple is not Equatable).
        struct Components: Equatable {
            var c0: Double, c1: Double, c2: Double
            init(_ t: GradientColorMath.Triple) { c0 = t.0; c1 = t.1; c2 = t.2 }
        }
    }

    /// Subdivide each adjacent stop pair with sRGB-lerped micro-stops so
    /// SwiftUI's internal (perceptual) interpolation is constrained to
    /// segments too small to drift off the CSS sRGB ramp (header note 1).
    static func srgbSubdivided(_ stops: [RGBAStop],
                               segments: Int = 12) -> [RGBAStop] {
        // 0/1 stops have nothing to interpolate.
        guard stops.count >= 2 else { return stops }
        var out: [RGBAStop] = [stops[0]]
        for i in 1..<stops.count {
            let s0 = stops[i - 1], s1 = stops[i]
            // Straight sRGB component lerp — the legacy CSS behaviour.
            for k in 1...segments {
                let t = Double(k) / Double(segments)
                out.append(RGBAStop(r: s0.r + (s1.r - s0.r) * t,
                                    g: s0.g + (s1.g - s0.g) * t,
                                    b: s0.b + (s1.b - s0.b) * t,
                                    a: s0.a + (s1.a - s0.a) * t,
                                    loc: s0.loc + (s1.loc - s0.loc) * t))
            }
        }
        return out
    }

    // Convert the CSS stop list to a SwiftUI Gradient on the sRGB ramp.
    // Internal (not private): BackgroundGradientTileView reuses it so the
    // Canvas tile path shades the EXACT same subdivided ramp as the
    // full-box view path — any divergence would show as a colour seam
    // between the default and geometry-routed renderings of one fixture.
    static func toGradient(_ stops: [BackgroundImageStop],
                           lengthPx: Double? = nil,
                           repeating: Bool = false) -> Gradient {
        let fine = resolvedRamp(stops, lengthPx: lengthPx, repeating: repeating)
        return Gradient(stops: fine.map {
            // `Color(red:green:blue:opacity:)` is sRGB by default —
            // matching the resolved component space.
            Gradient.Stop(color: Color(red: $0.r, green: $0.g, blue: $0.b,
                                       opacity: $0.a),
                          location: CGFloat($0.loc))
        })
    }

    /// The fill of letters under `background-clip: text` (css-backgrounds-4 §2.2). Along the sides exact, else the nearest side.
    static func textFill(angle: Double, stops: [BackgroundImageStop]) -> LinearGradient {
        let quarter = Int((angle / 90).rounded()) % 4
        let ends: [(UnitPoint, UnitPoint)] = [(.bottom, .top), (.leading, .trailing), (.top, .bottom), (.trailing, .leading)]
        let end = ends[(quarter + 4) % 4]
        return LinearGradient(gradient: toGradient(stops), startPoint: end.0, endPoint: end.1)
    }

    /// The full stop pipeline (wave 46): §3.4.3 fixup → repeating
    /// expansion → unit clip → subdivision. Clause-less gradients
    /// subdivide on the historical sRGB lerp (`srgbSubdivided`, 12
    /// segments) so every pre-wave capture is byte-identical — measured,
    /// not asserted: skeptic S4 (wave 46) re-rendered the 103 committed
    /// dark-stage fixtures through this path and got 103/103 identical.
    /// Authored `interp` clauses take GradientRamp's css-color-4 §13 path.
    /// Internal so XCTest pins the composition without a View.
    static func resolvedRamp(_ stops: [BackgroundImageStop],
                             lengthPx: Double?, repeating: Bool) -> [RGBAStop] {
        // Gradient-level attribute stamped on every stop (see config).
        let interp = stops.first?.interp ?? .legacy
        var ramp = GradientStopResolver.fixup(stops, lengthPx: lengthPx, space: interp.space)
        if repeating { ramp = GradientStopResolver.expandRepeating(ramp) }
        ramp = GradientStopResolver.clipToUnit(ramp, interp: interp)
        if interp.space == .legacy {
            // 12 segments unless a repeating lattice would push the stop
            // count past ~600 — then fewer per pair (same cap GradientRamp
            // applies), never more.
            let perPair = max(1, min(12, 600 / max(1, ramp.count - 1)))
            return srgbSubdivided(ramp, segments: perPair)
        }
        return GradientRamp.subdivided(ramp, interp: interp)
    }

    /// css-images-3 §3.1.1 gradient-line LENGTH in px — the quantity a
    /// <length> stop position divides by. Same formula linearEndpoints
    /// uses for its endpoints (|w·sinθ| + |h·cosθ|).
    static func lineLengthPx(angleDeg: Double, size: CGSize) -> Double {
        let rad = angleDeg * .pi / 180
        return abs(Double(size.width) * sin(rad)) + abs(Double(size.height) * cos(rad))
    }
}
