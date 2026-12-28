//
//  BorderRingPlan.swift
//  StyleEngine/borders/sides
//
//  What a border paints, as rings with mitred corners (css-backgrounds-3 §4.2 and
//  §4.3; wave 58, lane L28).
//
//  The four straight strokes this replaces ran each side through both corners: a
//  green border with 3D shades had no diagonal, a double border drew a cross in
//  each corner, and a rounded border kept square corners. Here a band follows the
//  radii, and two sides that differ meet on the line from the outer corner to the
//  inner corner. Twin of Compose `BorderRingPlan.kt` / `BorderRingPainter.kt`.
//
//  Dashed and dotted sides keep their strokes, and so does a square border the
//  strokes already paint exactly (opaque solid sides of one colour).
//

import SwiftUI

/// One ring (or one side of a ring) of a border: the area between the edge `outer`
/// in from the border edge and the edge `inner` in. `side` nil paints the whole
/// ring. `overStart` / `overEnd`: this piece also covers the corner it shares with
/// the side at its left or top / right or bottom end, which is painted later.
struct RingPiece {
    let color: Color
    let outer: EdgeBands
    let inner: EdgeBands
    let side: BorderRingPlan.Side?
    var overStart = false
    var overEnd = false
}

enum BorderRingPlan {

    /// In paint order.
    enum Side: Int, CaseIterable { case top, right, bottom, left }

    /// One side with its ink resolved; nil when it paints nothing.
    struct Edge: Equatable { let width: CGFloat, style: BorderStyleValue, color: Color }

    /// The sides in the order of `Side`.
    static func edges(_ cfg: AllBordersConfig, ink: Color) -> [Edge?] {
        [cfg.top, cfg.end, cfg.bottom, cfg.start].map { side in
            guard side.hasBorder, let w = side.effectiveWidth, let style = side.style else { return nil }
            return Edge(width: w, style: style, color: side.color ?? ink)
        }
    }

    static func handles(_ cfg: AllBordersConfig, rounded: Bool, ink: Color = .primary) -> Bool {
        let visible = edges(cfg, ink: ink).compactMap { $0 }
        guard let first = visible.first else { return false }
        if visible.contains(where: { $0.style == .dashed || $0.style == .dotted }) { return false }
        if rounded { return true }
        let oneColour = visible.allSatisfy { $0.style == .solid && $0.color == first.color }
        // A whole translucent ring already has its own path; only a partial one overlaps itself.
        return !(oneColour && (visible.count == 1 || cfg.isUniform || opaque(first.color)))
    }

    static func pieces(_ edges: [Edge?], rounded: Bool) -> [RingPiece] {
        let visible = edges.compactMap { $0 }
        guard let first = visible.first else { return [] }
        func at(_ f: (CGFloat) -> CGFloat) -> EdgeBands {
            func px(_ s: Side) -> CGFloat { edges[s.rawValue].map { f($0.width) } ?? 0 }
            return EdgeBands(top: px(.top), right: px(.right), bottom: px(.bottom), left: px(.left))
        }
        // One colour all round: no corner to share, so one fill per band.
        let same = visible.allSatisfy { $0.style == first.style && $0.color == first.color }
        if same, first.style == .solid || first.style == .double {
            let widest = visible.max { $0.width < $1.width } ?? first
            return bands(widest, at: .top, rounded: rounded).map {
                RingPiece(color: $0.color, outer: at($0.from), inner: at($0.to), side: nil)
            }
        }
        var out: [RingPiece] = []
        for side in Side.allCases {
            guard let own = edges[side.rawValue] else { continue }
            let horizontal = side == .top || side == .bottom
            // Painting under a later side hides the seam between two smooth edges. Only
            // where that side covers it completely: same bands, opaque.
            func covers(_ other: Side) -> Bool {
                guard other.rawValue > side.rawValue, let o = edges[other.rawValue] else { return false }
                return o.style == own.style && opaque(o.color)
            }
            let overStart = covers(horizontal ? .left : .top)
            let overEnd = covers(horizontal ? .right : .bottom)
            for band in bands(own, at: side, rounded: rounded) {
                out.append(RingPiece(color: band.color, outer: at(band.from), inner: at(band.to),
                                     side: side, overStart: overStart, overEnd: overEnd))
            }
        }
        return out
    }

