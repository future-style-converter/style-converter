// ClampHandoff.swift
// StyleEngine/typography/inline — wave 58 (lane L31, U3). `line-clamp` on an
// element whose lines are in its block children
// (`<div class="clamp"><p>…</p><p>…</p></div>`). css-overflow-4 §5: the
// lines are counted through the blocks, and the block ellipsis stands at the
// end of the last line before the clamp, in whichever block holds it (§4.2).
// The runtimes capped the element's HEIGHT only: the right lines were shown,
// without the marker (block-ellipsis-012).
//
// The first block with content gets the clamp handed down as a declaration of
// its own, with `followed` when content stands behind that block — so its
// text places the marker by the one rule every clamped run uses
// (GreedyLineBreaker.clampLines). A block that is itself a container hands on
// the same way when it is drawn.
//
// What is NOT handed (the height cap stays, as before): the lines of a second
// or later block — how many the blocks before it take is known only after
// layout — and a first block that is no plain block box. Capture-gated by the
// caller. Twin of the Compose runtime's ClampHandoff.kt.

import Foundation

enum ClampHandoff {

    /// Declarations that make a child something else than a block in the flow
    /// (out of flow, a formatting context of its own whose lines are not
    /// counted — css-overflow-4 §5 — or lines in another direction).
    private static let notPlain: Set<String> = [
        "Position", "Float", "Overflow", "OverflowX", "OverflowY", "WritingMode",
        "ColumnCount", "ColumnWidth", "LineClamp", "MaxLines"]

    /// The lowercased keyword of the last declaration of `type`, if any.
    private static func keyword(_ kid: IRComponent, _ type: String) -> String? {
        ValueExtractors.extractKeyword(kid.properties.last(where: { $0.type == type })?.data)?.lowercased()
    }

    private static func display(_ kid: IRComponent) -> String? { keyword(kid, "Display") }

    /// Does `kid` put anything on a line?
    private static func hasContent(_ kid: IRComponent) -> Bool {
        if display(kid) == "none" { return false }
        let blank = (kid.text ?? "").allSatisfy(\.isWhitespace)
        return !blank || !(kid.children ?? []).isEmpty
    }

    /// Out of the flow (CSS 2.1 §9.3, §9.5): such a box holds none of the
    /// clamped element's lines, so it is no content standing behind a block.
    private static func outOfFlow(_ kid: IRComponent) -> Bool {
        let position = keyword(kid, "Position")
        if position == "absolute" || position == "fixed" { return true }
        if let float = keyword(kid, "Float"), float != "none" { return true }
        return false
    }

    /// A block box in the flow of its parent.
    private static func isPlainBlock(_ kid: IRComponent) -> Bool {
        if let d = display(kid), d != "block" { return false }
        if kid.meta?.sourceTag == "br" || kid.meta?.role == "line-break" { return false }
        if kid.properties.contains(where: { notPlain.contains($0.type) }) { return false }
        return (kid.selectors ?? []).isEmpty && (kid.media ?? []).isEmpty
    }

    /// The drawn fixed-count clamp of `properties` (`no-ellipsis` and `max-lines` draw no marker).
    private static func cap(_ properties: [IRProperty]) -> Int? {
        guard let cfg = LineClampExtractor.extract(from: properties), !cfg.markerSuppressed else { return nil }
        return cfg.lines
    }

    /// `root` with its clamp handed to the first block that has content, or nil
    /// when there is nothing to hand (or it is handed already).
    static func resolve(_ root: IRComponent) -> IRComponent? {
        guard let kids = root.children, !kids.isEmpty, let n = cap(root.properties) else { return nil }
        // Text of the element's own comes first: its lines are counted where it is drawn.
        let ownText = !(root.text ?? "").allSatisfy(\.isWhitespace)
        if ownText || !(root.meta?.runs ?? []).isEmpty { return nil }
        guard let at = kids.firstIndex(where: hasContent) else { return nil }
        // A first block with a clamp of its own — handed here on an earlier
        // pass (the body draws the handed element through this again), or the
        // author's — draws that clamp itself: nothing to hand and nothing
        // declined, so nothing to log.
        if kids[at].properties.contains(where: { $0.type == "LineClamp" }) { return nil }
        guard isPlainBlock(kids[at]) else {
            // No silent fallthrough: named once, the height cap stays.
            _ = PropertyTracker.logOnce(
                key: "line-clamp:handoff:first-block",
                message: "line-clamp: the first block of the clamped element is no plain block; height cap only")
            return nil
        }
        let later = kids[(at + 1)...].contains(where: { hasContent($0) && !outOfFlow($0) })
        var data: [String: IRValue] = ["type": .string("lines"), "count": .int(n)]
        // Left out when false, like every optional key.
        if ClampedRunLines.followed(root.properties) || later { data["followed"] = .bool(true) }
        var rewritten = kids
        let handed = IRProperty(type: "LineClamp", data: .object(data))
        rewritten[at] = kids[at].withProperties(kids[at].properties + [handed])
        return root.withChildren(rewritten)
    }
}
