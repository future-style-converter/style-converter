//
//  MulticolInkExtent.swift
//  StyleEngine/columns — wave 56 lane L17 (U1-ios-slices).
//
//  How tall is a multicol child, when it does not say so itself?
//
//  iOS decides to fragment at COMPOSITION time (the renderer composes one
//  clone per column), so it needs the child's block-size before any layout
//  has run. Compose does not: its measure pass reads the laid-out height.
//  Until wave 56 the iOS side therefore gave up on every child without a
//  declared height, and css-break block-in-inline-001/002/003 painted one
//  400px strip down column one instead of four 100px slices.
//
//  This file PROVES the height from the IR for the plain shape where a proof
//  is possible: normal-flow boxes with px sizes, solid borders and px
//  padding. Everything else answers nil and keeps the old render — the list
//  of admitted properties is an ALLOW-list, so a property nobody thought
//  about can never slip through into a wrong height.
//

// CoreGraphics for CGFloat (the IR value helpers answer in it).
import CoreGraphics

// Namespacing enum — all members static + pure (MulticolMath pattern).
enum MulticolInkExtent {

    /// The two block-axis extents of one box, both from its border-box top.
    struct Extent: Equatable {
        /// The space the box takes in its parent's flow (its border box).
        let flowPx: Double
        /// How far down its paint reaches: `flowPx`, or more when a child
        /// overflows a declared height (block-in-inline-001: a 100px box
        /// holding 350px of children). Fragmentation follows the paint,
        /// because css-break-3 §4 breaks the overflow too.
        let inkPx: Double
        /// Where its paint starts: below 0 for a child placed above the box
        /// top, above 0 for a box moved down by `top`.
        var topPx: Double = 0
        /// A `position: relative` box in it is moved: it breaks at its flow
        /// place and paints at another, which one strip cannot show.
        var shifted = false
    }

    /// Properties that cannot change a box's block-axis geometry (paint,
    /// or line-breaking controls that only matter once there is text).
    private static let inert: Set<String> = [
        "BackgroundColor", "BackgroundImage", "Color", "Orphans", "Widows",
        "VerticalAlign", "PrintColorAdjust", "BoxDecorationBreak",
        // The spanner flag itself: the caller sequences spanners.
        "ColumnSpan",
    ]

    /// Properties read below through their own category's extractor.
    private static let measured: Set<String> = [
        "Width", "Height", "BoxSizing", "Display",
        "BorderTopWidth", "BorderRightWidth", "BorderBottomWidth", "BorderLeftWidth",
        "BorderTopStyle", "BorderRightStyle", "BorderBottomStyle", "BorderLeftStyle",
        "BorderTopColor", "BorderRightColor", "BorderBottomColor", "BorderLeftColor",
        "PaddingTop", "PaddingRight", "PaddingBottom", "PaddingLeft",
    ]

