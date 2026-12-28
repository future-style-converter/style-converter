//
//  FloatShape.swift
//  StyleEngine/layout — wave 60, round 8.
//
//  `shape-outside` (css-shapes-1 §3): the lines beside a float follow its shape, not its margin box. The shape is kept as
//  one stretch per px of height: from where to where it reaches across the margin box of the float. A line takes the widest
//  stretch of the rows it covers. Boxes and other floats still go by the margin box, and what the shape has outside of it
//  counts for nothing (§3.2). `shape-margin` grows the shape by a distance (§3.4).
//
//  Known: circle(), ellipse(), polygon(), inset() without `round`, and a linear gradient as an image, whose alpha is
//  compared with `shape-image-threshold` (§3.3; FloatShapeImage). Everything else stays with the old layout.
//
//  Twin: layout/FloatShape.kt on Compose, same names.
//

import Foundation

struct FloatShape: Equatable {
    typealias Stretch = ClosedRange<Double>

    /// Per px of height: the stretch across the margin box, or nil.
    let rows: [Stretch?]

    /// The widest stretch between `from` and `to` below the top of the margin box.
    func across(_ from: Double, _ to: Double) -> Stretch? {
        let first = min(rows.count, max(0, Int((from + Self.edge).rounded(.down))))
        let last = min(rows.count, max(first, Int((to - Self.edge).rounded(.up))))
        return Self.hull(rows[first..<last].compactMap { $0 })
    }

    static let edge = 1.0 / 128

    static func hull(_ parts: [Stretch]) -> Stretch? {
        guard let left = parts.map(\.lowerBound).min(), let right = parts.map(\.upperBound).max() else { return nil }
        return left...right
    }

    /// What a float declares, and how far its content box lies inside its margin box (an image covers that, §3.3).
    struct Source: Equatable {
        var text: String
        var margin = 0.0, threshold = 0.0
        var content = FloatFlowEdges()
        var mirrored = false

        func over(width w: Double, height h: Double) -> FloatShape? {
            guard let rows = FloatShape.rows(self, w, h) else { return nil }
            return FloatShape(rows: rows.map { row in
                guard let row else { return nil }
                let turned = mirrored ? (w - row.upperBound)...(w - row.lowerBound) : row
                return min(max(turned.lowerBound, 0), w)...min(max(turned.upperBound, 0), w)
            })
        }
    }

    /// What `float` declares; nil for none and for a shape this file does not read.
    static func source(_ float: IRComponent, insets: FloatFlowEdges, rtl: Bool) -> Source? {
        guard let data = float.properties.last(where: { $0.type == "ShapeOutside" })?.data,
              let text = data["shape"]?.stringValue ?? data["value"]?.stringValue else { return nil }
        var out = Source(text: text, content: insets, mirrored: rtl)
        for property in float.properties {
            if property.type == "ShapeMargin" { out.margin = Double(ValueExtractors.extractPx(property.data) ?? 0) }
            if property.type == "ShapeImageThreshold" { out.threshold = property.data.doubleValue ?? 0 }
        }
        return rows(Source(text: text), 100, 100) == nil ? nil : out
    }

    private static func rows(_ source: Source, _ w: Double, _ h: Double) -> [Stretch?]? {
        guard let open = source.text.firstIndex(of: "("), source.text.hasSuffix(")") else { return nil }
        let name = source.text[..<open].trimmingCharacters(in: .whitespaces).lowercased()
        let inside = String(source.text[source.text.index(after: open)...].dropLast()).trimmingCharacters(in: .whitespaces)
        let count = min(10_000, max(0, Int((h - edge).rounded(.up))))
        let margin = source.margin
        switch name {
        case "circle", "ellipse":
            guard let o = oval(name, inside, w, h) else { return nil }
            let a = o.rx + margin, b = o.ry + margin
            return (0..<count).map { i in
                let dy = max(0, Double(i) - o.cy, o.cy - Double(i + 1))
                guard b > 0, dy < b else { return nil }
                let half = a * (1 - dy * dy / (b * b)).squareRoot()
                return (o.cx - half)...(o.cx + half)
            }
        case "inset":
            let part = words(inside)
            guard (1...4).contains(part.count), part.allSatisfy({ length($0, 1) != nil }) else { return nil }
            func side(_ i: Int, _ of: Double) -> Double { length(part[i < part.count ? i : (i == 3 ? min(1, part.count - 1) : 0)], of) ?? 0 }
            let top = side(0, h) - margin, end = h - side(2, h) + margin
            let left = side(3, w) - margin, right = w - side(1, w) + margin
            guard left <= right else { return Array(repeating: nil, count: count) }
            return (0..<count).map { Double($0 + 1) > top + edge && Double($0) < end - edge ? left...right : nil }
        case "polygon":
            guard let points = polygon(inside, w, h) else { return nil }
            return grown({ outline(points, row: $0) }, margin, count)
        case "linear-gradient":
            let box = source.content
            guard let read = FloatShapeImage.rows(inside, w - box.across, h - box.down, threshold: source.threshold) else { return nil }
            return grown({ i in
                let at = Int((Double(i) - box.top).rounded())
                guard read.indices.contains(at), let row = read[at] else { return nil }
                return (row.lowerBound + box.left)...(row.upperBound + box.left)
            }, margin, count)
        default: return nil
        }
    }

