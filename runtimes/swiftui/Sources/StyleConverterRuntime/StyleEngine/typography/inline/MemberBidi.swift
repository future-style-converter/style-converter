// typography/inline — wave 58 (lane L10): `unicode-bidi` on a line member
// (css-text/boundary-shaping/boundary-shaping-008 isolates one letter of
// "office"; the fold refused the property and the word stood on three lines).
import Foundation

/// MemberBidi — what a member's `unicode-bidi` does on a line.
///
/// `normal`, `embed` and `isolate` open no new direction by themselves
/// (css-writing-modes-4 §2.2): the member keeps the line's direction, and in
/// a left-to-right line without right-to-left characters or bidi controls
/// every embedding level stays even, so UAX 9 REORDERS nothing. The fold
/// checks the merged line with `hasRightToLeft`; `bidi-override`,
/// `isolate-override` and `plaintext` stay refused.
/// `isolate` still changes the glyphs: text is not shaped across a bidi
/// isolation boundary (css-text-3 §7.3), so "of<span isolate>f</span>ice" has
/// no ffi ligature. The fold writes `BREAK` on both edges of such a member.
/// Twin: MemberBidi.kt.
enum MemberBidi {

    /// True for the keywords that cannot reorder an all-left-to-right line.
    static func isOrderNeutral(_ data: IRValue) -> Bool {
        switch ValueExtractors.extractKeyword(data)?.uppercased() {
        case "NORMAL", "EMBED", "ISOLATE": return true
        default: return false
        }
    }

    /// True for the keywords that open an embedding or an isolate; `normal`
    /// is the initial value and does nothing in any line.
    static func opensLevel(_ data: IRValue) -> Bool {
        switch ValueExtractors.extractKeyword(data)?.uppercased() {
        case "EMBED", "ISOLATE": return true
        default: return false
        }
    }

    /// True for `isolate`: both edges of the member are bidi isolation
    /// boundaries, where shaping stops (css-text-3 §7.3).
    static func isolates(_ data: IRValue) -> Bool {
        ValueExtractors.extractKeyword(data)?.uppercased() == "ISOLATE"
    }

    /// Wave 60: css-writing-modes-4 §2.2, `bidi-override` and `isolate-override` order the letters of the member as its
    /// `direction` says, whatever they are. UAX 9 does that between an override character and `pop`; this is the
    /// character, or nil for every other keyword.
    static func override(_ properties: [IRProperty]) -> Character? {
        func word(_ type: String) -> String { ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == type }?.data)) }
        guard ["BIDI_OVERRIDE", "ISOLATE_OVERRIDE"].contains(word("UnicodeBidi")) else { return nil }
        return word("Direction") == "RTL" ? "\u{202E}" : "\u{202D}"
    }

    /// U+202C POP DIRECTIONAL FORMATTING: ends an override.
    static let pop: Character = "\u{202C}"

    /// U+200C ZERO WIDTH NON-JOINER: no advance, no break opportunity
    /// (UAX 14 class CM), and the shaper forms no ligature across it.
    static let BREAK: Character = "\u{200C}"

    /// True when `text` holds a right-to-left character or a bidi control
    /// (UAX 9 table 4: R, AL and the explicit formatting characters).
    static func hasRightToLeft(_ text: String) -> Bool {
        text.unicodeScalars.contains { scalar in
            let c = scalar.value
            // Hebrew, Arabic, Syriac, Thaana, NKo and the Arabic extensions.
            if c >= 0x0590 && c <= 0x08FF { return true }
            // Presentation forms.
            if (c >= 0xFB1D && c <= 0xFDFF) || (c >= 0xFE70 && c <= 0xFEFF) { return true }
            // The right-to-left planes (the Kotlin twin sees their surrogates).
            if c >= 0x10000 { return true }
            // LRM/RLM, embeddings, overrides and isolates.
            if c == 0x200E || c == 0x200F { return true }
            return (c >= 0x202A && c <= 0x202E) || (c >= 0x2066 && c <= 0x2069)
        }
    }
}