    /// The provable extent of `box`, or nil when any part is not provable.
    ///
    /// - Parameters:
    ///   - lineWidthPx: the width the box is offered (the column box for a
    ///     child of the container); its own width may narrow the lines more.
    ///   - fontSizePx: the inherited font size (a box that declares its own
    ///     is refused by the allow-list, so the inherited one is the used one).
    ///   - positioned: also admit relative boxes and the absolute boxes inside
    ///     them (MulticolPositioned has the rules).
    ///   - outOfFlow: `box` is such an absolute box, placed by its parent.
    static func extent(of box: IRComponent, lineWidthPx: Double, fontSizePx: Double,
                       positioned: Bool = false, outOfFlow: Bool = false) -> Extent? {
        // The allow-list — any other property (position, float, transform,
        // margin, overflow, min/max sizes, contain, breaks …) ends the proof.
        guard box.properties.allSatisfy({
            inert.contains($0.type) || measured.contains($0.type)
                || (positioned && MulticolPositioned.properties.contains($0.type))
        }) else { return nil }
        // How far a relative box paints from its flow place.
        guard let shiftPx = MulticolPositioned.shiftPx(of: box, outOfFlow: outOfFlow) else { return nil }
        // Generated content and forced line breaks add boxes the property
        // list does not show; both runtimes size a `<br>` specially.
        guard box.pseudos == nil, box.meta?.role != "line-break" else { return nil }
        // Only block-level flow stacks; an inline-block counts when it fills
        // its line (`width: 100%`), which makes it one block per line.
        guard stacksAsBlock(box) else { return nil }
        // The block-axis bands around the content (px only, nil otherwise).
        guard let bandsPx = bands(box.properties) else { return nil }
        let size = SizeExtractor.extract(from: box.properties)
        // The content height the box DECLARES, or nil when it is auto.
        var declaredPx: Double? = nil
        if let height = size.height {
            // em, %, calc() and keywords need a layout pass — refuse.
            guard let px = absolutePx(height) else { return nil }
            // css-sizing-3 §3: a border-box height already holds the bands.
            let contentBox = SizeApplierMath.effectiveBoxSizing(
                declared: size.boxSizing, wptCaptureMode: true) == .contentBox
            declaredPx = max(0, px - (contentBox ? 0 : bandsPx.top + bandsPx.bottom))
        }
        let children = box.children ?? []
        // What a line inside this box may use: its text and its children's.
        let innerPx = contentWidthPx(of: box, size: size, offeredPx: lineWidthPx)
        if box.text?.isEmpty == false {
            // Text height needs a text layout, except in the one shape where
            // it cannot matter: a declared height with room for the single
            // line the text certainly fits on (no glyph is wider than 1em
            // in the capture font; 2em is above every normal line height).
            guard children.isEmpty, let declaredPx, declaredPx >= 2 * fontSizePx,
                  Double(box.text?.count ?? 0) * fontSizePx <= innerPx else { return nil }
        }
        // CSS 2.1 §9.4.1: children stack flush (margins were refused above).
        var stackPx = 0.0, childInkPx = 0.0, childTopPx = 0.0, shifted = shiftPx != 0
        for child in children {
            let absolute = positioned && MulticolPositioned.isAbsolute(child)
            guard let c = extent(of: child, lineWidthPx: innerPx, fontSizePx: fontSizePx,
                                 positioned: positioned, outOfFlow: absolute)
            else { return nil }
            var startPx = stackPx
            if absolute {
                // Its own place, and no room in the flow (CSS 2.1 §9.6).
                guard let y = MulticolPositioned.startPx(of: child, in: box) else { return nil }
                startPx = y
            }
            // Paint reach first: it starts where this child starts.
            childInkPx = max(childInkPx, startPx + c.inkPx)
            childTopPx = min(childTopPx, startPx + c.topPx + bandsPx.top)
            shifted = shifted || c.shifted
            if !absolute { stackPx += c.flowPx }
        }
        // The border box: declared content height, else the children's sum.
        let flowPx = bandsPx.top + (declaredPx ?? stackPx) + bandsPx.bottom
        return Extent(flowPx: flowPx, inkPx: shiftPx + max(flowPx, bandsPx.top + childInkPx),
                      topPx: shiftPx + childTopPx, shifted: shifted)
    }

    /// The CONTENT height of `box`: its extent without its own border and
    /// padding. MulticolRunStrip clamps it by `min-height` / `max-height`.
    static func contentHeightPx(of box: IRComponent, lineWidthPx: Double, fontSizePx: Double) -> Double? {
        guard let e = extent(of: box, lineWidthPx: lineWidthPx, fontSizePx: fontSizePx),
              let bandsPx = bands(box.properties) else { return nil }
        return e.flowPx - bandsPx.top - bandsPx.bottom
    }

    /// The paint reach of a child that declares NO height — the input the
    /// sole-child fragment plan lacked. Nil for a child that declares one
    /// (the plan reads that itself) or that cannot be proven.
    static func undeclaredInkPx(of child: IRComponent) -> Double? {
        // Both spellings: either one is a declaration, whatever its value.
        guard !child.properties.contains(where: { $0.type == "Height" || $0.type == "BlockSize" })
        else { return nil }
        // A zero-wide line admits no text at all: a slice through a line of
        // text would tear it (css-break-3 §4), and this path has no snap.
        return extent(of: child, lineWidthPx: 0, fontSizePx: 1)?.inkPx
    }

