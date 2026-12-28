//
//  BorderImageTiles.swift
//  StyleEngine/borders/image — wave 60, round 8.
//
//  What an edge of a border image draws (css-backgrounds-3 §5.3): the slice is first scaled to the thickness of the edge,
//  then `border-image-repeat` lays it out: `round` = the nearest whole number of tiles, made to fit; `space` = whole
//  tiles with equal room before, between and after them; `repeat` = one tile in the middle and the others beside it.
//  And the source: a picture, or a gradient as large as the border image area (§6.1, css-images-3 §2).
//
//  Twin: BorderImageTiles.kt on Compose.
//

import SwiftUI
import UIKit

enum BorderImageTiles {

    /// The tiles along an edge of `length`, whose slice is `slice` long.
    /// `scale` is the thickness of the edge over the thickness of its slice.
    static func plan(length: CGFloat, slice: CGFloat, scale: CGFloat, mode: BorderImageRepeat) -> BackgroundTileMath.AxisPlan {
        let tile = slice * scale
        guard length > 0, tile > 0 else { return .init(tileSize: tile, origins: [], ends: []) }
        switch mode {
        case .stretch, .round: return BorderImageMath.edgePlan(dest: length, src: tile, mode: mode)
        case .repeatTile:
            return BackgroundTileMath.axisPlan(area: length, tile: tile, anchor: (length - tile) / 2, mode: .repeat)
        case .space:
            let count = Int((length / tile + 0.001).rounded(.down))
            guard count > 0 else { return .init(tileSize: tile, origins: [], ends: []) }
            let room = (length - CGFloat(count) * tile) / CGFloat(count + 1)
            let starts = (0..<count).map { room + CGFloat($0) * (tile + room) }
            return .init(tileSize: tile, origins: starts, ends: starts.map { $0 + tile })
        }
    }

    /// The gradient of a `border-image-source`, as a background layer.
    static func gradient(_ css: String) -> BackgroundImageLayer? {
        guard let wire = PseudoValues.gradient(css.trimmingCharacters(in: .whitespaces)) else { return nil }
        return BackgroundImageExtractor.extract(from: [IRProperty(type: "BackgroundImage", data: .array([wire]))])?.layers.first
    }
}

/// The picture that is cut into nine parts.
enum BorderImagePicture {
    case bitmap(UIImage)
    case gradient(BackgroundImageLayer)

    static func of(_ config: BorderImageConfig?) -> BorderImagePicture? {
        guard let config, config.hasBorderImage, BorderImageMath.canPaint(config) else { return nil }
        switch config.source {
        case .none: return nil
        case .url(let url):
            guard let image = BackgroundURLImageResolver.image(for: url) else {
                PropertyTracker.logOnce(key: "border-image-decode:\(url.prefix(48))",
                                        message: "border-image-source url('\(url.prefix(64))') failed to decode — no image painted")
                return nil
            }
            return .bitmap(image)
        case .gradient(let css):
            guard let layer = BorderImageTiles.gradient(css) else {
                PropertyTracker.logOnce(key: "border-image-gradient:\(css.prefix(48))",
                                        message: "border-image-source '\(css.prefix(64))' is not read — only linear-gradient() is")
                return nil
            }
            return .gradient(layer)
        }
    }

    /// A gradient has no size of its own: it takes the one of the border image area.
    func size(area: CGSize) -> CGSize {
        guard case .bitmap(let image) = self else { return area }
        return CGSize(width: image.size.width * image.scale, height: image.size.height * image.scale)
    }

    /// Draws the part `src` of the picture into `dst`.
    func draw(_ src: CGRect, into dst: CGRect, area: CGSize, _ ctx: GraphicsContext) {
        guard dst.width > 0, dst.height > 0, src.width > 0, src.height > 0 else { return }
        switch self {
        case .bitmap(let image):
            guard src.width >= 1, src.height >= 1, let cut = image.cgImage?.cropping(to: src) else { return }
            ctx.draw(Image(decorative: cut, scale: 1), in: dst)
        case .gradient(let layer):
            var c = ctx
            c.clip(to: Path(dst))
            c.translateBy(x: dst.minX, y: dst.minY)
            c.scaleBy(x: dst.width / src.width, y: dst.height / src.height)
            c.translateBy(x: -src.minX, y: -src.minY)
            let tile = BackgroundGradientTileView(layer: layer, sizeLayer: nil, positionX: nil, positionY: nil, repeatLayer: nil)
            tile.fill(CGRect(origin: .zero, size: area), shaderSize: area, in: c)
        }
    }
}
