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
}