    /// True for a block-level box, or an inline-block one line wide.
    private static func stacksAsBlock(_ box: IRComponent) -> Bool {
        // No `display` on the wire = the block default of this runtime (the
        // converter only bakes a display that differs from it).
        guard let display = box.properties.last(where: { $0.type == "Display" }) else { return true }
        switch ValueExtractors.normalize(ValueExtractors.extractKeyword(display.data)) {
        case "BLOCK":
            return true
        case "INLINE_BLOCK":
            // CSS 2.1 §10.3.9: narrower inline-blocks share a line.
            guard case .object(let width)? = box.properties.last(where: { $0.type == "Width" })?.data
            else { return false }
            return width["type"]?.stringValue == "percentage" && width["value"]?.doubleValue == 100
        default:
            // flex / grid / table / none / contents: other layout rules.
            return false
        }
    }

    /// The content width the box certainly has, never more than
    /// `offeredPx`. 0 when it takes a layout pass to know: 0 admits no text,
    /// and a box without text does not need the answer.
    private static func contentWidthPx(of box: IRComponent, size: SizeConfig, offeredPx: Double) -> Double {
        // USED side borders and px paddings, as in `bands` for the other axis.
        let border = BorderSideExtractor.extract(from: box.properties)
        let padding = PaddingExtractor.extract(from: box.properties)
        guard let left = paddingPx(padding?.left), let right = paddingPx(padding?.right) else { return 0 }
        let sidesPx = [border?.start, border?.end].reduce(left + right) { sum, side in
            sum + (side?.hasBorder == true ? Double(side?.effectiveWidth ?? 0) : 0)
        }
        // css-sizing-3 §3: only a border-box width still holds the sides.
        let contentBox = SizeApplierMath.effectiveBoxSizing(
            declared: size.boxSizing, wptCaptureMode: true) == .contentBox
        let insidePx: Double
        if let width = size.width {
            if let px = absolutePx(width) {
                insidePx = contentBox ? px : px - sidesPx
            } else if case .relative(100, .percent, _) = width {
                // `width: 100%` is the offered width itself.
                insidePx = contentBox ? offeredPx : offeredPx - sidesPx
            } else {
                // Other percentages, em, calc() and keywords.
                return 0
            }
        } else {
            // CSS 2.1 §10.3.3: an auto-width block fills what it is offered.
            insidePx = offeredPx - sidesPx
        }
        return min(offeredPx, max(0, insidePx))
    }

    /// Border + padding above and below the content, or nil when a padding
    /// is not a px value.
    private static func bands(_ properties: [IRProperty]) -> (top: Double, bottom: Double)? {
        // USED border widths: a side without a style is 0 (CSS 2.1 §8.5.3) —
        // the same rule the border painter draws with.
        let border = BorderSideExtractor.extract(from: properties)
        let padding = PaddingExtractor.extract(from: properties)
        guard let top = paddingPx(padding?.top), let bottom = paddingPx(padding?.bottom)
        else { return nil }
        return (top + (border?.top.hasBorder == true ? Double(border?.top.effectiveWidth ?? 0) : 0),
                bottom + (border?.bottom.hasBorder == true ? Double(border?.bottom.effectiveWidth ?? 0) : 0))
    }

    /// One padding side in px: 0 when absent, nil when not a px value.
    private static func paddingPx(_ value: LengthValue?) -> Double? {
        // Absent = the CSS initial value 0 (CSS 2.1 §8.4).
        guard let value else { return 0 }
        return absolutePx(value).map { max(0, $0) }
    }

    /// The px of an absolute length, or nil for anything relative. The wire
    /// keeps the authored unit beside the px (`3in` is 288px, `original` IN),
    /// which the length reader reports as a relative value with a px hint.
    static func absolutePx(_ value: LengthValue) -> Double? {
        switch value {
        case .exact(let px): return px
        // css-values-4 §6.2: the physical units are fixed ratios of px.
        case .relative(_, let unit, let px)
            where [.px, .pt, .cm, .mm, .inch, .pc, .q].contains(unit): return px
        default: return nil
        }
    }
}
