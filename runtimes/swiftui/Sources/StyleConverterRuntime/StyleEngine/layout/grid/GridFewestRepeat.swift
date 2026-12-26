//
//  GridFewestRepeat.swift
//  StyleEngine/layout/grid — wave 59 (lane L8, U6).
//
//  `repeat(auto-fill, <px tracks>)` in a box that takes its width from its content.
//
//  css-grid-2 §7.2.3.2: without a definite width or maximum the tracks repeat the
//  fewest times that reach the minimum width, and at least once. So the width a
//  `fit-content` box gets from such a grid is known before layout: one repetition,
//  when that covers the grid's `min-width`. Both grid layouts read the repeat only
//  where a width is given, so the grid of css-values/calc-size/calc-size-grid-repeat
//  was as wide as its `min-width`.
//
//  One rewrite: the tracks once, and the width they make. A px maximum and a minimum
//  of more than one repetition are left alone. Twin: Compose GridFewestRepeat.kt.
//

import Foundation

enum GridFewestRepeat {

    /// `box` with its only child, such a grid, written out, or `box` itself.
    static func resolve(_ box: IRComponent) -> IRComponent {
        guard let width = keyword(box, "Width"), contentWidths.contains(width), (box.text ?? "").isEmpty,
              let kids = box.children, kids.count == 1, let grid = once(kids[0]) else { return box }
        return box.withChildren([grid])
    }

    private static func once(_ grid: IRComponent) -> IRComponent? {
        guard keyword(grid, "Display") == "GRID", (grid.selectors ?? []).isEmpty, (grid.media ?? []).isEmpty,
              !grid.properties.contains(where: { bails.contains($0.type) || $0.type.hasPrefix("Border") }),
              case .array(let list)? = data(grid, "GridTemplateColumns"), list.count == 1,
              case .object(let one) = list[0], one["repeat"]?.stringValue == "auto-fill",
              case .array(let tracks)? = one["tracks"], !tracks.isEmpty else { return nil }
        var content: CGFloat = 0
        for track in tracks {
            guard case .object(let o) = track, let px = o["px"]?.doubleValue else { return nil }
            content += CGFloat(px)
        }
        if tracks.count > 1 { content += (px(grid, "ColumnGap") ?? 0) * CGFloat(tracks.count - 1) }
        // Padding belongs to a border-box width and stands outside a content-box one.
        let padding = (px(grid, "PaddingLeft") ?? 0) + (px(grid, "PaddingRight") ?? 0)
        let width = keyword(grid, "BoxSizing") == "BORDER_BOX" ? content + padding : content
        if data(grid, "MinWidth") != nil {
            guard let least = px(grid, "MinWidth"), least <= width else { return nil }
        }
        guard liftsNothing(data(grid, "MaxWidth")) else { return nil }
        var kept = grid.properties.filter { $0.type != "GridTemplateColumns" && $0.type != "MaxWidth" }
        kept.append(IRProperty(type: "GridTemplateColumns", data: .array(tracks)))
        kept.append(IRProperty(type: "Width", data: .object(["type": .string("length"), "px": .double(Double(width))])))
        return grid.withProperties(kept)
    }

    /// No maximum, or a calc-size() of a content width that is at least this width:
    /// it cannot be resolved while the content width is measured, and then does not bind.
    private static func liftsNothing(_ max: IRValue?) -> Bool {
        guard let max else { return true }
        guard case .object(let o) = max, o["type"]?.stringValue == "calc-size",
              let basis = o["basis"]?.stringValue else { return false }
        return ["min-content", "max-content", "fit-content"].contains(basis)
            && (o["factor"]?.doubleValue ?? 0) >= 1 && (o["offsetPx"]?.doubleValue ?? -1) >= 0
    }

    private static func data(_ c: IRComponent, _ type: String) -> IRValue? { c.properties.last { $0.type == type }?.data }

    private static func px(_ c: IRComponent, _ type: String) -> CGFloat? {
        guard case .object(let o)? = data(c, type), let v = o["px"]?.doubleValue else { return nil }
        return CGFloat(v)
    }

    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        ValueExtractors.extractKeyword(data(c, type))?.uppercased().replacingOccurrences(of: "-", with: "_")
    }

    private static let contentWidths: Set<String> = ["FIT_CONTENT", "MIN_CONTENT", "MAX_CONTENT"]

    /// Another width, another axis, or a place outside the flow.
    private static let bails: Set<String> = [
        "Width", "InlineSize", "MinInlineSize", "MaxInlineSize", "WritingMode", "AspectRatio",
        "Position", "Float", "MarginLeft", "MarginRight", "MarginInlineStart", "MarginInlineEnd",
        "PaddingInlineStart", "PaddingInlineEnd", "Gap", "JustifySelf",
    ]
}