    static func words(_ text: String) -> [String] { text.split(whereSeparator: \.isWhitespace).map(String.init) }

    static func length(_ word: String, _ of: Double) -> Double? {
        if word.hasSuffix("%") { return Double(word.dropLast()).map { $0 / 100 * of } }
        if word.hasSuffix("px") { return Double(word.dropLast(2)) }
        return Double(word).flatMap { $0 == 0 ? 0 : nil }
    }

    /// `[radius]{0,2} [at x y]?`: the middle and the two radii (css-shapes-1).
    private static func oval(_ name: String, _ inside: String, _ w: Double, _ h: Double) -> (cx: Double, cy: Double, rx: Double, ry: Double)? {
        let all = words(inside)
        let cut = all.firstIndex(of: "at") ?? all.count
        let radii = Array(all[..<cut]), at = cut < all.count ? Array(all[(cut + 1)...]) : ["50%", "50%"]
        func place(_ word: String, _ of: Double) -> Double? {
            ["left": 0, "top": 0, "right": of, "bottom": of, "center": of / 2][word] ?? length(word, of)
        }
        guard at.count == 2, radii.count <= 2, let cx = place(at[0], w), let cy = place(at[1], h) else { return nil }
        func radius(_ i: Int, _ of: Double, _ sides: [Double]) -> Double? {
            guard i < radii.count, radii[i] != "closest-side" else { return sides.min() }
            return radii[i] == "farthest-side" ? sides.max() : length(radii[i], of)
        }
        let x = [abs(cx), abs(w - cx)], y = [abs(cy), abs(h - cy)]
        if name == "circle" {
            guard let r = radius(0, (w * w + h * h).squareRoot() / 2.0.squareRoot(), x + y) else { return nil }
            return (cx, cy, r, r)
        }
        guard let rx = radius(0, w, x), let ry = radius(1, h, y) else { return nil }
        return (cx, cy, rx, ry)
    }

    private static func polygon(_ inside: String, _ w: Double, _ h: Double) -> [CGPoint]? {
        var out: [CGPoint] = []
        for part in inside.components(separatedBy: ",").map(words) where part != ["nonzero"] && part != ["evenodd"] {
            guard part.count == 2, let x = length(part[0], w), let y = length(part[1], h) else { return nil }
            out.append(CGPoint(x: x, y: y))
        }
        return out.count > 2 ? out : nil
    }

    /// How far the edges of the polygon reach in the px row `row`.
    private static func outline(_ points: [CGPoint], row: Int) -> Stretch? {
        let top = Double(row), end = top + 1
        var xs: [Double] = []
        for (i, a) in points.enumerated() {
            let b = points[(i + 1) % points.count]
            let x0 = Double(a.x), y0 = Double(a.y), x1 = Double(b.x), y1 = Double(b.y)
            if y0 == y1 {
                if y0 > top, y0 < end { xs += [x0, x1] }
                continue
            }
            let from = max(top, min(y0, y1)), to = min(end, max(y0, y1))
            guard from < to else { continue }
            xs += [x0 + (from - y0) / (y1 - y0) * (x1 - x0), x0 + (to - y0) / (y1 - y0) * (x1 - x0)]
        }
        return hull(xs.map { $0...$0 })
    }

    /// Every row of `read` pushed out by `margin` in all directions.
    private static func grown(_ read: (Int) -> Stretch?, _ margin: Double, _ count: Int) -> [Stretch?] {
        guard margin > 0 else { return (0..<count).map(read) }
        let reach = Int(margin.rounded(.up))
        let known = (-reach..<(count + reach)).map(read)
        return (0..<count).map { i in
            hull((-reach...reach).compactMap { d in
                let away = Double(max(0, abs(d) - 1))
                guard away < margin, i + d + reach < known.count, let row = known[i + d + reach] else { return nil }
                let more = (margin * margin - away * away).squareRoot()
                return (row.lowerBound - more)...(row.upperBound + more)
            })
        }
    }
}