    // MARK: - The bands of one side

    /// A band of one side: its edges as a function of the width of ANY side.
    private struct Band {
        let color: Color
        let from: (CGFloat) -> CGFloat
        let to: (CGFloat) -> CGFloat
    }

    private static func bands(_ edge: Edge, at side: Side, rounded: Bool) -> [Band] {
        let none: (CGFloat) -> CGFloat = { _ in 0 }
        let all: (CGFloat) -> CGFloat = { $0 }
        let whole = [Band(color: edge.color, from: none, to: all)]
        let topLeft = side == .top || side == .left
        switch edge.style {
        // Two lines of a third each, in whole pixels (4px: 1+2+1, 5px: 2+1+2, 8px: 3+2+3).
        case .double where edge.width >= 3:
            return [Band(color: edge.color, from: none, to: third),
                    Band(color: edge.color, from: { $0 - third($0) }, to: all)]
        case .groove where edge.width >= 2, .ridge where edge.width >= 2:
            let shades = BorderSideApplier.grooveRidgeBandColours(
                style: edge.style, isTopLeft: topLeft, base: edge.color)
            // The odd pixel, as Chrome 155 places it: in the outer half of a square
            // box's top and left side, in the inner half everywhere else.
            let up = !rounded && topLeft
            let half: (CGFloat) -> CGFloat = { w in
                if w < 2 { return w }
                return (w / 2).rounded(up ? .up : .down)
            }
            return [Band(color: shades.outer, from: none, to: half),
                    Band(color: shades.inner, from: half, to: all)]
        case .inset, .outset:
            // inset is dark at the top and left, outset at the bottom and right.
            let light = topLeft == (edge.style == .outset)
            return [Band(color: BorderSideApplier.shade(edge.color, light: light), from: none, to: all)]
        default:
            return whole
        }
    }

    /// One line of a double side; a side too thin for two lines is one line.
    private static func third(_ w: CGFloat) -> CGFloat { w < 3 ? w : (w / 3).rounded() }

    private static func opaque(_ c: Color) -> Bool { UIColor(c).cgColor.alpha >= 1 }

    // MARK: - Corners

    /// `size` made large enough for its own borders.
    static func fitted(_ size: CGSize, _ widths: EdgeBands) -> CGSize {
        CGSize(width: max(size.width, widths.left + widths.right),
               height: max(size.height, widths.top + widths.bottom))
    }

    /// The area of a square-cornered piece on one side: the band, cut on the corner diagonals.
    static func trapezoid(_ piece: RingPiece, in box: CGSize) -> [CGPoint] {
        guard let side = piece.side else { return [] }
        let o = Axis(side, piece.outer, box), i = Axis(side, piece.inner, box)
        // Covering the corner = keeping the outer length all the way in.
        let end = piece.overEnd ? o.end : i.end
        let start = piece.overStart ? o.start : i.start
        return [point(side, box, o.start, o.depth), point(side, box, o.length - o.end, o.depth),
                point(side, box, i.length - end, i.depth), point(side, box, start, i.depth)]
    }

