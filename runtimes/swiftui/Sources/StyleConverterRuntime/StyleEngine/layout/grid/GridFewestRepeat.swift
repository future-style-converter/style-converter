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
//  A px `min-width` of the box that is wider than that is the width the grid then has
//  to fill, and a definite width holds as many repetitions as fit. Any other minimum
//  or maximum of the box is not known here, and the grid is left alone.
//
//  One rewrite: the tracks, and the width they stand in. A px maximum and a minimum of
//  more than one repetition of the grid itself are left alone too. Twin: Compose
//  GridFewestRepeat.kt.
//

import Foundation

enum GridFewestRepeat {

    /// `box` with its only child, such a grid, written out, or `box` itself.
    static func resolve(_ box: IRComponent) -> IRComponent {
        guard let width = keyword(box, "Width"), contentWidths.contains(width), (box.text ?? "").isEmpty,
              let kids = box.children, kids.count == 1, let least = leastWidth(box),
              let grid = written(kids[0], least: least) else { return box }
        return box.withChildren([grid])
    }

    /// The content width the box has at least: 0 without a `min-width`, nil when it is not known here.
    private static func leastWidth(_ box: IRComponent) -> CGFloat? {
        if box.properties.contains(where: { boxBails.contains($0.type) }) { return nil }
        if data(box, "MinWidth") == nil { return 0 }
        // A border-box minimum holds the padding and the border as well.
        let banded = box.properties.contains { $0.type.hasPrefix("Padding") || $0.type.hasPrefix("Border") }
        if banded && keyword(box, "BoxSizing") == "BORDER_BOX" { return nil }
        return px(box, "MinWidth")
    }

    /// `grid` with its tracks and its width in px, `least` being the narrowest its box can be.
    private static func written(_ grid: IRComponent, least: CGFloat) -> IRComponent? {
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
        let gap: CGFloat = px(grid, "ColumnGap") ?? 0
        content += gap * CGFloat(tracks.count - 1)
        // Padding belongs to a border-box width and stands outside a content-box one.
        let padding = (px(grid, "PaddingLeft") ?? 0) + (px(grid, "PaddingRight") ?? 0)
        let inside: CGFloat = keyword(grid, "BoxSizing") == "BORDER_BOX" ? padding : 0
        // More room than one repetition: the box is as wide as its minimum, and the grid fills it.
        let fills = least > content + padding
        let room: CGFloat = least - padding
        let width: CGFloat = (fills ? room : content) + inside
        if data(grid, "MinWidth") != nil {
            guard let least = px(grid, "MinWidth"), least <= width else { return nil }
        }
        let limit = data(grid, "MaxWidth")
        if limit != nil && (fills || !liftsNothing(limit)) { return nil }
        // The largest number of repetitions that does not overflow; tracks of 0 px have
        // none, and a gap in another unit (a percentage) is not known here.
        let knownGap = data(grid, "ColumnGap") == nil || px(grid, "ColumnGap") != nil || keyword(grid, "ColumnGap") == "NORMAL"
        if fills && (content + gap <= 0 || !knownGap) { return nil }
        let times = fills ? max(1, Int((room + gap) / (content + gap))) : 1
        let columns = Array(repeating: tracks, count: times).flatMap { $0 }
        var kept = grid.properties.filter { $0.type != "GridTemplateColumns" && $0.type != "MaxWidth" }
        kept.append(IRProperty(type: "GridTemplateColumns", data: .array(columns)))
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

    /// Limits of the box that are not read here.
    private static let boxBails: Set<String> = ["InlineSize", "MinInlineSize", "MaxWidth", "MaxInlineSize"]

    /// Another width, another axis, or a place outside the flow.
    private static let bails: Set<String> = [
        "Width", "InlineSize", "MinInlineSize", "MaxInlineSize", "WritingMode", "AspectRatio",
        "Position", "Float", "MarginLeft", "MarginRight", "MarginInlineStart", "MarginInlineEnd",
        "PaddingInlineStart", "PaddingInlineEnd", "Gap", "JustifySelf",
    ]
}
