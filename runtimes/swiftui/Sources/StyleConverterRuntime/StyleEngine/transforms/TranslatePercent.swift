//
//  TranslatePercent.swift
//  StyleEngine/transforms — wave 56 (lane L10, U2).
//
//  Percentages inside a `transform: translate…()` list. css-transforms-1 §8:
//  they refer to the size of the element's own reference box. The converter
//  ships them as `{"original":{"v":100,"u":"PERCENT"}}` with no `px`, which
//  the list reader took for 0 — `translateX(100%)` on the labels of
//  css-images/gradient/gradient-powerless-hue-* left them lying on top of
//  the box they belong beside. (The `translate` LONGHAND has always carried
//  its fraction; only the function list dropped it.)
//  Held back under a `backdrop-filter` until wave 59, when the backdrop
//  learned where the page ends (BackdropSampleGeometry.sample, `frame`).
//

import CoreGraphics

enum TranslatePercent {

    /// The percentage of one translate component as a fraction, else 0.
    static func fraction(_ value: IRValue?) -> CGFloat {
        if let share = share(value) { return share.fraction }
        guard case .relative(let v, let unit, _) = extractLength(value) else { return 0 }
        guard unit == .percent else {
            // em/vw/… need a basis the extractor does not have; lenPx already
            // took the pre-computed `px` when the converter provided one.
            PropertyTracker.logOnce(
                key: "Transform[translate-unit-\(unit.rawValue)]",
                message: "transform: translate() in \(unit.rawValue) — only "
                    + "px and % are resolved here")
            return 0
        }
        return CGFloat(v / 100)
    }

    /// Wave 61: `calc(100% - 1em)` moves by a part of the box and by pixels; nil for every other component.
    static func share(_ value: IRValue?) -> (fraction: CGFloat, px: CGFloat)? {
        guard let text = value?["expr"]?.stringValue,
              let share = PercentInsetResolve.split(text, .init(unknownUnits: ["em", "vw", "vh", "vmin", "vmax"])),
              let percent = PercentInsetResolve.percentOf(share), let px = PercentInsetResolve.offsetOf(share) else { return nil }
        return (percent / 100, px)
    }

    /// The axes of a `shift`: points or shares of the own box, alone, summed or compared.
    struct Texts: Equatable {
        let x: String
        let y: String
        func moved(in size: CGSize) -> CGSize {
            CGSize(width: LengthShare.px(x, of: size.width) ?? 0, height: LengthShare.px(y, of: size.height) ?? 0)
        }
    }

    /// Wave 61: a translation with an axis that is no sum of a share and pixels, `clamp(2ch, 50%, 6ch)`.
    /// Nil when both axes are such sums, which `.translate` holds.
    static func shift(_ x: IRValue?, _ y: IRValue?, z: CGFloat = 0) -> TransformFn? {
        guard isCompared(x) || isCompared(y) else { return nil }
        return .shift(x: text(x), y: text(y), z: z)
    }

    private static func isCompared(_ value: IRValue?) -> Bool {
        guard let expr = value?["expr"], let text = LengthShare.readable(expr) else { return false }
        return text.contains("%") && share(value) == nil
    }

    private static func text(_ value: IRValue?) -> String {
        if isCompared(value), let text = value?["expr"]?.stringValue { return text }
        return "calc(\(Double(fraction(value)) * 100)% + \(Double(pixels(value)))px)"
    }

    /// The pixels of one translate component.
    static func pixels(_ value: IRValue?) -> CGFloat { share(value)?.px ?? CGFloat(TransformsExtractor.extractLengthPx(value) ?? 0) }
}
