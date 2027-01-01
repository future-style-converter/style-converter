//
//  FirstLineIndent.swift
//  StyleEngine/typography/spacing — wave 60 (text-indent-moves-every-line).
//
//  css-text-3 §8.1: `text-indent` moves the first line only. The label padded its
//  whole text, so every line of a paragraph stood in. A paragraph that wraps gets the
//  indent as an empty strip before its first letter instead (MemberSideSpace); the
//  strip counts for the line breaks, as in a browser.
//
//  Left with the padding: one line (the same picture).
//
//  Wave 61: a hanging indent. A strip has no negative width, so the padding moves the whole
//  text out, and every line after the first gets a strip as wide as the way back in. The
//  first line has that much more room for its words. What is drawn over the letters (boxes
//  on the line, underlines) counts the strips too (`lineLeads`). Text behind a `<br>` that
//  is a label of its own is no first line (css-text-3 §8.1 without `each-line`).
//
//  Twin: Compose has TextIndent(firstLine:) of its own.
//

import CoreGraphics

enum FirstLineIndent {

    /// `spans` with a strip of `px` before letter 0.
    static func spans(_ spans: [InlineRunFlow.Span]?, px: CGFloat) -> [InlineRunFlow.Span] {
        var out = spans ?? []
        if let i = out.firstIndex(where: { $0.start == 0 }) {
            out[i].style.leadPx += px
            return out
        }
        var strip = InlineSpanRing.Style()
        strip.leadPx = px
        // Spans do not cross each other: the strip ends where the first one begins.
        return [InlineRunFlow.Span(start: 0, end: 1, style: strip, statedLossTypes: [])] + out
    }

    /// Does the indent of this text need a strip? `isCut` (wave 63): a `<br>` gives it a second line however short it is.
    static func applies(px: CGFloat?, capture: Bool, line: @autoclosure () -> Double, room: CGFloat?, isCut: Bool = false) -> Bool {
        guard capture, let px, px > 0 else { return false }
        if isCut { return true }
        guard let room, line() > Double(room) + 0.02 else { return false }
        return true
    }

    /// How far the first line hangs out; 0 for every other text.
    static func hang(px: CGFloat?, capture: Bool) -> CGFloat { capture ? max(0, -(px ?? 0)) : 0 }

    /// The strips of a hanging indent: one behind each line break, as PlaceholderLabel's gaps count them.
    static func leads(_ text: String, hang: CGFloat) -> [Int: CGFloat] {
        guard hang > 0 else { return [:] }
        var out: [Int: CGFloat] = [:]
        for (i, c) in text.enumerated() where c == "\n" { out[i] = hang }
        return out
    }

    /// The same strips by the offset of the line's first letter.
    static func lineLeads(_ text: String, hang: CGFloat) -> [Int: CGFloat] {
        Dictionary(uniqueKeysWithValues: leads(text, hang: hang).map { ($0.key + 1, $0.value) })
    }

    /// Does `child`, drawn before the text, leave the first line to it (css-text-3 §8.1)? A float stands beside the line,
    /// `display: none` makes no box, and an empty phrase no line (CSS 2.1 §9.4.2).
    static func leavesLine(_ child: IRComponent) -> Bool {
        MarginCollapse.childIsFloated(child) || LineClampChildMetrics.isDisplayNone(child.properties) || InertMemberSubtree.isInert(child)
    }

    /// The text of a label that does not begin its block: no first line, so no indent (wave 63: a positive one neither).
    static func behindFirstLine(_ config: TextConfig, capture: Bool) -> TextConfig {
        guard capture else { return config }
        var out = config
        out.textIndentPx = nil
        return out
    }
}
