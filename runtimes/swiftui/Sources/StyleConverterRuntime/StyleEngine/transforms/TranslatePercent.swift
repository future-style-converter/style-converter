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
//

import CoreGraphics

enum TranslatePercent {

    /// May this element's list percentages be honoured?
    ///
    /// Not under `backdrop-filter`. A translated plate can reach over the
    /// page edge into the capture canvas's own margin, and the two-pass
    /// backdrop crops against the canvas, not the page: it would blur white
    /// margin into the picture where a browser mirrors the page edge. On
    /// filter-effects/backdrop-filter-image-size-filter-size-mismatch (the
    /// one corpus carrier) that costs 0.9840 → 0.9732 by replay. Until the
    /// backdrop pass knows the page rectangle, such an element keeps the
    /// earlier reading (0) and says so once.
    static func isAllowed(for properties: [IRProperty]) -> Bool {
        !properties.contains { p in
            // `backdrop-filter: none` is an empty list (or a bare keyword).
            guard p.type == "BackdropFilter",
                  case .array(let chain) = p.data else { return false }
            return !chain.isEmpty
        }
    }

    /// The percentage of one translate component as a fraction, else 0.
    static func fraction(_ value: IRValue?, allowed: Bool) -> CGFloat {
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
        guard allowed else {
            PropertyTracker.logOnce(
                key: "Transform[translate-percent-under-backdrop]",
                message: "transform: translate(%) with backdrop-filter — the "
                    + "percentage is not applied (backdrop crop has no page edge)")
            return 0
        }
        return CGFloat(v / 100)
    }
}
