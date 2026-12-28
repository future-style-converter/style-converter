//
//  FillsLine.swift
//  StyleEngine/layout — wave 60 (stretched-item-paints-at-its-own-height).
//
//  css-align-3 §6.1, css-flexbox-1 §9.4 step 11, css-grid-1 §6.2: an item with an
//  automatic height is as high as its line or its row. The height of a line of texts
//  is known only while the row is laid out, too late for the size the item PAINTS in;
//  the ground of a short card ended under its text.
//
//  So the item is told only THAT it fills: its box takes the height the row proposes
//  and is as high as its content when nothing is proposed, which is how the row
//  measures it. A column inside such a box has a definite height for its own items
//  (css-flexbox-1 §9.8), and so an item that grows there fills, too.
//
//  Twin: Modifier.fillMaxHeight under IntrinsicSize or a second measure on Compose.
//

import SwiftUI

private struct FillsLineKey: EnvironmentKey { static let defaultValue = false }

extension EnvironmentValues {
    /// Does the next box take the height its row proposes? Every parent writes it anew for its children.
    var fillsLine: Bool {
        get { self[FillsLineKey.self] }
        set { self[FillsLineKey.self] = newValue }
    }
}

/// Tells a grid which of its views take the height of their area.
struct FillsLineValue: LayoutValueKey { static let defaultValue = false }

enum FillsLine {

    /// Can this item be as high as its line? Not a picture, not one with a ratio, and not beside an `auto` margin.
    static func can(_ child: IRComponent, align: AlignmentKeyword) -> Bool {
        align == .stretch && !child.properties.contains { ["Height", "BlockSize", "AspectRatio", "WritingMode"].contains($0.type) }
            && !ReplacedImageContent.isCandidate(child)
            && UAWidgetsResolve.resolve(component: child, properties: child.properties) == nil
            && !["MarginTop", "MarginBottom"].contains { side in
                ValueExtractors.extractKeyword(child.properties.last { $0.type == side }?.data)?.lowercased() == "auto"
            }
    }

    /// Is an item of a wrapping column as wide as its line (css-flexbox-1 §9.4 step 11)? A text takes the width it is offered.
    static func across(_ child: IRComponent, _ parent: LayoutAggregate?) -> Bool {
        let own = ItemPlacementExtractor.extract(from: child.properties)
        let align = CSSFlexMath.resolvedAlign(self: own.flex.alignSelf, items: parent?.alignItems)
        let sized = child.properties.contains { ["Width", "InlineSize", "MaxWidth", "AspectRatio", "WritingMode"].contains($0.type) }
        return align == .stretch && !sized && child.children?.isEmpty != false
            && FlexAutoMargins.ends(FlexAutoMargins.sides(child.properties), horizontal: true, flipped: false).count == 0
    }

    /// Does an item of a column take a part of its spare height?
    static func grows(_ child: IRComponent) -> Bool {
        var flex = LayoutAggregate()
        FlexboxExtractor.extract(from: child.properties, into: &flex)
        return (flex.flexGrow ?? 0) > 0 && !child.properties.contains { $0.type == "AspectRatio" }
    }
}
