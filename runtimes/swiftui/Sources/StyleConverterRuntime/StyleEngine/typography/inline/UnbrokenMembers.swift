// UnbrokenMembers.swift
// StyleEngine/typography/inline — wave 58 (lane L31, U2). A piece of a line
// with `white-space: nowrap` or `pre` (`walked <span style="white-space:
// nowrap">into the room</span> quietly`). css-text-3 §3 and §5.1: there is
// no soft wrap opportunity inside such a piece, and `pre` keeps its spaces.
// The paragraph fold takes one `white-space` for the whole line, so it
// refused the piece and the line was drawn as stacked blocks:
// css-overflow/line-clamp/block-ellipsis-027 and -031 lost the words of the
// piece and the clamp's marker.
//
// The same thing in characters: inside the piece every space that may not
// break becomes U+00A0 NO-BREAK SPACE — as wide as a space, never a break,
// never collapsed (css-text-3 §4.1.1 collapses U+0020 only) — and the
// declaration goes. The piece is then plain text of the line, which the fold
// takes. The spaces at the two ends of a `nowrap` piece stay: the break
// beside them belongs to the line around the piece (§5.1), and they collapse.
//
// Also: an empty `<wbr>` in a line that never wraps is dropped (see
// `withoutIdleBreaks`).
//
// Not rewritten (the stacked drawing stays): a piece with a newline or a tab,
// with children, one that is no plain inline box, or one with a break
// opportunity that is no space (a hyphen, a dash, U+00AD, U+200B, a CJK or
// South-East Asian letter: the line could still break there once the
// declaration is gone — logged). Capture-gated by the caller. Twin of the
// Compose runtime's UnbrokenMembers.kt.

import Foundation

enum UnbrokenMembers {

    private static let nbsp: Character = "\u{00A0}"

    /// Declarations that make the piece something else than an inline box in the line.
    private static let otherBox: Set<String> = ["Display", "Position", "Float"]

    /// `nowrap` or `pre` when `kid` is a piece this file rewrites, else nil.
    private static func mode(_ kid: IRComponent) -> String? {
        guard let text = kid.text, !text.isEmpty else { return nil }
        if text.contains(where: { $0 == "\n" || $0 == "\t" || $0 == "\r" }) { return nil }
        guard (kid.children ?? []).isEmpty, (kid.meta?.runs ?? []).isEmpty else { return nil }
        guard (kid.selectors ?? []).isEmpty, (kid.media ?? []).isEmpty, kid.pseudos == nil else { return nil }
        if kid.properties.contains(where: { otherBox.contains($0.type) }) { return nil }
        let declared = kid.properties.last(where: { $0.type == "WhiteSpace" })?.data
        let keyword = ValueExtractors.extractKeyword(declared)?.lowercased()
        guard let mode = keyword, mode == "nowrap" || mode == "pre" else { return nil }
        if text.unicodeScalars.contains(where: breaksWithoutSpace) {
            // No silent fallthrough: the stacked drawing stays for this piece.
            _ = PropertyTracker.logOnce(
                key: "unbroken-members:break-inside",
                message: "white-space: a nowrap / pre piece with a break opportunity that is no space; not folded")
            return nil
        }
        return mode
    }

    /// A character the line may break at or after although it is no space
    /// (UAX #14 classes HY, BA, ZW, ID, SA and the Hangul ones): making the
    /// spaces unbreakable would not keep such a piece on one line. U+2011
    /// NON-BREAKING HYPHEN is none. Same table in the Compose twin and in the
    /// tests of both.
    static func breaksWithoutSpace(_ scalar: Unicode.Scalar) -> Bool {
        let c = scalar.value
        if c == 0x2D || c == 0xAD || c == 0x200B || c == 0x058A { return true }
        if c >= 0x2010, c <= 0x2014, c != 0x2011 { return true }
        // Thai, Lao, Myanmar, Khmer (SA).
        if (0x0E00...0x0EFF).contains(c) { return true }
        if (0x1000...0x109F).contains(c) { return true }
        if (0x1780...0x17FF).contains(c) { return true }
        // Hangul Jamo; CJK radicals to the unified ideographs; Hangul
        // syllables; compatibility ideographs; full-width forms.
        if (0x1100...0x11FF).contains(c) { return true }
        if (0x2E80...0x9FFF).contains(c) { return true }
        if (0xAC00...0xD7AF).contains(c) { return true }
        if (0xF900...0xFAFF).contains(c) { return true }
        if (0xFF00...0xFFEF).contains(c) { return true }
        // Tangut to Nushu and the kana supplements; emoji and the other
        // pictographs (class ID by default); the supplementary ideographs.
        if (0x16FE0...0x18DFF).contains(c) { return true }
        if (0x1AFF0...0x1B2FF).contains(c) { return true }
        if (0x1F000...0x1FAFF).contains(c) { return true }
        return (0x20000...0x3FFFF).contains(c)
    }

