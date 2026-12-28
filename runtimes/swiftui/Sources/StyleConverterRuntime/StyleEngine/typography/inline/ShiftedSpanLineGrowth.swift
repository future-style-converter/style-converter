//
//  ShiftedSpanLineGrowth.swift
//  StyleEngine/typography/inline — wave 56 (lane L18, U1): how much a
//  raised or lowered inline box (`<sup>` / `<sub>`) makes ITS line box
//  taller. Twin of ShiftedSpanLineGrowth.kt; the two pin the same numbers.
//
//  CSS 2.1 §10.8.1: a line box runs from the uppermost inline-box top to
//  the lowermost inline-box bottom, the strut included. A box moved off the
//  baseline by `vertical-align: super | sub` can stick out of the strut's
//  `line-height` box, and the line grows by exactly what sticks out.
//
//  SwiftUI's Text already grows the line's NATURAL height for a
//  `.baselineOffset` run, but in composed WPT capture the label is pinned to
//  N × line-height and centred in it, so the grown text was pushed up by half
//  the growth (css-text-decor/text-decoration-inset-005 at the 2em heading
//  face: 5-6 px high). The pin adds this growth. The owned decoration overlay
//  counts line tops itself, so it adds the growth above each baseline too.
//
//  Scope, stated: spans that carry a VerticalShift, and since wave 58 (lane
//  L11, U8) spans of another font size: a 24 px word in a 16 px line of
//  `line-height: 1.25` makes it 30 px high (css-overflow/line-clamp/block-
//  ellipsis-007). The metrics are those of the bundled Inter unless the caller
//  names another face (wave 59, L7: css-text/boundary-shaping-002 and -006, a
//  raised letter in a document font, were cut off or stood 7 px high).
//

import SwiftUI

enum ShiftedSpanLineGrowth {

    /// Extra line-box extent above / below the strut's own box, both ≥ 0.
    struct Edge: Equatable {
        var top: CGFloat = 0
        var bottom: CGFloat = 0
    }

    /// What a face reaches above and below its baseline, over its em.
    struct Face: Equatable {
        var ascentEm: CGFloat
        var descentEm: CGFloat
        /// Inter's hhea ascender / descender (1984, 494 / 2048) — the two
        /// halves of LineBoxMetrics.interContentRatio.
        static let inter = Face(ascentEm: 1984.0 / 2048.0, descentEm: 494.0 / 2048.0)

        /// The face a label draws with: a font of the document, a generic
        /// family of the system, or the bundled one.
        static func of(name: String?, design: Font.Design) -> Face {
            var font = name.flatMap { UIFont(name: $0, size: 100) }
            if font == nil, design != .default {
                let system = UIFont.systemFont(ofSize: 100)
                let designs: [Font.Design: UIFontDescriptor.SystemDesign] = [
                    .serif: .serif, .monospaced: .monospaced, .rounded: .rounded]
                font = designs[design].flatMap { system.fontDescriptor.withDesign($0) }
                    .map { UIFont(descriptor: $0, size: 100) } ?? system
            }
            return font.map { Face(ascentEm: $0.ascender / 100, descentEm: -$0.descender / 100) } ?? inter
        }
    }

    /// An inline box's ascent / descent once `line-height` is split around it.
    /// Blink rounds the face's two metrics separately, half up
    /// (SimpleFontData), floors the half-leading into the ascent
    /// (FontHeight::AddLeading) and lets the descent take the rest.
    static func box(size: CGFloat, lineHeight: CGFloat, face: Face) -> (up: CGFloat, down: CGFloat) {
        // Rounded one by one: rounding their sum would lose a row at some sizes.
        let ascent = (face.ascentEm * size + 0.5).rounded(.down)
        let descent = (face.descentEm * size + 0.5).rounded(.down)
        // §10.8.1 leading, half above; negative half-leading is legitimate.
        let up = (ascent + (lineHeight - (ascent + descent)) / 2).rounded(.down)
        // The two parts always add up to the used line-height.
        return (up, lineHeight - up)
    }

