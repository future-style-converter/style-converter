//
//  MaskLayers.swift
//  StyleEngine/effects/mask — wave 60, round 8.
//
//  Gradient masks as layers (css-masking-1 §4): mask-size, mask-position, mask-repeat, mask-origin and mask-clip mean
//  for a mask image what their background twins mean for a background image, so the layers are read and painted by the
//  background code; only the wire shapes differ. `mask-composite` joins a layer to the ones below it (§4.6).
//  A luminance mask and a mask image from a file keep the older painter (MaskApplier).
//
//  Twin: MaskLayers.kt on Compose.
//

import SwiftUI

struct MaskLayers {
    let images: BackgroundImageConfig
    let size: BackgroundSizeConfig?
    let position: BackgroundPositionConfig?
    let repeats: BackgroundRepeatConfig?
    let origins: BackgroundOriginBoxes?
    let clip: EdgeInsets
    let radius: BorderRadiusConfig?
    /// How each layer is joined to those below it; the lowest has nothing to join.
    let joins: [Join]

    enum Join { case add, subtract, intersect, exclude }

    /// The mask of the box of `style`, or nil when the older painter draws it (or there is none).
    static func of(_ properties: [IRProperty], style: ComponentStyle) -> MaskLayers? {
        guard properties.contains(where: { $0.type == "MaskImage" }) else { return nil }
        let said = { (type: String) in properties.last { $0.type == type }?.data }
        guard word(said("MaskMode")) != "luminance", word(said("MaskClip")) != "no-clip" else { return nil }
        // css-masking-1 has `mask-position` only, and Chrome reads no `-x` and `-y`.
        var read: [IRProperty] = []
        func add(_ type: String, _ data: IRValue?) { if let data { read.append(IRProperty(type: type, data: data)) } }
        add("BackgroundImage", said("MaskImage"))
        // `em` and `lh` in a gradient count from the element's own letters.
        add("FontSize", said("FontSize"))
        add("LineHeight", said("LineHeight"))
        add("BackgroundSize", each(said("MaskSize"), size))
        add("BackgroundPosition", each(said("MaskPosition"), place))
        add("BackgroundRepeat", each(said("MaskRepeat"), repeated))
        add("BackgroundClip", .array([boxName(said("MaskClip"))]))
        add("BackgroundOrigin", each(said("MaskOrigin") ?? .string("border-box")) { .object(["type": .string(word($0) ?? "border-box")]) })
        guard let images = BackgroundImageExtractor.extract(from: read), !images.layers.isEmpty,
              images.layers.allSatisfy(isGradient) else { return nil }
        var box = style
        box.backgroundImage = images
        box.backgroundClip = BackgroundClipExtractor.extract(from: read)
        box.backgroundOrigin = BackgroundOriginExtractor.extract(from: read)
        box.backgroundAttachment = nil
        let operators = said("MaskComposite")?.arrayValue ?? [said("MaskComposite") ?? .null]
        let joins = images.layers.indices.map { i -> Join in
            i == images.layers.count - 1 || operators.isEmpty ? .add : join(word(operators[i % operators.count]))
        }
        return MaskLayers(images: images, size: BackgroundSizeExtractor.extract(from: read),
                          position: BackgroundPositionExtractor.extract(from: read),
                          repeats: BackgroundRepeatExtractor.extract(from: read),
                          origins: BackgroundOriginBoxes.of(box), clip: StyleBuilder.backgroundClipInsets(box),
                          radius: style.borderRadius, joins: joins)
    }

    private static func isGradient(_ layer: BackgroundImageLayer) -> Bool {
        switch layer {
        case .linear, .radial, .conic, .repeating: return true
        default: return false
        }
    }

    private static func join(_ word: String?) -> Join {
        switch word {
        case "subtract": return .subtract
        case "intersect": return .intersect
        case "exclude": return .exclude
        default: return .add
        }
    }

