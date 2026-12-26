// typography/inline — wave 58 (lane L10): the space an inline member's own
// box adds on its two sides. Before, any margin or padding made the fold
// refuse the whole line, so "of<span style=padding-left:10px>f</span>ice"
// stood on three lines (css-text/boundary-shaping/boundary-shaping-003).
import SwiftUI

/// MemberSideSpace — what a glyph member's margin, border and padding do on
/// a line (CSS 2.1 §8.3, §8.4, §8.5 and §10.6.1 for inline boxes):
///   - left and right margin, border and padding push the neighbours away:
///     each becomes a `Spacer` before or after the member's glyphs;
///   - top and bottom margins do nothing on a non-replaced inline box;
///   - top and bottom padding never moves a line; it only widens what a
///     background or border paints, so it is admitted on a box that paints
///     neither and refused (named) on one that does.
/// Twin: MemberSideSpace.kt. Pinned by MemberBoxFoldTests.
enum MemberSideSpace {

    /// One strip beside the glyphs: `widthPx` wide, painted `ink` or, when
    /// nil, transparent (margins; padding without a background).
    struct Spacer: Equatable {
        let widthPx: Double
        let ink: InlineSpanRing.Ink?
    }

    /// The strips in line order: `lead` before the glyphs, `trail` after.
    struct Space: Equatable {
        var lead: [Spacer] = []
        var trail: [Spacer] = []
        /// True when the member adds no space at all.
        var isEmpty: Bool { lead.isEmpty && trail.isEmpty }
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

    /// An exact, non-negative px length, or nil (%, em, calc, negative: a
    /// strip cannot be drawn for those, so the fold refuses).
    private static func px(_ prop: IRProperty) -> Double? {
        guard case .exact(let value) = extractLength(prop.data), value >= 0 else { return nil }
        return value
    }

    /// The first non-inert declaration of `type`, or nil.
    private static func declared(_ props: [IRProperty], _ type: String) -> IRProperty? {
        props.first { $0.type == type && !InertInitialValue.holds($0) }
    }

    /// One side's border strip, or nil when the side has no painting style.
    /// The fold already let a bordered member through with the ring as a
    /// stated loss, so nothing here refuses: a width this file cannot read
    /// gives no strip, a colour it cannot read a transparent one.
    private static func border(_ props: [IRProperty], _ side: String) -> Spacer? {
        // css-backgrounds-3 §3.2: without a style the side has no width.
        guard let style = declared(props, "Border\(side)Style") else { return nil }
        let keyword = ValueExtractors.extractKeyword(style.data)?.uppercased()
        if keyword == nil || keyword == "HIDDEN" { return nil }
        // §3.3: the initial width is `medium`, 3px in every browser.
        var width = 3.0
        if let widthProp = props.first(where: { $0.type == "Border\(side)Width" }) {
            guard let read = px(widthProp) else { return nil }
            width = read
        }
        // §3.1: the colour, else the member's own text colour.
        let color = props.first { $0.type == "Border\(side)Color" } ?? props.first { $0.type == "Color" }
        var ink: InlineSpanRing.Ink? = nil
        if let color { ink = InlineSpanRing.ink(of: color.data) }
        if let read = ink, read.a <= 0 { ink = nil }
        return Spacer(widthPx: width, ink: ink)
    }

    /// Join neighbouring transparent strips into one.
    private static func joined(_ strips: [Spacer?]) -> [Spacer] {
        var out: [Spacer] = []
        for case let strip? in strips where strip.widthPx > 0 {
            if let last = out.last, last.ink == nil, strip.ink == nil {
                out[out.count - 1] = Spacer(widthPx: last.widthPx + strip.widthPx, ink: nil)
            } else {
                out.append(strip)
            }
        }
        return out
    }

