//
//  ObjectOffset.swift
//  StyleEngine/images — wave 60 (object-position-in-px-is-ignored).
//
//  css-images-3 §4.6: `object-position: 10px 5px` puts the picture 10px from the left
//  and 5px from the top of the content box, `right 10px` 10px from the right. A
//  SwiftUI alignment knows edges and the middle only, so a position with a length is
//  placed by hand: the size `object-fit` draws the picture in, then the offset.
//
//  Twin: images/ObjectOffset.kt on Compose, if its images have the same gap.
//

import CoreGraphics

struct ObjectOffset: Equatable {

    /// One axis: px from the start edge or from the end one, or a part of the free space.
    enum Axis: Equatable {
        case start(CGFloat), end(CGFloat), part(CGFloat)

        func place(free: CGFloat) -> CGFloat {
            switch self {
            case .start(let px): return px
            case .end(let px): return free - px
            case .part(let part): return free * part
            }
        }
    }

    var x: Axis
    var y: Axis

    /// nil without a length: keywords and percentages have their own reader (ReplacedImageContent.position).
    static func of(_ properties: [IRProperty]) -> ObjectOffset? {
        guard let data = properties.last(where: { $0.type == "ObjectPosition" })?.data,
              let x = axis(data["x"]), let y = axis(data["y"]), x.isLength || y.isLength else { return nil }
        return ObjectOffset(x: x.axis, y: y.axis)
    }

    private static func axis(_ value: IRValue?) -> (axis: Axis, isLength: Bool)? {
        guard let value else { return (.part(0.5), false) }
        let word = value.stringValue ?? value["value"]?.stringValue ?? value["keyword"]?.stringValue ?? ""
        let fromEnd = ["right", "bottom"].contains(word.lowercased())
        if let px = ValueExtractors.extractPx(value) ?? ValueExtractors.extractPx(value["offset"]) {
            return (fromEnd ? .end(CGFloat(px)) : .start(CGFloat(px)), true)
        }
        if let percent = value.doubleValue ?? value["percentage"]?.doubleValue ?? value["value"]?.doubleValue {
            return (.part(CGFloat(percent) / 100), false)
        }
        switch word.lowercased() {
        case "left", "top": return (.part(0), false)
        case "right", "bottom": return (.part(1), false)
        case "center": return (.part(0.5), false)
        default: return nil
        }
    }

    /// The size the picture is drawn in (css-images-3 §4.5 `object-fit`).
    static func drawn(_ fit: ReplacedImageContent.Fit, box: CGSize, image: CGSize) -> CGSize {
        guard image.width > 0, image.height > 0 else { return image }
        let across = box.width / image.width, down = box.height / image.height
        let scale: CGFloat
        switch fit {
        case .fill: return box
        case .none: scale = 1
        case .contain: scale = min(across, down)
        case .cover: scale = max(across, down)
        case .scaleDown: scale = min(1, min(across, down))
        }
        return CGSize(width: image.width * scale, height: image.height * scale)
    }
}
