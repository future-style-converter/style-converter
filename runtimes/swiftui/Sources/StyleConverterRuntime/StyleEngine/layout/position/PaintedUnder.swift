//
//  PaintedUnder.swift
//  StyleEngine/layout/position — wave 60 (shade-before-covers-the-text-of-the-hero).
//
//  CSS 2.2 appendix E, steps 8 and 9: positioned boxes are painted by `z-index`, equal
//  ones in document order. A shade `::before { position: absolute; inset: 0 }` in front of
//  a `position: relative` text is therefore painted UNDER the text. The renderer mounts the
//  absolute children above the whole flow; the ones named here go between the ground of
//  the box and its flow instead.
//
//  Only when every box of the flow has to be above: one that has to stay below cannot be
//  parted from its line here, and then the absolute child keeps its place on top.
//  Twin: AbsoluteMount.under on Compose (rule in SHARED-8).
//

import SwiftUI

enum PaintedUnder {

    /// The absolute children of `host` that all of its flow is painted above, by id.
    static func ids(of host: IRComponent, properties: [IRProperty]) -> Set<String> {
        let children = host.children ?? []
        guard children.contains(where: ComponentRenderer.isOutOfFlow), (host.text ?? "").allSatisfy(\.isWhitespace),
              host.meta?.runs?.contains(where: { $0.text?.contains { !$0.isWhitespace } == true }) != true else { return [] }
        let flow = children.enumerated().filter { !ComponentRenderer.isOutOfFlow($0.element) && !isNothing($0.element) }
        // Items obey `z-index` without a position (css-flexbox-1 §5.4).
        let hasItems = TableCellExtents.itemDisplays.contains(keyword(properties, "Display"))
        guard !flow.isEmpty, flow.allSatisfy({ isPositioned($0.element, hasItems) }) else { return [] }
        let placed = children.enumerated().filter { ComponentRenderer.isOutOfFlow($0.element) && level($0.element) >= 0 }
        let under = placed.filter { box in flow.allSatisfy { isAbove($0, box) } }
        let above = placed.filter { box in !under.contains { $0.offset == box.offset } }
        // Below the flow is below the absolute children that stay above it, too.
        return Set(under.filter { box in above.allSatisfy { isAbove($0, box) } }.map(\.element.id))
    }

    private static func isAbove(_ a: (offset: Int, element: IRComponent), _ b: (offset: Int, element: IRComponent)) -> Bool {
        let (upper, lower) = (level(a.element), level(b.element))
        return upper > lower || upper == lower && a.offset > b.offset
    }

    private static func isPositioned(_ box: IRComponent, _ item: Bool) -> Bool {
        ["RELATIVE", "STICKY"].contains(keyword(box.properties, "Position"))
            || item && box.properties.contains { $0.type == "ZIndex" && ValueExtractors.normalize(ValueExtractors.extractKeyword($0.data)) != "AUTO" }
    }

    private static func isNothing(_ box: IRComponent) -> Bool { keyword(box.properties, "Display") == "NONE" }

    private static func level(_ box: IRComponent) -> Double {
        Double(ItemPlacementExtractor.extract(from: box.properties).paint.zIndex ?? 0)
    }

    private static func keyword(_ properties: [IRProperty], _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == type }?.data))
    }
}

/// A layer between a box and what the later modifiers paint behind it.
struct UnderLayer: ViewModifier {
    let layer: Under?

    /// `reads`: a box in it stands at a static place (StaticPlace).
    struct Under {
        let content: StaticPlaceLayer
        let reads: Bool
    }

    @ViewBuilder func body(content: Content) -> some View {
        if let layer, layer.reads {
            content.backgroundPreferenceValue(StaticPlaceKey.self, alignment: .topLeading) { layer.content.view($0) }
        } else if let layer {
            content.background(alignment: .topLeading) { layer.content.content }
        } else {
            content
        }
    }
}
