// typography/inline — wave 59 (lane L3): what the browser's own style sheet says
// about the elements that mark a phrase, as declarations of the member.
//
// The producer folds a plain `<code>` into the text around it, but one with a
// background, a border or padding arrives as an element of its own. The fold
// knew no such tag, and the sentence stood on three lines: "Run", the box, "first".
// Twin: PhraseMember.kt.
import SwiftUI

enum PhraseMember {

    /// HTML §15.3.4: `code, kbd, samp, tt { font-family: monospace }`.
    private static let mono: Set<String> = ["code", "kbd", "samp", "tt"]

    /// The tags `declared` answers for.
    static let tags: Set<String> = mono.union(["strong", "b", "mark", "small", "s", "strike", "del", "ins"])

    /// A heading on a line (`h3 { display: inline }`) is a bold phrase of its own size (HTML §15.3.7).
    /// Not one of `tags`: those are inline without a `display`, and a heading is a block.
    private static let headings: Set<String> = ["h1", "h2", "h3", "h4", "h5", "h6"]

    static func isMono(_ tag: String) -> Bool { mono.contains(tag) }

    /// Does a member's `font-family` end up monospaced? A named face the runtime
    /// has not got falls through to the generic at the end of the list, as it
    /// does in the paragraph's own list.
    static func namesMono(_ prop: IRProperty) -> Bool {
        let last = MonospaceUAFontSize.families(prop.data)?.last?.lowercased()
        return last == "monospace" || last == "ui-monospace"
    }

    /// `own` with the sheet's declarations for `tag` that the author did not
    /// replace (css-cascade-4 §6.1). `host` is the inherited list of the line.
    static func declared(_ tag: String?, own: [IRProperty], host: [IRProperty]) -> [IRProperty] {
        guard let tag else { return own }
        let sheet: [IRProperty]
        switch tag {
        case "strong", "b":
            // css-fonts-4 §2.2.1: relative to the inherited weight.
            let entries = host.last { $0.type == "FontWeight" }.map { [$0] } ?? []
            let weight = PhraseStyles.bolder(FontWeightExtractor.extract(from: entries)?.numeric ?? 400)
            sheet = [IRProperty(type: "FontWeight", data: .object(["weight": .int(weight)]))]
        case "mark":
            sheet = [color("BackgroundColor", 1, 1, 0), color("Color", 0, 0, 0)]
        case "small":
            sheet = [IRProperty(type: "FontSize", data: factor(1 / 1.2))]
        case "s", "strike", "del":
            sheet = [IRProperty(type: "TextDecorationLine", data: .array([.string("line-through")]))]
        case "ins":
            sheet = [IRProperty(type: "TextDecorationLine", data: .array([.string("underline")]))]
        case let tag where headings.contains(tag):
            sheet = [IRProperty(type: "FontWeight", data: .object(["weight": .int(700)])),
                     IRProperty(type: "FontSize", data: factor(UAElementFontRule.sizeMultiplier(forTag: tag) ?? 1))]
        default:
            guard isMono(tag) else { return own }
            sheet = [IRProperty(type: "FontFamily", data: .array([.string("monospace")]))]
        }
        return own + sheet.filter { ua in !own.contains { $0.type == ua.type } }
    }

    /// `member` with those declarations, for readers of the whole component.
    static func dressed(_ member: IRComponent, host: [IRProperty]) -> IRComponent {
        guard let tag = member.meta?.sourceTag?.lowercased(), tags.contains(tag) else { return member }
        return member.with(properties: declared(tag, own: member.properties, host: host), children: member.children)
    }

    /// Blink's step from the 16px to the 13px default size: 13/16 of the size a
    /// member would have, when its list starts with the generic `monospace` and
    /// the line's does not (FontBuilder::CheckForGenericFamilyChange). Not for a
    /// size in absolute units, the member's or an inherited one (FontSizeOrigin).
    static func sizeFactor(family: IRProperty?, host: [IRProperty]) -> CGFloat {
        guard let family, MonospaceUAFontSize.appliesToFamily(family.data) else { return 1 }
        let inherited = host.last { $0.type == "FontFamily" }?.data
        if MonospaceUAFontSize.appliesToFamily(inherited) { return 1 }
        // A nested member hands over its parent's list and the line's: an `em` keeps the bit.
        if host.contains(where: { $0.type == "FontSize" && FontSizeOrigin.isAbsolute($0.data) }) { return 1 }
        return 13.0 / 16.0
    }

    /// A document's monospaced face comes as regular and bold. Of the two
    /// `.weight(.medium)` takes the bold; css-fonts-4 §5.2 the regular one for 500.
    /// (Compose picks by that rule itself, so the twin has no such function.)
    static func takesRegularFace(weight: Int?) -> Bool {
        FontFaceMatcher.pick(desired: weight ?? 400, available: [400, 700]) == 400
    }

    private static func color(_ type: String, _ r: Double, _ g: Double, _ b: Double) -> IRProperty {
        let srgb: [String: IRValue] = ["r": .double(r), "g": .double(g), "b": .double(b)]
        return IRProperty(type: type, data: .object(["srgb": .object(srgb)]))
    }

    /// The wire shape of a percentage: a factor of the parent's size.
    private static func factor(_ value: Double) -> IRValue {
        let original: [String: IRValue] = ["type": .string("percentage"), "value": .double(value * 100)]
        return .object(["original": .object(original)])
    }
}