    /// The text of the piece with its unbreakable spaces written as such.
    static func unbroken(_ text: String, mode: String) -> String {
        // `pre` keeps every space where it is, the ones at the ends too.
        if mode == "pre" { return String(text.map { $0 == " " ? nbsp : $0 }) }
        // `nowrap` collapses first (§4.1.1); only spaces between words are inside.
        var collapsed: [Character] = []
        for ch in text where !(ch == " " && collapsed.last == " ") { collapsed.append(ch) }
        guard let first = collapsed.firstIndex(where: { $0 != " " }),
              let last = collapsed.lastIndex(where: { $0 != " " }) else { return String(collapsed) }
        for i in first...last where collapsed[i] == " " { collapsed[i] = nbsp }
        return String(collapsed)
    }

    /// Is `kid` named among the host's text?
    private static func isNamed(_ kid: IRComponent, in runs: [IRRun]) -> Bool {
        runs.contains { $0.child == kid.name || $0.child == kid.id }
    }

    /// Does the host itself declare a line that never wraps?
    private static func neverWraps(_ host: IRComponent) -> Bool {
        let declared = host.properties.last(where: { $0.type == "WhiteSpace" })?.data
        let keyword = ValueExtractors.extractKeyword(declared)?.lowercased()
        return keyword == "nowrap" || keyword == "pre"
    }

    /// An empty `<wbr>`: a soft wrap opportunity and nothing else (HTML §4.5.28).
    private static func isBareBreak(_ kid: IRComponent) -> Bool {
        kid.meta?.sourceTag == "wbr" && (kid.text ?? "").isEmpty && (kid.children ?? []).isEmpty
    }

    /// `host` without the `<wbr>`s of a line that never wraps, or nil when
    /// it has none: such a line takes no soft wrap opportunity (css-text-3
    /// §3), so they are nothing, and the text around them is one run again
    /// (block-ellipsis-015: the `<wbr>` cut the `pre` text in two stacked
    /// boxes, neither of which knew the other's lines). The host's own
    /// declaration only — an inherited `white-space` is not visible here
    /// and keeps the old drawing.
    private static func withoutIdleBreaks(_ host: IRComponent) -> IRComponent? {
        guard let kids = host.children, let runs = host.meta?.runs, neverWraps(host) else { return nil }
        let idle = kids.filter { isNamed($0, in: runs) && isBareBreak($0) }
        guard !idle.isEmpty else { return nil }
        let gone = Set(idle.flatMap { [$0.name, $0.id] })
        // The runs without them, neighbouring texts joined.
        var joined: [IRRun] = []
        for run in runs {
            if let child = run.child, gone.contains(child) { continue }
            if let text = run.text, let before = joined.last?.text {
                joined[joined.count - 1] = IRRun(text: before + text)
            } else {
                joined.append(run)
            }
        }
        let left = kids.filter { kid in !idle.contains(where: { $0.id == kid.id }) }
        let onlyText = !joined.contains(where: { $0.child != nil })
        // Only text left: the host is a plain text box again.
        let text = onlyText ? joined.compactMap(\.text).joined() : host.text
        let meta = IRMeta(sourceTag: host.meta?.sourceTag, role: host.meta?.role, attrs: host.meta?.attrs,
                          decorations: host.meta?.decorations, markerText: host.meta?.markerText,
                          lang: host.meta?.lang, runs: onlyText ? nil : joined)
        return IRComponent(id: host.id, name: host.name, properties: host.properties,
                           selectors: host.selectors, media: host.media,
                           children: left.isEmpty ? nil : left, slot: host.slot, text: text,
                           pseudos: host.pseudos, meta: meta, variables: host.variables)
    }

    /// `host` with its `nowrap` / `pre` pieces rewritten (and the idle
    /// `<wbr>`s of a line that never wraps dropped), or nil when it has none.
    static func resolve(_ component: IRComponent) -> IRComponent? {
        let cleared = withoutIdleBreaks(component)
        let host = cleared ?? component
        // Only pieces of a line: the host names them among its text.
        guard let kids = host.children, let runs = host.meta?.runs, !runs.isEmpty else { return cleared }
        guard kids.contains(where: { isNamed($0, in: runs) && mode($0) != nil }) else { return cleared }
        let rewritten = kids.map { kid -> IRComponent in
            guard isNamed(kid, in: runs), let mode = mode(kid), let text = kid.text else { return kid }
            return IRComponent(id: kid.id, name: kid.name,
                               properties: kid.properties.filter { $0.type != "WhiteSpace" },
                               selectors: kid.selectors, media: kid.media, children: kid.children,
                               slot: kid.slot, text: unbroken(text, mode: mode),
                               pseudos: kid.pseudos, meta: kid.meta, variables: kid.variables)
        }
        return host.withChildren(rewritten)
    }
}
