//
//  MulticolNestedRows.swift
//  StyleEngine/columns — wave 58 lane L3 (U1-nested-rows).
//
//  A multicol container INSIDE the column of another one. css-break-3 §3:
//  the inner columns are fragmentainers nested in the outer ones, so an inner
//  column can never be taller than what is left of the outer column it starts
//  in. Where an outer column edge cuts the inner container, the inner columns
//  therefore come in ROWS: the first row is as tall as the rest of the outer
//  column, every following row as tall as an outer column, and each row holds
//  the used count of inner columns (css-multicol-1 §2).
//
//  Before this file the inner container always made columns of its own full
//  height, and the outer slice then cut each of them in two: content that
//  belongs in the inner SECOND column showed below the first one
//  (css-anchor-position/anchor-position-multicol-nested-001).
//
//  Pure: the outer side proves where its edges fall (`cuts`), the inner side
//  turns that into windows (`rows`). The renderer's call sites are in
//  MulticolNestedRowsPlan.swift; the Compose twin is columns/MulticolNestedRows.kt
//  with MulticolNestedProof.kt.
//

// CoreGraphics for the CGFloat fields of the fragment plan.
import CoreGraphics

// Namespacing enum — all members static + pure (MulticolMath pattern).
enum MulticolNestedRows {

    /// Where the outer column edges fall inside one inner container.
    struct Cuts: Equatable {
        /// From the inner content top to the first outer edge below it.
        let firstRowPx: Double
        /// The outer column height: the height of every later row.
        let rowPx: Double
    }

    /// One inner column: which band of the inner content strip it shows.
    struct Window: Equatable {
        /// 0-based place in its row.
        let column: Int
        /// How much of the strip the columns before it have shown.
        let consumedPx: Double
    }

    /// One row of inner columns (one piece of the inner container).
    struct Row: Equatable {
        /// 0-based, top to bottom in the unbroken inner box.
        let index: Int
        /// The height of the row and of every column in it.
        let heightPx: Double
        let windows: [Window]
    }

    /// A safety cap on rows and on overflow columns: a plan is geometry, not
    /// a place to loop on a degenerate height.
    private static let limit = 64

    /// The inner containers under `child` that an outer column edge cuts,
    /// by id. `child` is the outer container's only in-flow child, so its
    /// border-box top is the top of the outer strip.
    ///
    /// Only proven places count: a box whose offset from the strip top is
    /// not known from px heights gets no entry and keeps its old render.
    static func cuts(in child: IRComponent, columnHeightPx: Double) -> [String: Cuts] {
        // A top margin would move the strip start (CSS 2.1 §8.3.1): refused.
        guard columnHeightPx > 0, marginsAreZero(child) else { return [:] }
        var found: [String: Cuts] = [:]
        walk(child, topPx: 0, columnHeightPx: columnHeightPx, into: &found)
        return found
    }

    /// The rows of an inner container with `cuts`, or nil when the content
    /// height is not known.
    ///
    /// - Parameters:
    ///   - innerHeightPx: the inner container's definite content height.
    ///   - contentPx: the height of the inner content strip.
    ///   - columnCount: the inner used column count (css-multicol-1 §3).
    static func rows(cuts: Cuts, innerHeightPx: Double, contentPx: Double, columnCount: Int) -> [Row] {
        var rows: [Row] = []
        var consumedPx = 0.0
        var leftPx = innerHeightPx
        var rowPx = min(cuts.firstRowPx, leftPx)
        while consumedPx < contentPx, leftPx > 0, rowPx > 0, rows.count < limit {
            // The piece that ends the inner box keeps what is left over in
            // overflow columns (css-multicol-1 §8.2); every other piece
            // continues in the next outer column.
            let endsBox = leftPx - rowPx <= 0
            var windows: [Window] = []
            while consumedPx < contentPx,
                  windows.count < columnCount || (endsBox && windows.count < limit) {
                windows.append(Window(column: windows.count, consumedPx: consumedPx))
                consumedPx += rowPx
            }
            rows.append(Row(index: rows.count, heightPx: rowPx, windows: windows))
            leftPx -= rowPx
            rowPx = min(cuts.rowPx, leftPx)
        }
        return rows
    }