    /// The part of `box` that belongs to the piece's side: cut on the lines through
    /// its outer and inner corners, up to where they meet or, before that, to the
    /// middle ground with the opposite side. `widths` are the four border widths.
    static func mitre(_ piece: RingPiece, widths: EdgeBands, in box: CGSize) -> [CGPoint] {
        guard let side = piece.side else { return [] }
        let a = Axis(side, widths, box)
        let opposite: CGFloat
        switch side {
        case .top: opposite = widths.bottom
        case .bottom: opposite = widths.top
        case .left: opposite = widths.right
        case .right: opposite = widths.left
        }
        let breadth = side == .top || side == .bottom ? box.height : box.width
        let meet = a.start + a.end > 0 ? a.length * a.depth / (a.start + a.end) : CGFloat.greatestFiniteMagnitude
        let cut = min(meet, breadth * a.depth / (a.depth + opposite))
        // One px past the line on a side that is painted over; from one px outside the
        // box, so that the box edge itself is never an edge of the cut.
        let s: CGFloat = piece.overStart ? 1 : 0
        let e: CGFloat = piece.overEnd ? 1 : 0
        func from(_ d: CGFloat) -> CGFloat { d * a.start / a.depth - s }
        func to(_ d: CGFloat) -> CGFloat { a.length - d * a.end / a.depth + e }
        return [point(side, box, from(-1), -1), point(side, box, to(-1), -1),
                point(side, box, to(cut), cut), point(side, box, from(cut), cut)]
    }

    /// A side seen along its own edge: the bands at its two ends, its own band, its length.
    private struct Axis {
        let start: CGFloat, end: CGFloat, depth: CGFloat, length: CGFloat
        init(_ side: Side, _ b: EdgeBands, _ box: CGSize) {
            let horizontal = side == .top || side == .bottom
            start = horizontal ? b.left : b.top
            end = horizontal ? b.right : b.bottom
            length = horizontal ? box.width : box.height
            switch side {
            case .top: depth = b.top
            case .bottom: depth = b.bottom
            case .left: depth = b.left
            case .right: depth = b.right
            }
        }
    }

    private static func point(_ side: Side, _ box: CGSize, _ along: CGFloat, _ depth: CGFloat) -> CGPoint {
        switch side {
        case .top: return CGPoint(x: along, y: depth)
        case .bottom: return CGPoint(x: along, y: box.height - depth)
        case .left: return CGPoint(x: depth, y: along)
        case .right: return CGPoint(x: box.width - depth, y: along)
        }
    }
}

/// Paints the pieces of `BorderRingPlan` over the border box.
struct BorderRingView: View {
    let edges: [BorderRingPlan.Edge?]
    let radius: BorderRadiusConfig?

    var body: some View {
        Canvas { ctx, size in
            func w(_ s: BorderRingPlan.Side) -> CGFloat { edges[s.rawValue]?.width ?? 0 }
            let widths = EdgeBands(top: w(.top), right: w(.right), bottom: w(.bottom), left: w(.left))
            let box = BorderRingPlan.fitted(size, widths)
            let rounded = radius?.hasAny == true
            let outline = RoundedBox.borderBox(CGRect(origin: .zero, size: box), radius: radius)
            for piece in BorderRingPlan.pieces(edges, rounded: rounded) {
                if !rounded, piece.side != nil {
                    ctx.fill(polygon(BorderRingPlan.trapezoid(piece, in: box)), with: .color(piece.color))
                    continue
                }
                var ring = outline.inset(piece.outer).path()
                let inner = outline.inset(piece.inner)
                if inner.rect.width > 0, inner.rect.height > 0 { ring.addPath(inner.path()) }
                // A copy keeps the cut local to this piece.
                var c = ctx
                // Wave 60: where two sides without a border meet, both edges are one curve, and only the soft
                // pixels of the two paths are left of it.
                let bare = outline.bareCorners(widths)
                if !bare.isEmpty {
                    var kept = Path(CGRect(origin: .zero, size: box))
                    bare.forEach { kept.addRect($0) }
                    c.clip(to: kept, style: FillStyle(eoFill: true))
                }
                if piece.side != nil {
                    c.clip(to: polygon(BorderRingPlan.mitre(piece, widths: widths, in: box)))
                }
                c.fill(ring, with: .color(piece.color), style: FillStyle(eoFill: true))
            }
        }
    }

    private func polygon(_ points: [CGPoint]) -> Path {
        Path { p in
            p.addLines(points)
            p.closeSubpath()
        }
    }
}
