//
//  BackdropRootPlace.swift
//  StyleEngine/effects/backdrop — wave 59 (lane L4).
//
//  Where the picture of a backdrop root lies in the root's OWN, untransformed
//  space. The elements below measure themselves in that space, so a scaled or
//  turned root keeps an upright picture; what has to be right is that the
//  picture holds everything of the root that is seen on the page.
//
//  THIS FILE IS A TWIN of effects/backdrop/BackdropRootPlace.kt (Compose).
//

import CoreGraphics

struct BackdropRootPlace: Equatable {
    /// A point p of the root's box lies at `(p + origin) * scale` on its picture.
    let origin: CGPoint
    /// Points of the picture per point of the box: about what the page itself shows.
    let scale: CGFloat
    /// The picture, in its own points.
    let size: CGSize
    /// The picture lies on the canvas as the page does, frame around the page included.
    let onPage: Bool

    /// No picture grows larger than this many canvases along one axis.
    private static let most: CGFloat = 4

    /// `mapping`: the plane of the root's `box` on the canvas, nil for a box without
    /// area. `corner`: its corner there. `frame`: the band around the page; nothing
    /// lies left of or above the page.
    static func of(_ mapping: BackdropMapping?, box: CGSize, corner: CGPoint,
                   canvas: CGSize, frame: CGFloat) -> BackdropRootPlace {
        let page = BackdropRootPlace(origin: corner, scale: 1, size: canvas, onPage: true)
        guard let mapping, !mapping.onlyMoves(box) else { return page }
        // Edge-on, or a page corner behind the camera: such a root shows next to nothing.
        let start = BackdropMapping(m: [1, 0, Double(frame), 0, 1, Double(frame), 0, 0, 1])
        let seenSize = CGSize(width: canvas.width - frame, height: canvas.height - frame)
        guard let seen = mapping.inverse()?.after(start).bounds(seenSize) else { return page }
        let mostWide = most * canvas.width, mostHigh = most * canvas.height
        let fine = min(mapping.lengthScale(box), mostWide / seen.width)
        let scale = min(fine, mostHigh / seen.height)
        guard scale > 0 else { return page }
        // Whole points, so that an upright edge of the root stays sharp.
        let x = (seen.minX * scale).rounded(.down)
        let y = (seen.minY * scale).rounded(.down)
        let width = min((seen.maxX * scale).rounded(.up) - x, mostWide)
        let height = min((seen.maxY * scale).rounded(.up) - y, mostHigh)
        return BackdropRootPlace(origin: CGPoint(x: -x / scale, y: -y / scale), scale: scale,
                                 size: CGSize(width: max(1, width), height: max(1, height)), onPage: false)
    }
}
