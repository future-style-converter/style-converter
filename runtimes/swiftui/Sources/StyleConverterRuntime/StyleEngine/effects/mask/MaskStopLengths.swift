//
//  MaskStopLengths.swift
//  StyleEngine/effects/mask — wave 61.
//
//  `linear-gradient(to right, #000 calc(100% - 40px), transparent)` fades the last 40px of
//  a row. The stops were read in percent only, and one at a length was spread evenly. The
//  place of such a stop is known where the box is: there the whole list goes through the
//  rules of css-images-4 §3.5.3 (GradientStopResolver) and comes back in shares of the line.
//  A mask whose stops are all percentages does not come here.
//
//  Twin: effects/mask/MaskStopLengths.kt on Compose.
//

import SwiftUI

enum MaskStopLengths {

    /// The gradient `fields` of the wire as a layer that waits for its box; nil when no stop stands at a length.
    static func layer(_ type: String, angleDeg: Double, _ fields: [String: IRValue]) -> MaskLayer? {
        guard let raw = fields["stops"]?.arrayValue,
              raw.contains(where: { $0["positionLength"]?.objectValue != nil }) else { return nil }
        let stops = BackgroundImageExtractor.parseStops(raw).stops
        let repeating = type.hasPrefix("repeating")
        // The stops of a conic gradient are angles.
        if type.contains("conic") { return nil }
        return .atLengths(angleDeg: type.contains("linear") ? angleDeg : nil, shape: fields["shape"]?.stringValue,
                          stops: stops, repeating: repeating)
    }

    /// The same gradient on a box of `size`, all its stops in shares of the line.
    static func placed(angleDeg: Double?, shape: String?, stops: [BackgroundImageStop], repeating: Bool, size: CGSize) -> MaskLayer {
        if let angleDeg {
            let line = GradientApplier.lineLengthPx(angleDeg: angleDeg, size: size)
            return .linearGradient(angleDeg: angleDeg, stops: shares(stops, line, repeating), repeating: false)
        }
        // The radii of MaskApplier's two shapes, along the horizontal ray (css-images-3 §3.2.3).
        let w = Double(size.width), h = Double(size.height)
        let line = shape == "circle" ? (w * w + h * h).squareRoot() / 2 : w / 2 * 2.0.squareRoot()
        return .radialGradient(shape: shape, stops: shares(stops, line, repeating))
    }

    private static func shares(_ stops: [BackgroundImageStop], _ line: Double, _ repeating: Bool) -> [Gradient.Stop] {
        GradientApplier.toGradient(stops, lengthPx: line, repeating: repeating).stops
    }
}
