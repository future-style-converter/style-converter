// typography — wave 59 (lane L3): was a computed font size given in absolute units?
// Twin: FontSizeOrigin.kt.
import Foundation

/// Blink keeps one bit beside every computed font size (FontDescription::
/// IsAbsoluteSize): set by px, pt, rem, vw and the like, and by an `em`, a
/// percentage, `larger` or a heading's own size whose PARENT has it. A change to
/// or from `font-family: monospace` steps the size only where the bit is not
/// set. Measured in Chrome 155, `<code>` in a paragraph:
///
///     1.5em, 150%, <h2>                        19.5px in 24px
///     24px, 18pt, 1.5rem                       24px
///     1.5em, 150%, <h2> in a div of 16px       24px
///
/// `rlh` is a relative size in Chrome although `rem` is not (1.5rlh: 21.94px in 27px).
/// The bit rides in the wire shape: an absolute size is
/// `{"px":24,"original":{"type":"length","px":24}}`, as the converter writes `24px`.
/// Not covered: `calc()` and a keyword (`large`) count as relative.
enum FontSizeOrigin {

    private static let fontRelative: Set<String> = ["EM", "EX", "CH", "CAP", "IC", "LH", "RLH"]

    /// `data` is a FontSize value, before or after it was resolved.
    static func isAbsolute(_ data: IRValue?) -> Bool {
        guard case .object(let size)? = data, case .object(let original)? = size["original"],
              original["type"]?.stringValue == "length" else { return false }
        guard case .object(let written)? = original["original"], let unit = written["u"]?.stringValue else { return true }
        return !fontRelative.contains(unit.uppercased())
    }

    /// The resolved value of a declaration `data`, nil for a tag's own size,
    /// under a parent whose size is `inherited`.
    static func resolved(_ px: Double, from data: IRValue?, inherited: IRValue?) -> IRValue {
        guard isAbsolute(data) || isAbsolute(inherited) else { return .object(["px": .double(px)]) }
        let original: [String: IRValue] = ["type": .string("length"), "px": .double(px)]
        return .object(["px": .double(px), "original": .object(original)])
    }
}
