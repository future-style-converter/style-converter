//
//  ObjectViewBox.swift
//  StyleEngine/images — wave 60, round 8.
//
//  `object-view-box` (css-images-5 §3.1): a rectangle of the picture stands for the whole picture; its size is the
//  natural size and `object-fit` works on it. `inset()`, `rect()` and `xywh()` name the same rectangle.
//  And `image-rendering: pixelated | crisp-edges` (css-images-3 §5.2): an enlarged picture keeps its hard pixels.
//
//  Twin: ObjectViewBox.kt on Compose.
//

import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

enum ObjectViewBox {

    /// The rectangle in pixels of a picture of `size`; nil without a declaration, and an empty one is none.
    static func of(_ properties: [IRProperty], size: CGSize) -> CGRect? {
        guard let said = properties.last(where: { $0.type == "ObjectViewBox" })?.data,
              let kind = said["type"]?.stringValue else { return nil }
        let w = size.width, h = size.height
        func at(_ name: String, _ room: CGFloat) -> CGFloat { px(said[name], room) ?? 0 }
        var (left, top, right, bottom): (CGFloat, CGFloat, CGFloat, CGFloat)
        switch kind {
        case "inset":
            (left, top, right, bottom) = (at("left", w), at("top", h), w - at("right", w), h - at("bottom", h))
        case "rect":
            (left, top) = (at("left", w), at("top", h))
            (right, bottom) = (px(said["right"], w) ?? w, px(said["bottom"], h) ?? h)
        case "xywh":
            (left, top) = (at("x", w), at("y", h))
            (right, bottom) = (left + at("width", w), top + at("height", h))
        default: return nil
        }
        (left, right) = (min(max(left.rounded(), 0), w), min(max(right.rounded(), 0), w))
        (top, bottom) = (min(max(top.rounded(), 0), h), min(max(bottom.rounded(), 0), h))
        guard right > left, bottom > top else { return nil }
        return CGRect(x: left, y: top, width: right - left, height: bottom - top)
    }

    /// A length, or a share of `room`, in the three spellings of the wire.
    private static func px(_ data: IRValue?, _ room: CGFloat) -> CGFloat? {
        guard let data else { return nil }
        if let px = ValueExtractors.extractPx(data) { return px }
        let ofType = data["type"]?.stringValue == "percentage" ? data["value"]?.doubleValue : nil
        let original = data["original"]?["u"]?.stringValue == "PERCENT" ? data["original"]?["v"]?.doubleValue : nil
        return (data["percentage"]?.doubleValue ?? ofType ?? original).map { CGFloat($0) / 100 * room }
    }

    static func interpolation(_ properties: [IRProperty]) -> Image.Interpolation? {
        let said = properties.last { $0.type == "ImageRendering" }.flatMap { ValueExtractors.extractKeyword($0.data) }
        return said.map(ValueExtractors.normalize).flatMap { ["PIXELATED", "CRISP_EDGES"].contains($0) ? Image.Interpolation.none : nil }
    }
}

#if canImport(UIKit)
extension DocumentImageRegistry {
    /// The picture of `component`, cut to its `object-view-box`.
    func picture(of component: IRComponent, _ properties: [IRProperty]) -> DecodedImage? {
        guard let whole = resolve(component.meta?.attrs?.src) else { return nil }
        let size = CGSize(width: whole.intrinsicWidthPx, height: whole.intrinsicHeightPx)
        guard let box = ObjectViewBox.of(properties, size: size), let source = whole.image.cgImage else { return whole }
        let pixels = CGFloat(source.width) / max(size.width, 1)
        let part = CGRect(x: box.minX * pixels, y: box.minY * pixels, width: box.width * pixels, height: box.height * pixels)
        guard let cut = source.cropping(to: part) else { return whole }
        return DecodedImage(image: UIImage(cgImage: cut), intrinsicWidthPx: Double(box.width),
                            intrinsicHeightPx: Double(box.height), hasIntrinsicRatio: true)
    }
}
#endif
