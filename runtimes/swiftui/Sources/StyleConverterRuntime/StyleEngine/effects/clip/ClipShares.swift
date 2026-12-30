//
//  ClipShares.swift
//  StyleEngine/effects/clip — wave 61 (repair R2: a share and a length together).
//
//  `inset(calc(10% + 2px))`, `circle(min(50%, 2em) at calc(50% - 8px) 50%)`: every
//  length of a shape may be a share and a length together (css-shapes-1 §3.1), and its
//  points are known with the reference box, when the path is made. The wire of such a
//  shape is kept, each of its lengths gets the points of this box, and the readers of the
//  plain px shapes take over.
//
//  Percentages of xywh() and rect() wait here as well: those two shapes hold points only.
//
//  Twin: effects/clip/ClipShares.kt on Compose.
//

import SwiftUI

enum ClipShares {

    typealias Wire = [String: IRValue]

    /// Does `shape` hold a length the px readers cannot take before the box is known?
    static func waits(_ shape: Wire) -> Bool {
        if any(.object(shape), { $0["expr"] != nil }) { return true }
        guard ["xywh", "rect"].contains(shape["type"]?.stringValue ?? "") else { return false }
        return any(.object(shape)) { ClipExtractor.percentFraction(.object($0)) != nil }
    }

    /// False when a length of `shape` can never be read (`calc(1px * 1px)`): the shape is then no value.
    static func readable(_ shape: Wire) -> Bool {
        !any(.object(shape)) { $0["expr"] != nil && LengthShare.readable(.object($0)) == nil }
    }

    /// `shape` with the points of a reference box of this size.
    static func settled(_ shape: Wire, in box: CGSize) -> Wire {
        let (width, height) = (box.width, box.height)
        let circle = shape["type"]?.stringValue == "circle"
        let diagonal = hypot(width, height) / CGFloat(2).squareRoot()      // css-shapes-1 §3.1
        var out = shape
        for (key, value) in shape {
            switch key {
            case "t", "b", "y": out[key] = px(value, height)
            case "l", "x": out[key] = px(value, width)
            // A side of inset() and rect(), or the radius of circle().
            case "r": out[key] = circle ? px(value, diagonal, size: true) : px(value, width)
            case "w", "rx": out[key] = px(value, width, size: true)
            case "h", "ry": out[key] = px(value, height, size: true)
            case "pos": out[key] = point(value, box)
            case "points": out[key] = .array((value.arrayValue ?? []).map { point($0, box) })
            case "roundCorners":
                let pair = value.objectValue
                out[key] = corners(pair?["h"], pair?["v"] ?? pair?["h"], box)
            default: break
            }
        }
        // `circle(calc(50% - 4px))` without `at` has its radius beside its type.
        if circle, let own = shape["expr"] {
            out["expr"] = nil
            out["r"] = px(.object(["expr": own]), diagonal, size: true)
        }
        // One radius with a share is no circle in a box that is no square (css-backgrounds-3 §4.1).
        if let round = shape["round"], round.objectValue?["px"] == nil {
            out["round"] = nil
            let four = IRValue.array(Array(repeating: round, count: 4))
            out["roundCorners"] = corners(four, four, box)
        }
        return out
    }

    private static func point(_ value: IRValue, _ box: CGSize) -> IRValue {
        guard var at = value.objectValue else { return value }
        at["x"] = at["x"].map { px($0, box.width) }
        at["y"] = at["y"].map { px($0, box.height) }
        return .object(at)
    }

    private static func corners(_ h: IRValue?, _ v: IRValue?, _ box: CGSize) -> IRValue {
        func axis(_ radii: IRValue?, _ side: CGFloat) -> IRValue {
            .array((radii?.arrayValue ?? []).map { px($0, side, size: true) })
        }
        return .object(["h": axis(h, box.width), "v": axis(v, box.height)])
    }

    /// What is a word, a number or already points stays. A `size` below zero is zero (css-values-4 §10.12).
    private static func px(_ value: IRValue, _ side: CGFloat, size: Bool = false) -> IRValue {
        guard value.objectValue != nil else { return value }
        let text = LengthShare.readable(value).flatMap { LengthShare.px($0, of: side) }
        guard let found = text ?? ClipExtractor.percentFraction(value).map({ $0 * side }) else { return value }
        return .object(["px": .double(Double(size ? max(0, found) : found))])
    }

    private static func any(_ value: IRValue, _ test: (Wire) -> Bool) -> Bool {
        if let object = value.objectValue { return test(object) || object.values.contains { any($0, test) } }
        return value.arrayValue?.contains { any($0, test) } ?? false
    }
}

/// The path of a shape that waits, made anew for every box.
struct ClipSharesShape: PhysicalShape {
    let wire: ClipShares.Wire
    let ref: ClipRef

    func path(in rect: CGRect) -> Path {
        let box = ref.frame(in: rect).rect.size
        var scratch = ClipConfig()
        switch ClipExtractor.shape(of: ClipShares.settled(wire, in: box), into: &scratch) {
        case .inset(let sides, let radius, let share, let corners):
            return InsetShape(sides: sides, cornerRadius: radius, cornerRadiusFraction: share,
                              corners: corners, ref: ref).path(in: rect)
        case .circle(let radius, let kind, let cx, let cy):
            return CircleClip(radius: radius, kind: kind, cx: cx, cy: cy, ref: ref).path(in: rect)
        case .ellipse(let rx, let ry, let rxKind, let ryKind, let cx, let cy):
            return EllipseClip(rx: rx, ry: ry, rxKind: rxKind, ryKind: ryKind, cx: cx, cy: cy, ref: ref).path(in: rect)
        case .polygon(let points):
            return PolygonClip(points: points, ref: ref).path(in: rect)
        case .rect(let t, let r, let b, let l, let radius, let corners):
            return RectClip(top: t, right: r, bottom: b, left: l,
                            cornerRadius: radius, corners: corners, ref: ref).path(in: rect)
        case .xywh(let x, let y, let w, let h, let radius, let corners):
            return XywhClip(x: x, y: y, w: w, h: h, cornerRadius: radius, corners: corners, ref: ref).path(in: rect)
        default:
            return ReferenceBoxClip(ref: ref).path(in: rect)      // no other shape waits
        }
    }
}
