//
//  RoundedBox.swift
//  StyleEngine/borders/radius
//
//  A box with rounded corners and the boxes inside it (wave 58, lane L28).
//
//  css-backgrounds-3 §4.2: the padding edge (and the content edge) curves by the
//  outer radius MINUS the band between the two edges, on each axis, and is a
//  sharp corner once that is zero. Border rings, `background-clip` and
//  `contain: paint` all need that edge; twin of Compose `RoundedBox.kt`.
//

import SwiftUI

/// One distance per physical side of a box.
struct EdgeBands: Equatable {
    var top: CGFloat = 0, right: CGFloat = 0, bottom: CGFloat = 0, left: CGFloat = 0
}

struct RoundedBox: Equatable {
    var rect: CGRect
    /// Corner radii (width = horizontal), all zero for a square corner.
    var topLeft = CGSize.zero, topRight = CGSize.zero
    var bottomRight = CGSize.zero, bottomLeft = CGSize.zero

    /// The border box `rect`. Percentages refer to its own width and height (§4.1)
    /// and radii that overlap shrink together by one factor (§4.5).
    static func borderBox(_ rect: CGRect, radius: BorderRadiusConfig?) -> RoundedBox {
        guard let radius, radius.hasAny else { return RoundedBox(rect: rect) }
        let tl = radius.topLeft.resolved(in: rect.size), tr = radius.topRight.resolved(in: rect.size)
        let br = radius.bottomRight.resolved(in: rect.size), bl = radius.bottomLeft.resolved(in: rect.size)
        func ratio(_ side: CGFloat, _ sum: CGFloat) -> CGFloat { sum > 0 ? side / sum : .infinity }
        let across = min(ratio(rect.width, tl.x + tr.x), ratio(rect.width, bl.x + br.x))
        let down = min(ratio(rect.height, tl.y + bl.y), ratio(rect.height, tr.y + br.y))
        let f = min(1, min(across, down))
        func scaled(_ c: BorderRadiusCorner) -> CGSize { CGSize(width: c.x * f, height: c.y * f) }
        return RoundedBox(rect: rect, topLeft: scaled(tl), topRight: scaled(tr),
                          bottomRight: scaled(br), bottomLeft: scaled(bl))
    }

    /// The box `bands` further in; a negative band moves the edge out
    /// (`overflow-clip-margin`).
    func inset(_ bands: EdgeBands) -> RoundedBox {
        let r = CGRect(x: rect.minX + bands.left, y: rect.minY + bands.top,
                       width: max(0, rect.width - bands.left - bands.right),
                       height: max(0, rect.height - bands.top - bands.bottom))
        func corner(_ c: CGSize, _ x: CGFloat, _ y: CGFloat) -> CGSize {
            let coverage = Self.coverage(c, rect.size)
            let w = Self.moved(c.width, x, coverage), h = Self.moved(c.height, y, coverage)
            return w <= 0 || h <= 0 ? .zero : CGSize(width: w, height: h)
        }
        return RoundedBox(rect: r,
                          topLeft: corner(topLeft, bands.left, bands.top),
                          topRight: corner(topRight, bands.right, bands.top),
                          bottomRight: corner(bottomRight, bands.right, bands.bottom),
                          bottomLeft: corner(bottomLeft, bands.left, bands.bottom))
    }

    /// The corner areas between two sides without a band.
    func bareCorners(_ b: EdgeBands) -> [CGRect] {
        var out: [CGRect] = []
        func add(_ first: CGFloat, _ second: CGFloat, _ size: CGSize, _ x: CGFloat, _ y: CGFloat) {
            if first == 0, second == 0, size.width > 0, size.height > 0 { out.append(CGRect(origin: CGPoint(x: x, y: y), size: size)) }
        }
        add(b.top, b.left, topLeft, rect.minX, rect.minY)
        add(b.top, b.right, topRight, rect.maxX - topRight.width, rect.minY)
        add(b.bottom, b.right, bottomRight, rect.maxX - bottomRight.width, rect.maxY - bottomRight.height)
        add(b.bottom, b.left, bottomLeft, rect.minX, rect.maxY - bottomLeft.height)
        return out
    }