    /// The border-box height of `box` when px values prove it, or nil.
    static func flowHeightPx(_ box: IRComponent) -> Double? {
        // Only a plain block stacks at a known place: margins collapse
        // (CSS 2.1 §8.3.1), floats and other displays have their own rules,
        // min/max sizes and generated boxes change the height.
        guard isPlainBlock(box), marginsAreZero(box), let band = bandsPx(box) else { return nil }
        if declares(box, "Height") {
            // A first child's top margin leaves through a zero top band and
            // moves this box (CSS 2.1 §8.3.1): its place is not proven then.
            guard let height = px(box, "Height"), !leadingMarginEscapes(box) else { return nil }
            // css-sizing-3 §3: a border-box height already holds the bands.
            let borderBox = keyword(box, "BoxSizing") == "BORDER_BOX"
            return borderBox ? height : height + band.top + band.bottom
        }
        // Auto height: the in-flow children stacked; text needs a layout.
        guard box.text?.isEmpty != false else { return nil }
        var sumPx = band.top + band.bottom
        for child in box.children ?? [] where !isOutOfFlow(child) {
            guard let flow = flowHeightPx(child) else { return nil }
            sumPx += flow
        }
        return sumPx
    }

    /// Properties that make the height or the place of a box unknown here.
    private static let refused: Set<String> = [
        "Float", "MinHeight", "MaxHeight", "BlockSize", "AspectRatio", "Transform", "WritingMode",
    ]

    /// A block box of the document alone: no other display (the items of a
    /// flex row or a grid do not stack), no generated box, no refused property.
    private static func isPlainBlock(_ box: IRComponent) -> Bool {
        let display = keyword(box, "Display")
        guard display == nil || display == "BLOCK", box.pseudos == nil else { return false }
        return !box.properties.contains(where: { refused.contains($0.type) })
    }

    /// True when a top margin inside `box` may collapse through its top edge
    /// (CSS 2.1 §8.3.1: no border or padding between them), or when that
    /// cannot be told. Asked for boxes of declared height only: an auto-height
    /// box already requires every in-flow child to be margin-free.
    private static func leadingMarginEscapes(_ box: IRComponent) -> Bool {
        // A multicol container is a formatting context of its own
        // (css-multicol-1 §2): margins stay inside.
        if isMulticol(box) { return false }
        guard let band = bandsPx(box) else { return true }
        if band.top > 0 { return false }
        guard let first = (box.children ?? []).first(where: { !isOutOfFlow($0) }) else { return false }
        // A float is not in the flow and the box after it may get clearance:
        // not told here.
        if declares(first, "Float") || !marginsAreZero(first) { return true }
        return leadingMarginEscapes(first)
    }

    /// Records the inner containers under `box`, whose border box starts at
    /// `topPx` of the outer strip.
    private static func walk(_ box: IRComponent, topPx: Double, columnHeightPx: Double,
                             into found: inout [String: Cuts]) {
        // The children stack from the content top only in a plain block
        // without text of its own (a line box would come first).
        guard isPlainBlock(box), box.text?.isEmpty != false, let band = bandsPx(box) else { return }
        // A relative box moved by `top` paints away from its flow place.
        if keyword(box, "Position") == "RELATIVE", declares(box, "Top"), px(box, "Top") != 0 { return }
        var stackPx = topPx + band.top
        for child in box.children ?? [] {
            var childTopPx = stackPx
            if isOutOfFlow(child) {
                // `fixed` follows the viewport, not the strip.
                guard keyword(child, "Position") == "ABSOLUTE" else { continue }
                if let top = px(child, "Top"), isPositioned(box) {
                    // CSS 2.1 §10.6.4: `top` counts from the padding edge.
                    childTopPx = topPx + band.borderTop + top
                } else if declares(child, "Top") || declares(child, "Bottom") {
                    // Placed by a box further up, or from the bottom edge.
                    continue
                }
                // Else its static place: where the flow stands now.
            }
            if isMulticol(child) {
                record(child, topPx: childTopPx, columnHeightPx: columnHeightPx, into: &found)
            } else if marginsAreZero(child) {
                // A vertical margin moves everything inside (and may
                // collapse, CSS 2.1 §8.3.1): nothing in there is proven.
                walk(child, topPx: childTopPx, columnHeightPx: columnHeightPx, into: &found)
            }
            if !isOutOfFlow(child) {
                // Without this height nothing below has a proven place.
                guard let flow = flowHeightPx(child) else { return }
                stackPx += flow
            }
        }
    }