    /// The strips of one member. `properties` is the member's list (a chain
    /// of wrappers already merged), `hostProperties` the line's own.
    static func of(_ properties: [IRProperty], hostProperties: [IRProperty], borders: Bool = true) -> Result {
        let read = properties.filter { !InertInitialValue.holds($0) }
        // Sum each kind per side; a wrapper chain may repeat a type.
        var marginLeft = 0.0, marginRight = 0.0
        var paddingLeft = 0.0, paddingRight = 0.0
        var paintOnly: String? = nil
        for prop in read {
            if inertTypes.contains(prop.type) { continue }
            if !sideTypes.contains(prop.type), !paintOnlyTypes.contains(prop.type) { continue }
            guard let value = px(prop) else { return .refused("member-prop:\(prop.type)-unresolved") }
            switch prop.type {
            case "MarginLeft": marginLeft += value
            case "MarginRight": marginRight += value
            case "PaddingLeft": paddingLeft += value
            case "PaddingRight": paddingRight += value
            default: if value > 0 { paintOnly = prop.type }
            }
        }
        // What the box paints behind its glyphs, if anything.
        var background: InlineSpanRing.Ink? = nil
        if let declared = read.first(where: { $0.type == "BackgroundColor" }) {
            background = InlineSpanRing.ink(of: declared.data)
        }
        if let ink = background, ink.a <= 0 { background = nil }
        let paintsBox = read.contains { prop in
            if prop.type == "BackgroundColor" || prop.type == "BackgroundImage" { return true }
            return prop.type.hasPrefix("Border") && prop.type.hasSuffix("Style")
        }
        // Top/bottom padding on a painting box grows the painted area, which
        // no strip beside the glyphs can show.
        if let paintOnly, paintsBox { return .refused("member-prop:\(paintOnly)-painted") }
        // `borders` false: the caller keeps the border a stated loss. So does
        // a right-to-left line, where strips are refused below: a bordered
        // member folded there before wave 58 and must not start refusing.
        let strips = borders && !isRightToLeft(hostProperties)
        let borderLeft = strips ? border(read, "Left") : nil
        let borderRight = strips ? border(read, "Right") : nil
        // Outside in on the left, inside out on the right (CSS 2.1 §8.1).
        let leadStrips: [Spacer?] = [
            Spacer(widthPx: marginLeft, ink: nil), borderLeft, Spacer(widthPx: paddingLeft, ink: background),
        ]
        let trailStrips: [Spacer?] = [
            Spacer(widthPx: paddingRight, ink: background), borderRight, Spacer(widthPx: marginRight, ink: nil),
        ]
        let space = Space(lead: joined(leadStrips), trail: joined(trailStrips))
        // In a right-to-left line the left side follows the glyphs; the fold
        // writes strips in string order and does not model that. Only margin
        // and padding get here (the border strips were left out above).
        if !space.isEmpty, isRightToLeft(hostProperties) { return .refused("member-spacing-rtl") }
        return .admitted(space)
    }

    /// The line's own `direction: rtl` (css-writing-modes-4 §2.1).
    static func isRightToLeft(_ hostProperties: [IRProperty]) -> Bool {
        hostProperties.contains { prop in
            prop.type == "Direction" && ValueExtractors.extractKeyword(prop.data)?.uppercased() == "RTL"
        }
    }

    /// The strip as a piece of the line's `Text`: a no-break space set so
    /// small that its own advance is nothing, kerned out to the strip's
    /// width (NSAttributedString.Key.kern adds to the glyph's advance) and
    /// backed by the strip's ink. U+00A0 gives no break opportunity (UAX 14
    /// class GL), so the member cannot leave its neighbours.
    static func text(_ strip: Spacer) -> Text {
        var run = AttributedString("\u{00A0}")
        // 0.01pt: the space's own advance is below a hundredth of a pixel.
        run.font = Font.system(size: 0.01)
        run.kern = CGFloat(strip.widthPx)
        return Text(TypographyApplier.bandedRun(run, band: strip.ink))
    }
}