    /// The growth of one line holding the shifted `styles`.
    ///
    /// `lineHeightScales` is true when the host's line-height is a NUMBER
    /// (the reference's `line-height: 1.25`), which a member inherits as a
    /// factor of its own size; false for a length, inherited as is.
    static func edge(styles: [InlineSpanRing.Style], fontSizePx: CGFloat,
                     lineHeightPx: CGFloat, lineHeightScales: Bool, face: Face = .inter) -> Edge {
        // No size or no CSS box (`normal`): natural stacking is the answer.
        guard fontSizePx > 0, lineHeightPx > 0 else { return Edge() }
        // The host's own box is what every line has at least (the strut).
        let strutBox = box(size: fontSizePx, lineHeight: lineHeightPx, face: face)
        // 0 = nothing sticks out; members can only make the line taller.
        var out = Edge()
        for style in styles {
            // An empty box on the baseline: all of it is above (LineStrut).
            if let strut = style.strut {
                out.top = max(out.top, CGFloat(strut.heightPx) - strutBox.up)
                continue
            }
            // Wave 60: a box on the line; `top` and `bottom` ones come after the walk.
            if let atom = style.atom {
                guard atom.align == .line else { continue }
                out.top = max(out.top, atom.up - strutBox.up)
                out.bottom = max(out.bottom, atom.down - strutBox.down)
                continue
            }
            // The member's used size, the rule segmentConfig paints with.
            let size = style.fontSizePx ?? (style.fontSizeEm ?? 1) * fontSizePx
            // Its own line-height, by the inheritance rule above.
            var line = lineHeightScales ? lineHeightPx / fontSizePx * size : lineHeightPx
            // Wave 60: or the one it declares (`sup { line-height: 0 }` moves no line).
            switch style.own.line {
            case .factor(let f)?: line = f * size
            case .px(let px)?: line = px
            case nil: break
            }
            let own = box(size: size, lineHeight: line, face: face)
            // Positive = raised: the box top climbs, its bottom with it.
            let raise = style.shift.map { InlineSpanRing.shiftPx($0, paragraphFontSizePx: fontSizePx) } ?? 0
            // Only what passes the strut's edge counts, and the tallest wins.
            out.top = max(out.top, own.up + raise - strutBox.up)
            out.bottom = max(out.bottom, own.down - raise - strutBox.down)
        }
        // §10.8.1: these only make the line as high as they are.
        for atom in styles.compactMap(\.atom) where atom.align != .line {
            let missing = max(0, atom.height - lineHeightPx - out.top - out.bottom)
            if atom.align == .top { out.bottom += missing } else { out.top += missing }
        }
        return out
    }

    /// Any other member has the line box of the host (scope, header).
    private static func canGrow(_ style: InlineSpanRing.Style) -> Bool {
        style.shift != nil || style.fontSizePx != nil || style.fontSizeEm != nil || style.strut != nil
            || style.own.line != nil || style.atom != nil
    }

    /// One Edge per hard line of `displayText`, or [] when nothing grows (no
    /// such member, or no line-height) — callers then keep their untouched
    /// arithmetic. An unalignable rewrite also answers []: styledSpanText
    /// logged it and drew the run without member styles, so nothing is raised.
    static func perLine(displayText: String, original: String?,
                        spans: [InlineRunFlow.Span]?, fontSizePx: CGFloat,
                        lineHeightPx: CGFloat?, lineHeightScales: Bool, face: Face = .inter) -> [Edge] {
        // Spans index the folded text; text-transform and line breaking may
        // have changed it, so their ends go through the ring's own index map.
        guard let original, let lineHeightPx,
              let shifted = spans?.filter({ canGrow($0.style) }), !shifted.isEmpty,
              let map = InlineSpanRing.alignment(original: original, transformed: displayText)
        else { return [] }
        var edges: [Edge] = []
        // Character position of the line's start, the unit of the index map.
        var start = 0
        for line in displayText.split(separator: "\n", omittingEmptySubsequences: false) {
            // The label's hard breaks ARE its rendered lines (pre-broken text).
            let end = start + line.count
            // A member split over two lines grows both (a fragment on each).
            let here = shifted.filter { span in
                // The same impossible-range guard styledSpanText applies.
                guard span.start >= 0, span.end < map.count, span.start <= span.end
                else { return false }
                // Overlap of the member's final range with this line's range.
                return map[span.start] < end && map[span.end] > start
            }
            edges.append(edge(styles: here.map(\.style), fontSizePx: fontSizePx,
                              lineHeightPx: lineHeightPx, lineHeightScales: lineHeightScales, face: face))
            start = end + 1 // past the hard break itself
        }
        // Members that all fit inside the strut change nothing: same as none.
        return edges.contains { $0 != Edge() } ? edges : []
    }

    /// What the first `lineCount` lines add to an N × line-height box
    /// (a `line-clamp` renders fewer lines than the string holds).
    static func total(_ edges: [Edge], lineCount: Int) -> CGFloat {
        // Both edges: the box grows above and below the strut.
        edges.prefix(max(0, lineCount)).reduce(0) { $0 + $1.top + $1.bottom }
    }

    /// How far line `index`'s baseline sits below its un-grown place: the
    /// whole growth of the lines above plus its own top growth.
    static func baselineDrop(_ edges: [Edge], line index: Int) -> CGFloat {
        // [] (nothing grows) and a line past the string both mean "no drop".
        guard edges.indices.contains(index) else { return 0 }
        return total(edges, lineCount: index) + edges[index].top
    }
}
