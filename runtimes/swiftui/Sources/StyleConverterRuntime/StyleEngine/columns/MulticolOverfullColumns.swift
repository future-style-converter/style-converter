//
//  MulticolOverfullColumns.swift
//  StyleEngine/columns — wave 56 repair R4.
//
//  A balanced multicol box whose content cannot fit in its columns at all.
//  Twin of the Compose MulticolOverfullColumns.kt, same test rows.
//
//  The defect: css-view-transitions fragmented-during-transition-skips,
//  `columns: 2; height: 500px` around a 950px and a 200px box. `column-fill`
//  is `balance`, so MulticolSlicePlan.run declined and the boxes were placed
//  whole: the first ran out below column one, the second stood at the top of
//  column two.
//
//  The rule: css-multicol-1 §7.1 keeps balanced columns as short as it can,
//  but a definite height H caps them. Content taller than N columns of H
//  leaves no shorter column to choose: every column is H tall, exactly as
//  under `column-fill: auto`, and the rest goes to extra columns in the
//  inline direction (§8.2).
//
//  The scope: only runs of plain empty blocks. In content with lines, borders
//  or inner boxes the browser picks among break points and may leave a column
//  short, which equal slices cannot show. A plain block has nothing to keep
//  whole, so it is cut where the column ends (css-break-3 §4.4 and §5.4).
//

// Namespacing enum — all members static + pure (MulticolMath pattern).
enum MulticolOverfullColumns {

    /// Above this many columns one clone per column costs more than the
    /// picture is worth.
    private static let maxColumns = 64.0

    /// The number of columns the content needs at full height, overflow
    /// columns included, or nil when it fits (then balance has a real choice
    /// to make) or when there is no usable height.
    static func columnCount(heightsPx: [Double], columnBlockSizePx: Double, usedCount: Int) -> Int? {
        // Without a height nothing caps the columns; one column just overflows.
        guard columnBlockSizePx > 0, usedCount > 1 else { return nil }
        let total = heightsPx.reduce(0) { $0 + max(0, $1) }
        // Content that fits exactly keeps its present layout.
        guard total > Double(usedCount) * columnBlockSizePx else { return nil }
        // ceil(T / H): one column per started band of the run.
        let needed = (total / columnBlockSizePx).rounded(.up)
        return needed > maxColumns ? nil : Int(needed)
    }

    /// The px height of an in-flow block with nothing inside and no border,
    /// padding or margin, or nil for any other box. An ALLOW-list: a property
    /// nobody thought of (break-inside, contain, float, transform …) is nil.
    static func plainBlockHeightPx(_ component: IRComponent) -> Double? {
        guard component.children?.isEmpty ?? true, component.text?.isEmpty ?? true,
              component.pseudos == nil,
              // A tag marks an element that is not a plain div: an image or a
              // form control may never be cut (css-break-3 §2, monolithic).
              component.meta?.sourceTag == nil,
              // `ws-after` only says that white space followed the element.
              component.meta?.role == nil || component.meta?.role == "ws-after",
              component.properties.allSatisfy(allowed)
        else { return nil }
        // The last declaration wins, as in every extractor.
        return component.properties.last { $0.type == "Height" }.flatMap(px)
    }

    /// One declaration of a plain block: paint only, or an initial value.
    private static func allowed(_ property: IRProperty) -> Bool {
        switch property.type {
        // A width, and paint. A name for view transitions lays nothing out.
        case "Width", "BoxSizing", "BackgroundColor", "Color", "ViewTransitionName",
             "BorderTopColor", "BorderRightColor", "BorderBottomColor", "BorderLeftColor":
            return true
        // A resolved px height; keywords and percentages need layout.
        case "Height":
            guard case .object(let value) = property.data else { return false }
            return value["type"]?.stringValue == "length" && px(property) != nil
        // The extractor writes the initial values out on settled pages.
        case "Position": return keyword(property) == "STATIC"
        case "Display": return keyword(property) == "BLOCK"
        case "OverflowX", "OverflowY": return keyword(property) == "VISIBLE"
        // Only `none` keeps a used border width at 0 (CSS 2.1 §8.5.3).
        case "BorderTopStyle", "BorderRightStyle", "BorderBottomStyle", "BorderLeftStyle":
            return keyword(property) == "NONE"
        // The box edges; all must be 0px.
        case "MarginTop", "MarginRight", "MarginBottom", "MarginLeft",
             "PaddingTop", "PaddingRight", "PaddingBottom", "PaddingLeft",
             "BorderTopWidth", "BorderRightWidth", "BorderBottomWidth", "BorderLeftWidth":
            return px(property) == 0
        default:
            return false
        }
    }

    /// The px of a length, or nil.
    private static func px(_ property: IRProperty) -> Double? {
        guard case .object(let value) = property.data else { return nil }
        return value["px"]?.doubleValue
    }

    /// The upper-case keyword of a keyword value.
    private static func keyword(_ property: IRProperty) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(property.data))
    }
}
