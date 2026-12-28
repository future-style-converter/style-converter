//
//  FirstLineIndent.swift
//  StyleEngine/typography/spacing — wave 60 (text-indent-moves-every-line).
//
//  css-text-3 §8.1: `text-indent` moves the first line only. The label padded its
//  whole text, so every line of a paragraph stood in. A paragraph that wraps gets the
//  indent as an empty strip before its first letter instead (MemberSideSpace); the
//  strip counts for the line breaks, as in a browser.
//
//  Left with the padding: one line (the same picture) and a negative indent (a strip
//  has no negative width; logged).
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

    /// Does the indent of this text need a strip?
    static func applies(px: CGFloat?, capture: Bool, line: @autoclosure () -> Double, room: CGFloat?) -> Bool {
        guard capture, let px, px != 0, let room, line() > Double(room) + 0.02 else { return false }
        if px < 0 {
            PropertyTracker.logOnce(key: "text-indent:negative-moves-every-line",
                                    message: "text-indent: a negative indent moves every line of the paragraph")
            return false
        }
        return true
    }
}
