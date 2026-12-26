//
//  UAButtonBox.swift
//  StyleEngine/widgets — wave 58 (lane L29, U5).
//
//  Which box does a button draw?
//
//  Three documents drew a native button on top of, or instead of, the button's
//  real box:
//   * css-gaps/flex/flex-gap-decorations-023 carries the browser's own button
//     style as computed values (2px outset border, 1px 6px padding, #EFEFEF). The
//     box chain painted those and the replica painted itself again inside them.
//     They ARE the native look, so they go and the replica fills the box.
//   * css-position/containing-block-change-button is purple without a border. An
//     author background or border switches the native look off (css-ui-4 §7.1,
//     Chromium's IsControlStyled): the button is an ordinary box then, with its
//     children, which the replica had replaced.
//   * css-display/display-contents-button has no box at all (css-display-3 §2.5):
//     only its text remains.
//  Twin: UAButtonBox.kt.
//

import Foundation

enum UAButtonBox {

    private static let sides = ["Top", "Right", "Bottom", "Left"]

    /// `component` with the box it really has, or nil when nothing changes.
    static func resolve(_ component: IRComponent) -> IRComponent? {
        guard kind(component) == .button else { return nil }
        let list = component.properties
        // Only a complete, computed set says what the box is; `all` resets it.
        guard !list.contains(where: { $0.type == "All" }), isComplete(list) else { return nil }
        let children = component.children ?? []
        if isNativeLook(list) {
            // The replica draws a label only: a button with elements keeps its box.
            return children.isEmpty ? component.withProperties(list.filter { !look.contains($0.type) }) : nil
        }
        // Text and in-flow children are centred inside a button, which the
        // ordinary box chain does not do: such a button keeps its replica.
        let hasText = !(component.text ?? "").isEmpty || !(component.meta?.attrs?.value ?? "").isEmpty
        guard !hasText, children.allSatisfy(isOutOfFlow), UAWidgetsResolve.appearanceIsNative(list) else { return nil }
        return IRComponent(id: component.id, name: component.name, properties: list,
                           selectors: component.selectors, media: component.media, children: component.children,
                           slot: component.slot, text: component.text, pseudos: component.pseudos,
                           meta: metaWithoutBox(component), variables: component.variables)
    }

    /// The meta an unboxed (`display: contents`) element keeps: a control
    /// without a box has no native look (css-display-3 §2.5).
    static func metaWithoutBox(_ component: IRComponent) -> IRMeta? {
        guard kind(component) != nil, let m = component.meta else { return component.meta }
        return IRMeta(sourceTag: nil, role: m.role, attrs: m.attrs, decorations: m.decorations,
                      markerText: m.markerText, lang: m.lang, runs: m.runs)
    }

    private static func kind(_ c: IRComponent) -> UAWidgetsGeometry.Kind? {
        UAWidgetsResolve.kindFor(tag: c.meta?.sourceTag?.lowercased(), attrs: c.meta?.attrs)
    }

    private static let look: Set<String> = {
        var types: Set<String> = ["BackgroundColor"]
        for side in sides {
            types.formUnion(["Border\(side)Width", "Border\(side)Style", "Border\(side)Color", "Padding\(side)"])
        }
        return types
    }()

    private static func isComplete(_ list: [IRProperty]) -> Bool {
        let present = Set(list.map(\.type))
        return look.isSubset(of: present)
    }

    /// Blink's html.css: `padding: 1px 6px; border: 2px outset buttonborder;
    /// background-color: buttonface` — black and #EFEFEF in the light scheme.
    private static func isNativeLook(_ list: [IRProperty]) -> Bool {
        for side in sides {
            let padding: Double = side == "Top" || side == "Bottom" ? 1 : 6
            guard px(list, "Border\(side)Width") == 2, px(list, "Padding\(side)") == padding else { return false }
            guard keyword(list, "Border\(side)Style") == "OUTSET" else { return false }
            guard isGrey(list, "Border\(side)Color", 0) else { return false }
        }
        return isGrey(list, "BackgroundColor", 0xEF)
    }

    private static func isOutOfFlow(_ c: IRComponent) -> Bool {
        let position = keyword(c.properties, "Position")
        return position == "ABSOLUTE" || position == "FIXED"
    }

    private static func last(_ list: [IRProperty], _ type: String) -> IRValue? {
        list.last(where: { $0.type == type })?.data
    }

    private static func px(_ list: [IRProperty], _ type: String) -> Double? {
        guard let data = last(list, type), case .exact(let px) = extractLength(data) else { return nil }
        return px
    }

    private static func keyword(_ list: [IRProperty], _ type: String) -> String? {
        last(list, type).flatMap { ValueExtractors.extractKeyword($0) }.map { ValueExtractors.normalize($0) }
    }

    /// An opaque grey of `level` out of 255, read off the wire's sRGB triple.
    private static func isGrey(_ list: [IRProperty], _ type: String, _ level: Double) -> Bool {
        guard let srgb = last(list, type)?["srgb"] else { return false }
        guard (srgb["a"]?.doubleValue ?? 1) == 1 else { return false }
        for name in ["r", "g", "b"] {
            guard let value = srgb[name]?.doubleValue, abs(value * 255 - level) < 0.5 else { return false }
        }
        return true
    }
}
