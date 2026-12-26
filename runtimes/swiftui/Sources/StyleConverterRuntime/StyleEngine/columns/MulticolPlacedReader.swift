//
//  MulticolPlacedReader.swift
//  StyleEngine/columns — wave 59 lane L1. From the document to the strip of
//  MulticolPlacedBoxes. The list of admitted properties is an ALLOW-list: what
//  nobody thought of keeps the old path. Compose twin: MulticolPlacedReader.kt.
//

import Foundation

struct MulticolPlacedReader {
    typealias Values = MulticolPlacedValues
    typealias Refused = MulticolPlacedBoxes.Refused
    typealias Placed = MulticolPlacedBoxes.Placed

    /// The padding box that `top: 0` and its like count from; `run`: how many spanners stand before it.
    private struct Holder { var start: Double, room: Double, line: Double, width: Double, run: Int }

    /// What a box knows of the boxes around it.
    private struct Around {
        /// The containing blocks of absolute and of fixed boxes; nil: outside the columns.
        var absolute: Holder?, fixed: Holder?
        /// Only plain blocks around it, so a spanner may split them (css-multicol-1 §6).
        var splits = true
        /// The box is a grid item.
        var isItem = false
        /// The containing block of an absolute box.
        func holder(_ v: Values) -> Holder? { v.word("Position") == "FIXED" ? fixed : absolute }
    }

    private static let sides = ["Top", "Right", "Bottom", "Left"]
    private static let logicalBorders: Set<String> = Set(["Block", "Inline"].flatMap { axis in
        ["Start", "End"].flatMap { edge in ["Width", "Style", "Color"].map { "Border" + axis + edge + $0 } }
    })
    /// What a piece paints.
    static let paint: Set<String> = Set(sides.flatMap { side in
        ["Width", "Style", "Color"].map { "Border" + side + $0 }
    }).union(["BackgroundColor", "BackgroundImage", "Color"])

    /// Values that change nothing about a box without text.
    private static let inert: Set<String> = [
        "FontSize", "FontFamily", "FontWeight", "FontStyle", "LineHeight", "TextAlign", "WhiteSpace",
        "AnchorName", "PositionAnchor"]
    private static let known: Set<String> = paint.union(inert).union(logicalBorders)
        .union(sides).union(sides.flatMap { ["Padding" + $0, "Margin" + $0] })
        .union(["Width", "Height", "InlineSize", "BlockSize", "BoxSizing", "Display", "Position", "Transform",
                "OverflowX", "OverflowY", "WritingMode", "ColumnSpan", "ZIndex"])
    private static let container: Set<String> = known.union(["ColumnCount", "ColumnGap", "RowGap", "ColumnFill"])
    /// Self-alignment is used up when an absolute box has px insets and a px size.
    private static let absoluteOnly: Set<String> = ["AlignSelf", "JustifySelf"]
    /// `font-size: medium`.
    private static let defaultFontPx = 16.0

    private let axes: MulticolPlacedBoxes.Axes
    private var spanners: [MulticolPlacedBoxes.Spanner] = []
    private var bands: [ClosedRange<Double>] = []
    private var overflows = false
    private var runs = MulticolPlacedRuns()

    private init(axes: MulticolPlacedBoxes.Axes) { self.axes = axes }

    /// Is an absolute box below `box`? One directly in the container hangs on a box outside the columns.
    static func holdsAbsolute(_ box: IRComponent) -> Bool {
        (box.children ?? []).contains { Values($0.properties).isAbsolute || holdsAbsolute($0) }
    }

    /// An absolute block whose lines run vertically, with content in flow. Its
    /// blocks go across (css-writing-modes-4 §3.1): the strip of ONE column, and
    /// the runtime's own block flow does not turn it (anchor-position-multicol-008).
    static func isAbsoluteVerticalBlock(_ box: IRComponent, _ inherited: [IRProperty]) -> Bool {
        let v = Values(box.properties)
        guard v.isAbsolute, !v.has("ColumnCount"), !v.has("ColumnWidth") else { return false }
        let mode = v.word("WritingMode") ?? Values(inherited).word("WritingMode")
        guard mode == "VERTICAL_RL" || mode == "VERTICAL_LR" else { return false }
        return (box.children ?? []).contains { !Values($0.properties).isAbsolute }
    }

