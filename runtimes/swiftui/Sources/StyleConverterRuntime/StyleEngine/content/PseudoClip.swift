//
//  PseudoClip.swift
//  StyleEngine/content — wave 62. `clip-path` of a generated box, the triangle under a
//  tooltip: CSS text (css-shapes-1 §3.1) to the shape the converter writes for an element,
//  which ClipExtractor reads. nil for what is not known here (`url()`, a box name).
//

import Foundation

enum PseudoClip {

    static func shape(_ raw: String, _ em: Double) -> IRValue? {
        if raw.lowercased() == "none" { return .string("none") }
        guard let calls = WrittenTokens.functions(raw), calls.count == 1 else { return nil }
        let inside = calls[0].inside
        var out: [String: IRValue]?
        switch calls[0].name {
        case "polygon": out = polygon(inside.lowercased(), em)
        case "circle", "ellipse": out = round(calls[0].name == "circle" ? ["r"] : ["rx", "ry"], inside.lowercased(), em)
        case "inset": out = inset(inside.lowercased(), em)
        case "path": out = path(inside)
        default: break
        }
        out?["type"] = .string(calls[0].name)
        return out.map { .object($0) }
    }

    private static func polygon(_ text: String, _ em: Double) -> [String: IRValue]? {
        var corners = WrittenTokens.split(text, comma: true)
        // The rule of the inside has no place on the wire of an element either.
        if ["nonzero", "evenodd"].contains(corners.first ?? "") { corners.removeFirst() }
        let points = corners.compactMap { corner -> IRValue? in
            let axes = WrittenTokens.split(corner).compactMap { part in
                WrittenTokens.percent(part).map { IRValue.double($0) } ?? length(part, em)
            }
            return axes.count == 2 && WrittenTokens.split(corner).count == 2 ? .object(["x": axes[0], "y": axes[1]]) : nil
        }
        return points.count == corners.count && !points.isEmpty ? ["points": .array(points)] : nil
    }

    /// `circle(<radius>? [at <position>]?)`, and ellipse() with a radius per axis.
    private static func round(_ names: [String], _ text: String, _ em: Double) -> [String: IRValue]? {
        let parts = WrittenTokens.split(text)
        let at = parts.firstIndex(of: "at") ?? parts.count
        let radii = parts[..<at].compactMap { $0.hasSuffix("-side") ? IRValue.string($0) : length($0, em) }
        guard radii.count == at, radii.isEmpty || radii.count == names.count else { return nil }
        var out = Dictionary(uniqueKeysWithValues: zip(names, radii))
        guard at < parts.count else { return out }
        var place = Array(parts[(at + 1)...])
        if place.count == 1 { place = ["top", "bottom"].contains(place[0]) ? ["center", place[0]] : [place[0], "center"] }
        // Two words may stand in either order (css-values-4 §9).
        if place.count == 2, ["top", "bottom"].contains(place[0]) || ["left", "right"].contains(place[1]) { place.reverse() }
        let words = ["left": "0%", "top": "0%", "center": "50%", "right": "100%", "bottom": "100%"]
        let axes = place.compactMap { length(words[$0] ?? $0, em) }
        guard axes.count == 2, place.count == 2 else { return nil }
        out["pos"] = .object(["x": axes[0], "y": axes[1]])
        return out
    }

    private static func inset(_ text: String, _ em: Double) -> [String: IRValue]? {
        let parts = WrittenTokens.split(text)
        let at = parts.firstIndex(of: "round") ?? parts.count
        guard let four = PseudoValues.four(parts[..<at].joined(separator: " ")) else { return nil }
        var out: [String: IRValue] = [:]
        for (key, side) in zip(["t", "r", "b", "l"], four) { out[key] = length(side, em) }
        guard out.count == 4 else { return nil }
        guard at < parts.count else { return out }
        // One radius; the ones per corner stay out.
        guard parts.count == at + 2, let radius = length(parts[at + 1], em) else { return nil }
        out["round"] = radius
        return out
    }

    /// The drawing stands in quotes, behind a rule and a comma perhaps.
    private static func path(_ inside: String) -> [String: IRValue]? {
        var parts = WrittenTokens.split(inside, comma: true)
        guard let quoted = parts.popLast(), quoted.count > 2, let quote = quoted.first, "\"'".contains(quote) else { return nil }
        var out: [String: IRValue] = ["d": .string(String(quoted.dropFirst().dropLast()))]
        if let rule = parts.first?.lowercased() { out["rule"] = .string(rule) }
        return out
    }

    private static func length(_ word: String, _ em: Double) -> IRValue? {
        PseudoValues.px(word, em).map { .object(["px": .double($0)]) } ?? WrittenTokens.lengthOrShare(word)
    }
}