    /// False when two arcs of one side are together longer than that side.
    var arcsFit: Bool {
        let slack: CGFloat = 0.01
        let w = rect.width + slack, h = rect.height + slack
        return topLeft.width + topRight.width <= w && bottomLeft.width + bottomRight.width <= w
            && topLeft.height + bottomLeft.height <= h && topRight.height + bottomRight.height <= h
    }

    /// The outline. The inner edge of a large radius keeps its arcs (§4.2) and the
    /// rectangle merely cuts them off, but BorderRadiusShape scales radii that do
    /// not fit. So each such arc is cut in a box of its own that is wide enough.
    func path() -> Path {
        if arcsFit { return Self.path(rect, topLeft, topRight, bottomRight, bottomLeft) }
        func wide(_ c: CGSize) -> CGSize {
            CGSize(width: max(rect.width, c.width), height: max(rect.height, c.height))
        }
        let tl = wide(topLeft), tr = wide(topRight), br = wide(bottomRight), bl = wide(bottomLeft)
        let corners: [Path] = [
            Self.path(CGRect(origin: rect.origin, size: tl), topLeft, .zero, .zero, .zero),
            Self.path(CGRect(origin: CGPoint(x: rect.maxX - tr.width, y: rect.minY), size: tr),
                      .zero, topRight, .zero, .zero),
            Self.path(CGRect(origin: CGPoint(x: rect.maxX - br.width, y: rect.maxY - br.height), size: br),
                      .zero, .zero, bottomRight, .zero),
            Self.path(CGRect(origin: CGPoint(x: rect.minX, y: rect.maxY - bl.height), size: bl),
                      .zero, .zero, .zero, bottomLeft),
        ]
        var shape = Path(rect).cgPath
        for corner in corners { shape = shape.intersection(corner.cgPath) }
        return Path(shape)
    }

    private static func path(_ rect: CGRect, _ tl: CGSize, _ tr: CGSize, _ br: CGSize, _ bl: CGSize) -> Path {
        func corner(_ c: CGSize) -> BorderRadiusCorner { BorderRadiusCorner(x: c.width, y: c.height) }
        let config = BorderRadiusConfig(topLeft: corner(tl), topRight: corner(tr),
                                        bottomRight: corner(br), bottomLeft: corner(bl))
        return config.hasAny ? BorderRadiusShape(radius: config).path(in: rect) : Path(rect)
    }

    // MARK: - Growing and shrinking a radius

    /// A radius after its edge moved `band` in, or out when negative.
    private static func moved(_ radius: CGFloat, _ band: CGFloat, _ coverage: CGFloat) -> CGFloat {
        band < 0 ? grown(radius, by: -band, coverage: coverage) : max(0, radius - band)
    }

    /// How much of its box a corner takes up: 1 when the arcs of a side meet.
    static func coverage(_ corner: CGSize, _ box: CGSize) -> CGFloat {
        guard box.width > 0, box.height > 0 else { return 0 }
        return 2 * min(corner.width / box.width, corner.height / box.height)
    }

    /// The radius of an edge `by` outside a corner of `radius`: the shadow spread
    /// rule of css-backgrounds-3 §6.1.1, also used for `overflow-clip-margin`. A
    /// sharp corner stays sharp and a small radius grows slowly, so that the shape
    /// does not jump from square to round; a corner that fills its box keeps the
    /// shape of the box.
    static func grown(_ radius: CGFloat, by: CGFloat, coverage: CGFloat) -> CGFloat {
        guard radius > 0 else { return 0 }
        if radius >= by || coverage >= 1 { return radius + by }
        let missing = 1 - radius / by
        let kept = missing * missing * missing * (1 - coverage * coverage * coverage)
        return radius + by * (1 - kept)
    }
}

/// The box `bands` inside (or, negative, outside) the rounded border box.
struct InsetBoxShape: Shape {
    var radius: BorderRadiusConfig?
    /// Physical sides: `leading` is left and `trailing` right.
    var bands: EdgeInsets

    func path(in rect: CGRect) -> Path {
        let edges = EdgeBands(top: bands.top, right: bands.trailing, bottom: bands.bottom, left: bands.leading)
        return RoundedBox.borderBox(rect, radius: radius).inset(edges).path()
    }

    /// Left is left in right-to-left text too (a shape is mirrored by default).
    @available(iOS 17.0, macCatalyst 17.0, *)
    var layoutDirectionBehavior: LayoutDirectionBehavior { .fixed }
}