    static func strip(of container: IRComponent, inherited: [IRProperty]) throws -> MulticolPlacedBoxes.Strip {
        let v = Values(container.properties)
        if let odd = v.types.subtracting(Self.container).sorted().first { throw Refused(reason: "container: \(odd)") }
        try plain(container, v)
        let outer = Values(inherited)
        var axes = MulticolPlacedBoxes.Axes()
        switch v.word("WritingMode") ?? outer.word("WritingMode") {
        case nil, "HORIZONTAL_TB": break
        case "VERTICAL_LR": axes.vertical = true
        case "VERTICAL_RL": axes.vertical = true; axes.reversed = true
        default: throw Refused(reason: "container: writing mode")
        }
        if (v.word("Direction") ?? outer.word("Direction") ?? "LTR") != "LTR" { throw Refused(reason: "container: direction") }
        // Without columns the box is one column that never breaks.
        let single = !v.has("ColumnCount")
        guard let count = single ? 1 : v.data("ColumnCount")?.doubleValue, count >= 1 else {
            throw Refused(reason: "no column-count")
        }
        guard let room = try v.px(axes.blockSize), let line = try v.px(axes.lineSize) else {
            throw Refused(reason: "container: size")
        }
        // `normal` is 1em in a multicol container (css-align-3 §8).
        let em = try v.px("FontSize") ?? outer.px("FontSize") ?? defaultFontPx
        var strip = MulticolPlacedBoxes.Strip(axes: axes, roomPx: room, linePx: line, count: Int(count.rounded()),
                                              gapPx: try v.px("ColumnGap") ?? em, fillAuto: single || v.word("ColumnFill") == "AUTO",
                                              breaks: !single)
        var reader = MulticolPlacedReader(axes: axes)
        // An absolute child of the container is not in its columns: the overlay path draws it.
        for child in container.children ?? [] {
            let w = Values(child.properties)
            if try w.isAbsolute || reader.spans(child, Around(), at: strip.lengthPx) { continue }
            let laid = try reader.box(child, start: strip.lengthPx, line: 0, width: strip.columnPx, Around())
            strip.lengthPx += laid.size
            if w.isPositioned { strip.above += laid.flow } else { strip.flow += laid.flow }
            strip.above += laid.above
        }
        if single && (strip.lengthPx > room + 1e-6 || !reader.spanners.isEmpty || !strip.above.isEmpty) {
            throw Refused(reason: "more than one plain column")
        }
        strip.spanners = reader.spanners
        strip.bands = reader.bands
        try reader.runs.check(reader.spanners.map(\.at))
        // Content out of a box of a declared height: known where nothing is balanced.
        if reader.overflows && (!strip.fillAuto || !strip.spanners.isEmpty) { throw Refused(reason: "overflow") }
        return strip
    }

    /// Nothing generated, conditional, clipped or written.
    private static func plain(_ c: IRComponent, _ v: Values, displays: [String?] = [nil, "BLOCK"]) throws {
        let generated = c.pseudos != nil || c.meta?.markerText != nil || c.meta?.decorations?.isEmpty == false
        let conditional = c.selectors?.isEmpty == false || c.media?.isEmpty == false
        let written = c.meta?.runs != nil || c.text?.allSatisfy(\.isWhitespace) == false
        if generated || conditional || written || c.meta?.attrs != nil {
            throw Refused(reason: "\(c.name): text or generated")
        }
        guard displays.contains(v.word("Display")) else { throw Refused(reason: "\(c.name): display") }
        guard [nil, "CONTENT_BOX"].contains(v.word("BoxSizing")) else { throw Refused(reason: "\(c.name): box-sizing") }
        for type in ["OverflowX", "OverflowY"] where ![nil, "VISIBLE"].contains(v.word(type)) {
            throw Refused(reason: "\(c.name): overflow")
        }
        // A logical border is known when the four physical ones say the same (a browser's computed values).
        if !v.types.isDisjoint(with: logicalBorders), sides.contains(where: { !v.has("Border\($0)Width") }) {
            throw Refused(reason: "\(c.name): logical border")
        }
    }

    private typealias Laid = (size: Double, flow: [Placed], above: [Placed])

