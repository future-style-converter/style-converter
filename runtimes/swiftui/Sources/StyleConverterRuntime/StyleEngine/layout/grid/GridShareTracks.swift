//
//  GridShareTracks.swift
//  StyleEngine/layout/grid — wave 61 (repair R2: a share and a length together).
//
//  `grid-template-columns: calc(50% - 0.25em) minmax(calc(10% + 8px), 1fr)`: the
//  percentage counts from the grid's own size (css-grid-1 §7.2.1), which the layout
//  knows. Until then the track keeps its text; without a definite size it is `auto`.
//
//  Twin: GridTrack.Bound.Share in GridTrackForms.kt on Compose.
//

import CoreGraphics

extension GridTrack.Kind {

    /// This track where the grid's inner size is `room`; nil when that size hangs on the content.
    func resolved(in room: CGFloat?) -> GridTrack.Kind {
        guard case .share(let low, let high) = self else { return self }
        guard let room else { return .automatic }
        // Math below zero counts as zero (css-values-4 §10.12).
        func points(_ text: String?) -> CGFloat? { text.flatMap { LengthShare.px($0, of: room) }.map { max(0, $0) } }
        if let low, low == high { return points(low).map { .fixed(px: $0) } ?? .automatic }
        if let fr = GridTrackMath.weight(high) { return .floored(min: points(low) ?? 0, weight: fr) }
        return .minmax(min: points(low), max: points(high))
    }
}

enum GridShareTracks {

    /// A bound that waits for the grid's size: `{"expr":…}`, or a percentage (a bare number).
    static func bound(_ value: IRValue?) -> String? {
        if let percent = value?.doubleValue { return "\(percent)%" }
        guard let expr = value?.objectValue?["expr"] else { return nil }
        return LengthShare.readable(expr)
    }

    /// `minmax()` with such a bound; the other one is a length, a word or `fr`.
    static func minmax(_ bounds: [String: IRValue]) -> GridTrack? {
        func text(_ key: String) -> String? {
            bound(bounds[key]) ?? bounds[key]?["px"]?.doubleValue.map { "\($0)px" }
                ?? bounds[key]?["fr"]?.doubleValue.map { "\($0)fr" }
        }
        guard bound(bounds["min"]) != nil || bound(bounds["max"]) != nil else { return nil }
        return GridTrack(kind: .share(min: text("min"), max: text("max")))
    }

    /// `repeat(auto-fit, calc(25% - 8px))`, `repeat(auto-fill, minmax(calc(20% + 1em), 1fr))`.
    static func repeated(_ expr: String) -> GridTrack? {
        guard let call = WrittenTokens.functions(expr)?.first, call.name == "repeat" else { return nil }
        let parts = WrittenTokens.split(call.inside, comma: true)
        guard parts.count == 2, parts[0].hasPrefix("auto-fi"), WrittenTokens.split(parts[1]).count == 1 else { return nil }
        var low = parts[1], high: String? = parts[1]
        if low.hasPrefix("minmax("), let inner = WrittenTokens.functions(low)?.first {
            let sides = WrittenTokens.split(inner.inside, comma: true)
            guard sides.count == 2 else { return nil }
            low = sides[0]
            high = LengthShare.readable(.string(sides[1]))
        }
        guard low.contains("%"), LengthShare.readable(.string(low)) != nil else { return nil }
        return GridTrack(kind: .share(min: low, max: high), collapses: parts[0] == "auto-fit", repeats: true)
    }
}
