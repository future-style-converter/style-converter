//
//  RadialEndingShape.swift
//  StyleEngine/background — wave 60, round 8.
//
//  How far a radial gradient reaches (css-images-3 §3.2.1): `closest-side`, `farthest-side`, `closest-corner` or
//  `farthest-corner` (the initial value) of the box, seen from the centre of the gradient. The older painters know the
//  farthest corner of a gradient in the middle of its box only; every other one is drawn with these radii.
//
//  The layer carries the shape as CSS writes it, "circle closest-side"; without a size it is the shape alone.
//

import SwiftUI

enum RadialEndingShape {

    /// `shape` and `size` of the wire in one word group. The initial size is left out.
    static func named(_ shape: String?, size: String?) -> String? {
        guard let size, size != "farthest-corner", sizes.contains(size) else { return shape }
        return (shape ?? "ellipse") + " " + size
    }

    static func isCircle(_ shape: String?) -> Bool { shape?.hasPrefix("circle") == true }

    /// Does the older painter draw another gradient than this one?
    static func isOwn(_ shape: String?, _ cx: GradientCoord, _ cy: GradientCoord) -> Bool {
        shape?.contains(" ") == true || cx != .center || cy != .center
    }

    static func isOwn(_ layer: BackgroundImageLayer) -> Bool {
        if case .radial(let shape, _, let cx, let cy) = layer { return isOwn(shape, cx, cy) }
        return false
    }

    /// The two half axes of the gradient whose centre is `centre` in a box of `box`.
    static func radii(_ shape: String?, box: CGSize, centre: CGPoint) -> CGSize {
        let left = abs(centre.x), right = abs(box.width - centre.x)
        let top = abs(centre.y), bottom = abs(box.height - centre.y)
        let size = shape?.split(separator: " ").last.map(String.init) ?? ""
        let near = CGSize(width: min(left, right), height: min(top, bottom))
        let far = CGSize(width: max(left, right), height: max(top, bottom))
        let sides = size.hasPrefix("closest") ? near : far
        let toCorner = !size.hasSuffix("side")
        if isCircle(shape) {
            let r: CGFloat
            if toCorner { r = (sides.width * sides.width + sides.height * sides.height).squareRoot() }
            else { r = size == "closest-side" ? min(sides.width, sides.height) : max(sides.width, sides.height) }
            return CGSize(width: r, height: r)
        }
        // An ellipse through the corner keeps the ratio of the one through the sides.
        let grow: CGFloat = toCorner ? CGFloat(2).squareRoot() : 1
        return CGSize(width: sides.width * grow, height: sides.height * grow)
    }

    /// Paints the gradient of `stops` over `rect`, whose tile is `tile` large.
    static func fill(_ rect: CGRect, tile: CGSize, in context: GraphicsContext, shape: String?,
                     stops: [BackgroundImageStop], centre: CGPoint) {
        let radii = Self.radii(shape, box: tile, centre: centre)
        // No reach: the last colour fills the tile (§3.2.2).
        let rx = max(radii.width, 0.001), ry = max(radii.height, 0.001)
        // A stop in px carries its share of the written radius beside it; the length is the one that holds here.
        let placed = stops.map { stop -> BackgroundImageStop in
            var out = stop
            if stop.positionPx != nil { out.position = nil }
            return out
        }
        let gradient = GradientApplier.toGradient(placed, lengthPx: Double(rx))
        var c = context
        c.clip(to: Path(rect))
        c.translateBy(x: rect.minX + centre.x, y: rect.minY + centre.y)
        c.scaleBy(x: 1, y: ry / rx)
        let whole = CGRect(x: -centre.x, y: -centre.y * rx / ry, width: tile.width, height: tile.height * rx / ry)
        c.fill(Path(whole), with: .radialGradient(gradient, center: .zero, startRadius: 0, endRadius: rx))
    }

    private static let sizes: Set<String> = ["closest-side", "closest-corner", "farthest-side"]
}
