// typography/inline — wave 58 (lane L10): the space an inline member's own
// box adds on its two sides. Before, any margin or padding made the fold
// refuse the whole line, so "of<span style=padding-left:10px>f</span>ice"
// stood on three lines (css-text/boundary-shaping/boundary-shaping-003).
import SwiftUI

/// MemberSideSpace — what a glyph member's margin, border and padding do on
/// a line (CSS 2.1 §8.3, §8.4, §8.5 and §10.6.1 for inline boxes):
///   - left and right margin, border and padding push the neighbours away:
///     they become a strip before and one after the member's glyphs;
///   - top and bottom margins do nothing on a non-replaced inline box;
///   - top and bottom padding never moves a line; it only widens what a
///     background or border paints, and `MemberBox` paints that.
/// Twin: MemberSideSpace.kt. Pinned by MemberBoxFoldTests.
enum MemberSideSpace {

    /// The strips: `leadPx` wide before the glyphs, `trailPx` after them.
    /// Transparent: what is seen there is painted by `MemberBox`.
    struct Space: Equatable {
        var leadPx: CGFloat = 0
        var trailPx: CGFloat = 0
        /// True when the member adds no space at all.
        var isEmpty: Bool { leadPx <= 0 && trailPx <= 0 }
    }

    /// The verdict: the strips, or a named refusal for the fold's log.
    enum Result: Equatable {
        case admitted(Space)
        case refused(String)
    }

    // Margins and padding of the two line-direction sides.
    private static let sideTypes: Set<String> = ["MarginLeft", "MarginRight", "PaddingLeft", "PaddingRight"]

    // CSS 2.1 §8.3: "these properties have no effect on non-replaced inline
    // elements" — a top or bottom margin is inert here whatever its value.
    private static let inertTypes: Set<String> = ["MarginTop", "MarginBottom"]

    // Paints only: see the type note.
    private static let paintOnlyTypes: Set<String> = ["PaddingTop", "PaddingBottom"]

    /// The property types this file answers for; the span ring skips them
    /// when the fold says it asked here first.
    static let ownedTypes: Set<String> = sideTypes.union(inertTypes).union(paintOnlyTypes)

    /// True for the two-sided types a chain of wrappers may repeat: their
    /// widths add up (MemberChain).
    static func adds(_ type: String) -> Bool { sideTypes.contains(type) }

    /// True when `properties` declare a margin or padding this file reads
    /// (zero and other restated initial values do not count).
    static func declares(_ properties: [IRProperty]) -> Bool {
        properties.contains { ownedTypes.contains($0.type) && !InertInitialValue.holds($0) }
    }

    /// A non-negative length in px, `em` of the member's own size `fontPx`
    /// included; nil for anything else (%, calc, negative: a strip cannot be
    /// drawn for those, so the fold refuses).
    static func px(_ prop: IRProperty, fontPx: CGFloat) -> CGFloat? {
        var value: CGFloat?
        switch extractLength(prop.data) {
        case .exact(let px): value = CGFloat(px)
        case .relative(let em, let unit, _): value = unit == .em ? CGFloat(em) * fontPx : nil
        default: value = nil
        }
        guard let read = value, read >= 0 else { return nil }
        return read
    }

    /// The used width of one side's border (css-backgrounds-3 §3.2, §3.3): 0
    /// without a style, `medium` = 3px without a width. An unreadable width
    /// gives no strip; the ring let the border through as a stated loss.
    private static func border(_ props: [IRProperty], _ side: String) -> CGFloat {
        guard let style = props.first(where: { $0.type == "Border\(side)Style" }) else { return 0 }
        let keyword = ValueExtractors.extractKeyword(style.data)?.uppercased()
        if keyword == nil || keyword == "HIDDEN" || keyword == "NONE" { return 0 }
        guard let width = props.first(where: { $0.type == "Border\(side)Width" }) else { return 3 }
        return ValueExtractors.extractPx(width.data) ?? 0
    }

    /// The strips of one member. `properties` is the member's list (a chain of
    /// wrappers already merged), `hostProperties` the line's own, `fontPx` the
    /// member's font size.
    static func of(_ properties: [IRProperty], hostProperties: [IRProperty], fontPx: CGFloat) -> Result {
        let declared = properties.filter { !InertInitialValue.holds($0) }
        // Sum each side; a wrapper chain may repeat a type.
        var lead: CGFloat = 0
        var trail: CGFloat = 0
        var painted = false
        for prop in declared where sideTypes.contains(prop.type) || paintOnlyTypes.contains(prop.type) {
            guard let value = px(prop, fontPx: fontPx) else { return .refused("member-prop:\(prop.type)-unresolved") }
            switch prop.type {
            case "MarginLeft", "PaddingLeft": lead += value
            case "MarginRight", "PaddingRight": trail += value
            default: if value > 0 { painted = true }
            }
        }
        // In a right-to-left line the left side follows the glyphs; the fold
        // writes strips in string order and does not model that. A border alone
        // folded there before wave 58 as a stated loss and still does.
        if isRightToLeft(hostProperties) {
            let paints = declared.contains { prop in
                if prop.type == "BackgroundColor" || prop.type == "BackgroundImage" { return true }
                return prop.type.hasPrefix("Border") && prop.type.hasSuffix("Style")
            }
            if lead > 0 || trail > 0 || (painted && paints) { return .refused("member-spacing-rtl") }
            return .admitted(Space())
        }
        return .admitted(Space(leadPx: lead + border(declared, "Left"), trailPx: trail + border(declared, "Right")))
    }

    /// The line's own `direction: rtl` (css-writing-modes-4 §2.1).
    static func isRightToLeft(_ hostProperties: [IRProperty]) -> Bool {
        hostProperties.contains { prop in
            prop.type == "Direction" && ValueExtractors.extractKeyword(prop.data)?.uppercased() == "RTL"
        }
    }

    /// A strip as a piece of the line's `Text`: a non-breaking hyphen set so
    /// small that it has neither ink nor an advance, tracked out to the strip's
    /// width. Tracking, not kerning: `letter-spacing` is a tracking of the whole
    /// label, and SwiftUI lets that replace a kern (a 6px strip in a 3px spaced
    /// line was 3px wide). The innermost tracking wins. U+2011
    /// gives no break opportunity (UAX 14 class GL), so the member cannot leave
    /// its neighbours. A no-break space would do the same, but at a line's end
    /// TextKit leaves white space out when it centres the line.
    static func text(_ widthPx: CGFloat) -> Text {
        var run = AttributedString("\u{2011}")
        // 0.01pt: the glyph's own advance is below a hundredth of a pixel.
        run.font = Font.system(size: 0.01)
        return Text(run).tracking(widthPx)
    }
}