    /// `c` with its content. `start` and `line` are the corner of its margin box
    /// in flow, or the static place of an absolute box; `width` is the room it has.
    private mutating func box(_ c: IRComponent, start: Double, line: Double, width: Double, _ around: Around) throws -> Laid {
        let v = Values(c.properties)
        let isGrid = v.word("Display") == "GRID"
        var known = Self.known
        if v.isAbsolute { known.formUnion(Self.absoluteOnly) }
        if isGrid { known.formUnion(MulticolPlacedGrid.container) }
        if around.isItem { known.formUnion(MulticolPlacedGrid.item) }
        if let odd = v.types.subtracting(known).sorted().first { throw Refused(reason: "\(c.name): \(odd)") }
        try Self.plain(c, v, displays: [nil, "BLOCK", "GRID"])
        if v.has("WritingMode"), v.word("WritingMode") != axes.word { throw Refused(reason: "\(c.name): writing mode") }
        if v.has("ZIndex"), v.word("ZIndex") != "AUTO" { throw Refused(reason: "\(c.name): z-index") }
        if !v.transformIsIdentity() { throw Refused(reason: "\(c.name): transform") }

        let size = try blockPx(c, v)
        let own = try lineSize(v) ?? (v.isAbsolute ? nil : width - v.bandsPx(axes.lineStart, axes.lineEnd)
            - (v.px("Margin" + axes.lineStart) ?? 0) - (v.px("Margin" + axes.lineEnd) ?? 0))
        guard let own, own >= 0 else { throw Refused(reason: "\(c.name): width") }
        let blockBands = try v.bandsPx(axes.blockStart, axes.blockEnd)
        let full = size + blockBands
        let fullWidth = try own + v.bandsPx(axes.lineStart, axes.lineEnd)
        let at = try corner(c, v, start: start, line: line, full: full, width: fullWidth, around)
        if at.start < -1e-6 { throw Refused(reason: "\(c.name): above the first column") }
        if v.isAbsolute, let first = around.holder(v)?.run {
            runs.hang(c.name, from: at.start, to: at.start + full, in: first...spanners.count)
        }

        var flow: [Placed] = [], above: [Placed] = []
        let bordered = try Self.sides.contains { try v.borderPx($0) > 0 }
        if v.has("BackgroundColor") || v.has("BackgroundImage") || bordered {
            flow.append(Placed(component: c, start: at.start, end: at.start + full, line: at.line, width: fullWidth))
        }
        let lead = try v.bandPx(axes.blockStart), innerLine = try at.line + v.bandPx(axes.lineStart)
        let children = (c.children ?? []).filter { $0.meta?.sourceTag != "br" }   // a line without ink
        if blockBands > 0 && !children.isEmpty {
            bands.append(at.start...(at.start + lead))
            bands.append((at.start + lead + size)...(at.start + full))
        }
        var inside = around
        inside.isItem = isGrid
        inside.splits = around.splits && blockBands == 0 && !v.isAbsolute && !isGrid
        let holder = try Holder(start: at.start + v.borderPx(axes.blockStart),
                                room: full - v.borderPx(axes.blockStart) - v.borderPx(axes.blockEnd),
                                line: at.line + v.borderPx(axes.lineStart),
                                width: fullWidth - v.borderPx(axes.lineStart) - v.borderPx(axes.lineEnd), run: spanners.count)
        if v.isPositioned { inside.absolute = holder }
        if v.isTransformed { inside.fixed = holder }

        if isGrid && (axes.vertical || blockBands > 0) { throw Refused(reason: "\(c.name): this grid") }
        let cells = isGrid ? try MulticolPlacedGrid.cells(v, children) : []
        var next = at.start + lead
        let spannersBefore = spanners.count
        for (index, child) in children.enumerated() {
            var laid: Laid
            if isGrid {
                // An absolute item hangs on its area (css-grid-1 §9).
                let cell = cells[index]
                let area = Holder(start: at.start + cell.y, room: cell.height, line: innerLine + cell.x,
                                  width: cell.width, run: holder.run)
                var placed = inside
                if v.isPositioned { placed.absolute = area }
                if v.isTransformed { placed.fixed = area }
                laid = try box(child, start: area.start, line: area.line, width: cell.width, placed)
            } else {
                if try spans(child, inside, at: next) { continue }
                laid = try box(child, start: next, line: innerLine, width: own, inside)
                next += laid.size
            }
            if Values(child.properties).isPositioned {
                above += laid.flow + laid.above
            } else {
                flow += laid.flow
                above += laid.above
            }
        }
        let spare = at.start + lead + size - next
        if spare < -1e-6 { overflows = true }
        // Whether a spanner counts for a declared height is not known here.
        if spanners.count > spannersBefore && abs(spare) > 1e-6 { throw Refused(reason: "\(c.name): height around a spanner") }
        return (v.isAbsolute ? 0 : full, flow, above)
    }

