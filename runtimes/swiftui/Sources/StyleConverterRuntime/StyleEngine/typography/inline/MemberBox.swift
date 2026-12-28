// typography/inline — wave 59 (lane L3): the box an inline member paints around
// its glyphs. Before, a member's border was two bars beside its word, without a
// top and a bottom side (css-overflow/line-clamp/block-ellipsis-005), and a
// painted member with top or bottom padding broke its line into blocks: an
// ordinary `<code style="padding: 2px 6px; border: 1px solid">` in a sentence.
import SwiftUI

/// One member's box over `start`..<`end` of the merged text (its glyphs).
///
/// CSS 2.1 §10.6.1 and §10.8.1: the box is as high as the content area of the
/// member's own font plus its vertical padding and border, and none of that makes
/// the line higher. §9.4.2 / css-break-3 §5.4: over several lines it is one long
/// box cut at the line ends. The room of its left and right side is held by the
/// strips of `MemberSideSpace`; this box is painted over them.
/// Twin: MemberBox.kt. Read by `InlineRunFlow`, painted by `MemberBoxLayer`.
struct MemberBox: Equatable {
    var start = 0
    var end = 0
    /// Border and padding of the left and of the right side, CSS px.
    var leadPx: CGFloat
    var trailPx: CGFloat
    var padTopPx: CGFloat
    var padBottomPx: CGFloat
    /// A side without a colour of its own has nil: `currentColor`.
    var borders: AllBordersConfig
    var background: Color?
    var radius: BorderRadiusConfig
    /// The member's size, shift and ink.
    var style: InlineSpanRing.Style
    /// `box-decoration-break: clone`: every piece has all four sides. Not drawn yet, and said so.
    var clones = false
    /// Wave 60: the line height of an inline-block member (WordBox): its box holds a
    /// whole line, not only the content area (CSS 2.1 §10.6.6).
    var linePx: CGFloat?
    /// `backdrop-filter`, see `InlineBackdrop`.
    var backdrop: BackdropPlan?
    /// `text-emphasis`, see `EmphasisMark`.
    var mark: EmphasisMark?

    /// The part of the box on one line, before it is placed: glyph edges and baseline.
    struct Fragment: Equatable {
        let left: CGFloat
        let right: CGFloat
        let baseline: CGFloat
        let isFirst: Bool
        let isLast: Bool
    }

    /// A painted piece; `cut` is where it starts in the uncut box.
    struct Piece: Equatable {
        let left: CGFloat
        let top: CGFloat
        let width: CGFloat
        let cut: CGFloat
    }

    private static func sidePx(_ side: BorderSideConfig) -> CGFloat {
        side.hasBorder ? (side.effectiveWidth ?? 0) : 0
    }

    private var topPx: CGFloat { padTopPx + Self.sidePx(borders.top) }
    private var bottomPx: CGFloat { padBottomPx + Self.sidePx(borders.bottom) }

    /// Height of the box around a content area of `ascent` + `descent`.
    func heightPx(ascent: CGFloat, descent: CGFloat) -> CGFloat {
        let content = ascent + descent
        return content + topPx + bottomPx
    }

    /// The box with the space its own line has above and below the content area.
    func withOwnLine(ascent: CGFloat, descent: CGFloat) -> MemberBox {
        guard let line = linePx, line > ascent + descent else { return self }
        var box = self
        box.padTopPx += (line - ascent - descent) / 2
        box.padBottomPx += (line - ascent - descent) / 2
        return box
    }

    /// The room a `box-decoration-break: clone` box needs in front of the lines it goes on in, by the line break before each.
    static func lineLeads(_ boxes: [MemberBox], text: String, mapOffset: (Int) -> Int) -> [Int: CGFloat] {
        var out: [Int: CGFloat] = [:]
        for box in boxes where box.clones && box.leadPx > 0 {
            let from = mapOffset(box.start), to = mapOffset(box.end)
            for (i, c) in text.enumerated() where c == "\n" && i > from && i < to { out[i, default: 0] += box.leadPx }
        }
        return out
    }

    /// One piece per line, on whole px as Blink snaps a box; `ascent` is whole.
    func pieces(_ fragments: [Fragment], ascent: CGFloat) -> [Piece] {
        func whole(_ x: CGFloat) -> CGFloat { (x + 0.5).rounded(.down) }
        var cut: CGFloat = 0
        return fragments.map { f in
            // Only the ends of the box have its side edges (box-decoration-break: slice).
            // Wave 60: a clone has both its sides on every line (css-break-3 §5.4); `lineLeads` made room for them.
            let own = clones && !f.isFirst
            let left = whole(f.left - (f.isFirst ? leadPx : 0))
            let right = whole(f.right + (own ? leadPx : 0) + (f.isLast || clones ? trailPx : 0))
            let top = whole(f.baseline - ascent - topPx)
            let piece = Piece(left: left, top: top, width: right - left, cut: cut)
            cut += right - left
            return piece
        }
    }

    /// Corner types; the span ring lets them pass when the fold asked here.
    static let radiusTypes: Set<String> = [
        "BorderTopLeftRadius", "BorderTopRightRadius", "BorderBottomRightRadius", "BorderBottomLeftRadius",
    ]

    /// The box of a member with `properties` and folded `style`, or nil when it
    /// paints nothing a text range cannot show: a background alone stays the
    /// range's own, so only space, a border or a corner makes a box.
    /// `fontPx` is the member's size, for lengths in `em`.
    static func of(_ properties: [IRProperty], style: InlineSpanRing.Style, fontPx: CGFloat) -> MemberBox? {
        // Wave 60: a width of 0 stays, or a `solid` side without it would be `medium`, 3px
        // (`* { border: 0 solid }` stands in many page sheets).
        let read = properties.filter { !InertInitialValue.holds($0) || $0.type.hasPrefix("Border") }
        let borders = BorderSideExtractor.extract(from: read) ?? AllBordersConfig()
        let radius = BorderRadiusExtractor.extract(from: read) ?? BorderRadiusConfig()
        func pad(_ side: String) -> CGFloat {
            guard let prop = read.first(where: { $0.type == "Padding\(side)" }) else { return 0 }
            return MemberSideSpace.px(prop, fontPx: fontPx) ?? 0
        }
        func shows(_ side: BorderSideConfig) -> Bool {
            guard side.hasBorder else { return false }
            guard let color = side.color else { return true }
            return UIColor(color).cgColor.alpha > 0
        }
        let sides = [borders.top, borders.end, borders.bottom, borders.start]
        let visible = sides.contains(where: shows)
        var background: Color?
        if let ink = style.background, ink.a > 0 {
            background = Color(.sRGB, red: ink.r, green: ink.g, blue: ink.b, opacity: ink.a)
        }
        let top = pad("Top"), right = pad("Right"), bottom = pad("Bottom"), left = pad("Left")
        let padded = top > 0 || right > 0 || bottom > 0 || left > 0
        let spaced = padded || borders.hasAny || radius.hasAny
        let backdrop = InlineBackdrop.plan(of: read)
        guard visible || backdrop != nil || (background != nil && spaced) else { return nil }
        return MemberBox(
            leadPx: sidePx(borders.start) + left, trailPx: sidePx(borders.end) + right,
            padTopPx: top, padBottomPx: bottom,
            borders: borders, background: background, radius: radius, style: style,
            clones: ClampReads.keyword(read, "BoxDecorationBreak") == "clone",
            backdrop: backdrop)
    }
}