    /// Adds `inner` when an outer edge falls inside its content box.
    private static func record(_ inner: IRComponent, topPx: Double, columnHeightPx: Double,
                               into found: inout [String: Cuts]) {
        guard isPlainBlock(inner), let band = bandsPx(inner), let height = px(inner, "Height"),
              marginsAreZero(inner), keyword(inner, "BoxSizing") != "BORDER_BOX" else { return }
        let contentTopPx = topPx + band.top
        let intoColumnPx = contentTopPx.truncatingRemainder(dividingBy: columnHeightPx)
        let firstRowPx = columnHeightPx - intoColumnPx
        // It fits in what is left of its outer column: not cut, no rows.
        guard firstRowPx < height else { return }
        found[inner.id] = Cuts(firstRowPx: firstRowPx, rowPx: columnHeightPx)
    }

    /// Border and padding above and below the content (px only), and the
    /// top border alone; nil for a padding that is not a px value.
    private static func bandsPx(_ box: IRComponent) -> (top: Double, bottom: Double, borderTop: Double)? {
        // USED border widths: a side without a style is 0 (CSS 2.1 §8.5.3).
        let border = BorderSideExtractor.extract(from: box.properties)
        let borderTop = border?.top.hasBorder == true ? Double(border?.top.effectiveWidth ?? 0) : 0
        let borderBottom = border?.bottom.hasBorder == true ? Double(border?.bottom.effectiveWidth ?? 0) : 0
        // The logical paddings are not resolved here: such a box is refused.
        guard !declaresLogical(box, "Padding"), let top = pxOrZero(box, "PaddingTop"),
              let bottom = pxOrZero(box, "PaddingBottom")
        else { return nil }
        return (borderTop + top, borderBottom + bottom, borderTop)
    }

    /// No vertical margin (absent or 0px): nothing to collapse or to add.
    /// A box with a logical margin (margin-block-*, margin-inline-*) is
    /// refused: which side it lands on is not resolved here.
    private static func marginsAreZero(_ box: IRComponent) -> Bool {
        guard !declaresLogical(box, "Margin") else { return false }
        return pxOrZero(box, "MarginTop") == 0 && pxOrZero(box, "MarginBottom") == 0
    }

    /// True for any flow-relative spelling of `family` ("Margin", "Padding"):
    /// MarginBlockStart, PaddingInlineEnd, the two-value shorthands. The
    /// logical BORDER sides need no refusal: BorderSideExtractor resolves them.
    private static func declaresLogical(_ box: IRComponent, _ family: String) -> Bool {
        box.properties.contains {
            $0.type.hasPrefix(family + "Block") || $0.type.hasPrefix(family + "Inline")
        }
    }

    private static func isMulticol(_ box: IRComponent) -> Bool {
        // css-multicol-1 §2: a count or a width that is not `auto`.
        box.properties.contains { ($0.type == "ColumnCount" || $0.type == "ColumnWidth")
            && $0.data.stringValue?.uppercased() != "AUTO" }
    }

    private static func isOutOfFlow(_ box: IRComponent) -> Bool {
        let position = keyword(box, "Position")
        return position == "ABSOLUTE" || position == "FIXED"
    }

    private static func isPositioned(_ box: IRComponent) -> Bool {
        let position = keyword(box, "Position")
        return position != nil && position != "STATIC"
    }

    /// The upper-case keyword of the last declaration, or nil.
    private static func keyword(_ box: IRComponent, _ type: String) -> String? {
        box.properties.last { $0.type == type }?.data.stringValue?.uppercased()
    }

    private static func declares(_ box: IRComponent, _ type: String) -> Bool {
        box.properties.contains { $0.type == type }
    }

    /// The px of the last declaration, or nil (absent, or another unit).
    private static func px(_ box: IRComponent, _ type: String) -> Double? {
        box.properties.last { $0.type == type }?.data["px"]?.doubleValue
    }

    /// 0 when absent (the CSS initial value), nil when not a px value.
    private static func pxOrZero(_ box: IRComponent, _ type: String) -> Double? {
        declares(box, type) ? px(box, type) : 0
    }
}