    /// The corner of the border box.
    private func corner(_ c: IRComponent, _ v: Values, start: Double, line: Double, full: Double, width: Double,
                        _ around: Around) throws -> (start: Double, line: Double) {
        let before = try v.px("Margin" + axes.blockStart) ?? 0, after = try v.px("Margin" + axes.blockEnd) ?? 0
        let left = try v.px("Margin" + axes.lineStart) ?? 0, right = try v.px("Margin" + axes.lineEnd) ?? 0
        guard v.isAbsolute else {
            // Margins on the block axis collapse and are cut off at a column edge.
            if before != 0 || after != 0 { throw Refused(reason: "\(c.name): block margin") }
            switch v.word("Position") {
            case nil, "STATIC": break
            case "RELATIVE":
                // A moved box breaks at its flow place and paints at another.
                for side in Self.sides where try v.px(side) ?? 0 != 0 { throw Refused(reason: "\(c.name): moved") }
            default: throw Refused(reason: "\(c.name): position")
            }
            return (start, line + left)
        }
        guard let holder = around.holder(v) else {
            throw Refused(reason: "\(c.name): containing block outside the columns")
        }
        // CSS 2.1 §10.6.4: with a px size the start inset wins; without any the box stays at its static place.
        var at = (start: start + before, line: line + left)
        if let inset = try v.px(axes.blockStart) {
            at.start = holder.start + inset + before
        } else if let inset = try v.px(axes.blockEnd) {
            at.start = holder.start + holder.room - inset - after - full
        }
        if let inset = try v.px(axes.lineStart) {
            at.line = holder.line + inset + left
        } else if let inset = try v.px(axes.lineEnd) {
            at.line = holder.line + holder.width - inset - right - width
        }
        return at
    }

    private func lineSize(_ v: Values) throws -> Double? { try v.px(axes.lineSize) ?? v.px("InlineSize") }

    /// The content size on the block axis: declared, or what the children in flow take.
    private func blockPx(_ c: IRComponent, _ v: Values) throws -> Double {
        if let size = try v.px(axes.blockSize) ?? v.px("BlockSize") { return size }
        if v.isAbsolute || v.word("Display") == "GRID" { throw Refused(reason: "\(c.name): height") }
        return try (c.children ?? []).reduce(0) { sum, child in
            let w = Values(child.properties)
            if w.isAbsolute || w.word("ColumnSpan") == "ALL" { return sum }
            return try sum + blockPx(child, w) + w.bandsPx(axes.blockStart, axes.blockEnd)
        }
    }

    /// Takes `c` when it is a spanner (css-multicol-1 §6). It stands between the
    /// columns, so it has no place in the strip.
    private mutating func spans(_ c: IRComponent, _ around: Around, at: Double) throws -> Bool {
        let v = Values(c.properties)
        guard v.word("ColumnSpan") == "ALL", !v.isAbsolute else { return false }
        if let odd = v.types.subtracting(Self.known).sorted().first { throw Refused(reason: "\(c.name): \(odd)") }
        try Self.plain(c, v)
        let margins = try Self.sides.contains { try v.px("Margin" + $0) ?? 0 != 0 }
        guard around.splits, c.children?.isEmpty != false, !v.isPositioned, !margins,
              let size = try v.px(axes.blockSize), let width = try v.px(axes.lineSize) else {
            throw Refused(reason: "\(c.name): this spanner")
        }
        spanners.append(.init(component: c, at: at, size: try size + v.bandsPx(axes.blockStart, axes.blockEnd),
                              width: try width + v.bandsPx(axes.lineStart, axes.lineEnd)))
        return true
    }
}