    private static func each(_ data: IRValue?, _ one: (IRValue) -> IRValue) -> IRValue? {
        guard let data else { return nil }
        return .array(data.arrayValue.map { $0.map(one) } ?? [one(data)])
    }

    /// `NO_REPEAT`, `{"type": "….NoRepeat"}` or `no-repeat`, as `no-repeat`.
    static func word(_ data: IRValue?) -> String? {
        if let plain = data?.stringValue { return plain.lowercased().replacingOccurrences(of: "_", with: "-") }
        guard let name = data?["type"]?.stringValue?.split(separator: ".").last else { return nil }
        var out = ""
        for letter in name {
            if letter.isUppercase, !out.isEmpty { out += "-" }
            out += letter.lowercased()
        }
        return out
    }

    /// `CONTENT_BOX` and its like; the initial box of a mask is the border box.
    private static func boxName(_ data: IRValue?) -> IRValue { .string(ValueExtractors.normalize(word(data) ?? "border-box")) }

    private static func repeated(_ data: IRValue) -> IRValue {
        if data["x"] != nil { return data }
        switch word(data) {
        case "repeat-x": return .object(["x": .string("repeat"), "y": .string("no-repeat")])
        case "repeat-y": return .object(["x": .string("no-repeat"), "y": .string("repeat")])
        case let other: return .string(other ?? "repeat")
        }
    }

    private static func place(_ data: IRValue) -> IRValue {
        guard case .object(var o) = data, o["x"] != nil, o["type"] == nil else { return data }
        o["type"] = .string("two-value")
        return .object(o)
    }

    private static func size(_ data: IRValue) -> IRValue {
        guard case .object(let o) = data else { return data }
        guard o["width"] != nil || o["height"] != nil else { return .string(word(o["keyword"]) ?? word(data) ?? "auto") }
        func side(_ name: String) -> IRValue {
            guard let v = o[name] else { return .string("auto") }
            if let px = v["px"] { return .object(["px": px]) }
            return v["percentage"] ?? v["value"] ?? .string("auto")
        }
        return .object(["w": side("width"), "h": side("height")])
    }
}

/// Cuts a box with its mask layers. It ends at the border box, like the box itself.
struct MaskLayersApplier: ViewModifier {
    let mask: MaskLayers?

    @ViewBuilder func body(content: Content) -> some View {
        if let mask { content.mask { MaskLayersView(mask: mask) } } else { content }
    }
}

private struct MaskLayersView: View {
    let mask: MaskLayers

    var body: some View {
        if mask.joins.allSatisfy({ $0 == .add }) {
            // The alphas of layers over each other are those of `add`.
            ZStack { ForEach(mask.images.layers.indices, id: \.self) { layer($0) } }
        } else {
            joined(from: 0)
        }
    }

    /// Layer `i` joined to all the layers below it (§4.6); the lowest has nothing below.
    private func joined(from i: Int) -> AnyView {
        guard i + 1 < mask.images.layers.count else { return AnyView(layer(i)) }
        let own = layer(i), below = joined(from: i + 1)
        switch mask.joins[i] {
        case .add: return AnyView(ZStack { below; own })
        case .subtract: return without(AnyView(own), below)
        case .intersect: return AnyView(own.mask { below })
        case .exclude: return AnyView(ZStack { without(AnyView(own), below); without(below, AnyView(own)) })
        }
    }

    private func without(_ kept: AnyView, _ cut: AnyView) -> AnyView {
        AnyView(ZStack { kept; cut.blendMode(.destinationOut) }.compositingGroup())
    }

    private func layer(_ i: Int) -> some View {
        BackgroundImageApplier(config: mask.images, size: mask.size, position: mask.position,
                               repeatCfg: mask.repeats, originBoxes: mask.origins)
            .render(mask.images.layers[i], index: i)
            .backgroundClipBox(mask.clip, radius: mask.radius)
    }
}
