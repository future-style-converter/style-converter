//
//  FloatShapeImage.swift
//  StyleEngine/layout — wave 60, round 8.
//
//  The shape a linear gradient gives a float (css-shapes-1 §3.3): the pixels whose alpha is above the threshold. The value
//  reaches the phone as written, so its angle (css-images-3 §3.1) and the alphas and places of its stops are read here.
//
//  Twin: the image half of layout/FloatShape.kt on Compose.
//

import Foundation

enum FloatShapeImage {

    private struct Stop { var alpha: Double, at: Double }

    static func rows(_ inside: String, _ w: Double, _ h: Double, threshold: Double) -> [FloatShape.Stretch?]? {
        guard w > 0, h > 0 else { return nil }
        let parts = split(inside)
        let turn = angle(parts[0], w, h)
        guard let stops = stops(turn == nil ? parts : Array(parts.dropFirst())) else { return nil }
        let a = (turn ?? 180) * .pi / 180
        let length = abs(w * sin(a)) + abs(h * cos(a))
        return (0..<Int(h.rounded())).map { row in
            let down = (Double(row) + 0.5 - h / 2) * cos(a)
            let hit = (0..<Int(w.rounded())).filter { col in
                let along = (Double(col) + 0.5 - w / 2) * sin(a) - down
                return alpha(stops, along / length + 0.5) > threshold
            }
            guard let first = hit.first, let last = hit.last else { return nil }
            return Double(first)...Double(last + 1)
        }
    }

    private static func angle(_ first: String, _ w: Double, _ h: Double) -> Double? {
        if first.hasSuffix("deg") { return Double(first.dropLast(3)) }
        let words = Set(FloatShape.words(first))
        guard words.contains("to") else { return nil }
        // Towards a corner the 50% line goes through the two others.
        let corner = atan2(h, w) * 180 / .pi
        switch words.subtracting(["to"]) {
        case ["top"]: return 0
        case ["right"]: return 90
        case ["bottom"]: return 180
        case ["left"]: return 270
        case ["top", "right"]: return corner
        case ["bottom", "right"]: return 180 - corner
        case ["bottom", "left"]: return 180 + corner
        case ["top", "left"]: return 360 - corner
        default: return nil
        }
    }

    private static func split(_ text: String) -> [String] {
        var out = [""], depth = 0
        for c in text {
            if c == "(" { depth += 1 } else if c == ")" { depth -= 1 }
            if c == ",", depth == 0 { out.append("") } else { out[out.count - 1].append(c) }
        }
        return out.map { $0.trimmingCharacters(in: .whitespaces) }
    }

    /// Places in per cent, or shared out evenly between their neighbours (css-images-3 §3.4.3).
    private static func stops(_ parts: [String]) -> [Stop]? {
        guard parts.count > 1 else { return nil }
        var alphas: [Double] = [], places: [Double?] = []
        for part in parts {
            // The place is the last word outside of the brackets.
            let closing = part.lastIndex(of: ")").map { part.index(after: $0) } ?? part.startIndex
            let tail = FloatShape.words(String(part[closing...]))
            let last = tail.last.flatMap { FloatShape.length($0, 1) }
            if tail.last?.hasSuffix("px") == true { return nil }
            let color = last == nil ? part : String(part.dropLast(tail.last?.count ?? 0)).trimmingCharacters(in: .whitespaces)
            guard let alpha = opacity(color) else { return nil }
            alphas.append(alpha)
            places.append(last)
        }
        places[0] = places[0] ?? 0
        places[places.count - 1] = places[places.count - 1] ?? 1
        for i in places.indices where places[i] == nil {
            guard let next = places[i...].firstIndex(where: { $0 != nil }), let to = places[next], let from = places[i - 1] else { return nil }
            places[i] = from + (to - from) / Double(next - i + 1)
        }
        var least = -Double.infinity
        return zip(alphas, places).map { alpha, at in
            least = max(least, at ?? least)
            return Stop(alpha: alpha, at: least)
        }
    }

    private static func opacity(_ color: String) -> Double? {
        if color == "transparent" { return 0 }
        if color.hasPrefix("#") {
            if color.count == 5 { return Int(color.suffix(1), radix: 16).map { Double($0) / 15 } }
            return color.count == 9 ? Int(color.suffix(2), radix: 16).map { Double($0) / 255 } : 1
        }
        if let open = color.firstIndex(of: "(") {
            let inner = String(color[color.index(after: open)...].dropLast())
            let slash = inner.components(separatedBy: "/"), commas = inner.components(separatedBy: ",")
            guard slash.count == 2 || commas.count == 4 else { return 1 }
            let word = ((slash.count == 2 ? slash : commas).last ?? "").trimmingCharacters(in: .whitespaces)
            return FloatShape.length(word, 1) ?? Double(word)
        }
        return !color.isEmpty && color.allSatisfy(\.isLetter) ? 1 : nil
    }

    private static func alpha(_ stops: [Stop], _ at: Double) -> Double {
        guard let i = stops.lastIndex(where: { $0.at <= at }) else { return stops[0].alpha }
        guard i + 1 < stops.count else { return stops[i].alpha }
        let a = stops[i], b = stops[i + 1]
        return a.alpha + (b.alpha - a.alpha) * (at - a.at) / (b.at - a.at)
    }
}
