//
//  ListMarkerString.swift
//  StyleEngine/lists — wave 56, lane L4 (U4): a `<string>` list marker,
//  `list-style-type: "2. "` (css-lists-3 §3.3: "the element's marker string is
//  the specified <string>"). BYTE-PARALLEL TWIN of ListMarkerString.kt — same
//  rules, same pins.
//
//  The converter writes the value as ONE double-quoted CSS string token (its case
//  and spaces kept), which is what tells `"disc"` the string from `disc` the
//  keyword. A `::marker { content: "x" }` arrives in the same form (tools/titan/
//  marker-string-bake.mjs), so this is the one string-marker slot on the wire.
//
//  Measured (css-pseudo/first-letter-skip-marker): the reference paints
//  "::marker item" on all four rows; both natives painted "1." and "•", the
//  container's counter, because the quotes were lost and the text named no style.
//

import Foundation

/// Decoding and painting rules of a `<string>` marker.
enum ListMarkerString {

    /// Wave 59 (L6) — the triangle of a `<summary>` (css-counter-styles-3 §6.1): a
    /// symbol of its own with an empty suffix, so it is a string marker here.
    /// DisclosureTriangle paints it where it can; other flows are not told apart.
    private static let disclosure: [String: String] = [
        "disclosure-closed": DisclosureTriangle.closed,
        "disclosure-open": DisclosureTriangle.open,
    ]

    /// The marker text of `keyword`, or nil when it is not a quoted string token —
    /// the caller then reads it as a counter-style keyword.
    static func decode(_ keyword: String?) -> String? {
        if let name = keyword?.lowercased().replacingOccurrences(of: "_", with: "-"),
           let triangle = disclosure[name] { return triangle }
        // The converter always writes double quotes; anything else is an identifier.
        guard let keyword, keyword.count >= 2,
              keyword.hasPrefix("\""), keyword.hasSuffix("\"") else { return nil }
        // Unicode scalars, so an escape next to a combining mark still splits.
        let body = Array(keyword.unicodeScalars.dropFirst().dropLast())
        // Decoded scalars accumulate here.
        var out = String.UnicodeScalarView()
        // Cursor over the body.
        var i = 0
        while i < body.count {
            // A plain scalar, or a trailing lone backslash, stands for itself.
            guard body[i] == "\\", i + 1 < body.count else { out.append(body[i]); i += 1; continue }
            // `\A ` is the converter's spelling of a line feed; `\\` and `\"` are the
            // character after the backslash (css-syntax-3 §4.3.7).
            if i + 2 < body.count, body[i + 1] == "A", body[i + 2] == " " {
                out.append("\n"); i += 3
            } else {
                out.append(body[i + 1]); i += 2
            }
        }
        return String(out)
    }

    /// `text` as the marker run paints it. The UA sheet gives `::marker`
    /// `white-space: pre` (css-lists-3 Appendix A), so its spaces take room even at
    /// the end of the run, where a text layout may drop a plain U+0020 from the
    /// measured width. U+00A0 has the same advance and is never dropped.
    static func painted(_ text: String) -> String {
        text.replacingOccurrences(of: " ", with: "\u{00A0}")
    }
}
