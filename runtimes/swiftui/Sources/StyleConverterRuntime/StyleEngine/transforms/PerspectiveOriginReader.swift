//
//  PerspectiveOriginReader.swift
//  StyleEngine/transforms — wave 58, lane L32 (U2).
//
//  `perspective-origin` as the converter really writes it.
//
//  PerspectiveOriginProperty.kt has its own value type, not transform-origin's:
//    keyword     → {"type":"left"} (also right, top, bottom, center)
//    percentage  → {"type":"percentage","value":25.0}
//    length      → {"type":"length","px":20.0}
//  and stores the two tokens by POSITION (`top left` is x:top, y:left). The
//  old reader knew {"type":"keyword"} and the key "percentage" only and threw
//  the px away, so every origin was the centre. css-transforms-2 §8.1: the
//  grammar is <position>, a keyword names its own axis.
//  Twin: PerspectiveOriginReader.kt.
//

import CoreGraphics

enum PerspectiveOriginReader {

    /// The origin per axis: a fraction of the box, or a length in px that wins over it.
    struct Origin: Equatable {
        var xFraction: CGFloat = 0.5
        var yFraction: CGFloat = 0.5
        var xPx: CGFloat? = nil
        var yPx: CGFloat? = nil
    }

    enum Axis { case horizontal, vertical, either }

    /// One token: its axis, and a fraction or a length. `keyword` false for a number.
    struct Slot {
        let axis: Axis
        let fraction: CGFloat?
        let px: CGFloat?
        let keyword: Bool
    }

    private static let center = Slot(axis: .either, fraction: 0.5, px: nil, keyword: true)

    private static func keyword(_ text: String?) -> Slot? {
        switch text?.lowercased() {
        case "left":   return Slot(axis: .horizontal, fraction: 0, px: nil, keyword: true)
        case "right":  return Slot(axis: .horizontal, fraction: 1, px: nil, keyword: true)
        case "top":    return Slot(axis: .vertical, fraction: 0, px: nil, keyword: true)
        case "bottom": return Slot(axis: .vertical, fraction: 1, px: nil, keyword: true)
        case "center": return center
        default:       return nil
        }
    }

    /// One wire token, or nil when its shape is not known (logged by `read`).
    static func slot(_ v: IRValue?) -> Slot? {
        guard let v = v else { return nil }
        guard case .object(let o) = v else { return keyword(v.stringValue) }
        let type = o["type"]?.stringValue?.lowercased()
        switch type {
        case "keyword":
            // The older transform-origin shape, in case a stream carries it.
            return keyword(o["value"]?.stringValue)
        case "percentage":
            guard let p = o["value"]?.doubleValue ?? o["percentage"]?.doubleValue else { return nil }
            return Slot(axis: .either, fraction: CGFloat(p / 100), px: nil, keyword: false)
        case "length":
            var px = o["px"]?.doubleValue
            if px == nil, case .object(let inner)? = o["length"] { px = inner["px"]?.doubleValue }
            guard let len = px else { return nil }
            return Slot(axis: .either, fraction: nil, px: CGFloat(len), keyword: false)
        default:
            return keyword(type)
        }
    }

    /// The used origin of a `PerspectiveOrigin` payload; the initial value for none.
    static func read(_ data: IRValue) -> Origin {
        guard case .object(let o) = data else { unread(); return Origin() }
        let first = known(o["x"])
        let second = known(o["y"])
        let swapped = first.axis == .vertical || second.axis == .horizontal
        if !swapped { return origin(first, second) }
        // Only two KEYWORDS may stand in the other order; `top 10px` is not in
        // the grammar and the declaration is dropped (initial value).
        if !first.keyword || !second.keyword { return Origin() }
        // A keyword that moved to its own axis leaves `center` behind unless
        // the partner names that axis (a lone `top` is `center top`).
        let h = second.axis == .horizontal ? second : (first.axis == .vertical ? center : first)
        let v = first.axis == .vertical ? first : (second.axis == .horizontal ? center : second)
        return origin(h, v)
    }

    /// A slot, or the centre (and a log line) for a shape this reader does not know.
    private static func known(_ v: IRValue?) -> Slot {
        if let s = slot(v) { return s }
        if v != nil { unread() }
        return center
    }

    private static func origin(_ h: Slot, _ v: Slot) -> Origin {
        Origin(xFraction: h.fraction ?? 0.5, yFraction: v.fraction ?? 0.5, xPx: h.px, yPx: v.px)
    }

    private static func unread() {
        _ = PropertyTracker.logOnce(
            key: "PerspectiveOrigin[unread-value]",
            message: "perspective-origin: a component was not read — drawn about the centre on that axis")
    }
}
