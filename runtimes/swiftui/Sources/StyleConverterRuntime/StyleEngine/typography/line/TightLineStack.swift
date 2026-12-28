//  TightLineStack.swift
//  StyleEngine/typography/line — wave 57 (lane L4, unit U6-hyphenate-limits).
//
//  Lines that stand closer than the font is tall. CSS advances every line by
//  exactly `line-height` (CSS 2.1 §10.8.1; the half-leading may be negative),
//  but SwiftUI's `.lineSpacing` cannot be negative, so a pre-broken run at
//  `line-height: 1` in a tall face drifted down a few pixels per line
//  (css-text/hyphens/hyphenate-limit-chars-001: 24px steps instead of 20).
//  When the lines are already known, each one can be its own `Text` in a frame
//  of the declared height. Compose needs nothing: its line height is exact.

import SwiftUI

struct TightLineStack: View {
    /// The lines, already broken by the caller.
    let lines: [String]
    /// The used line height in CSS px.
    let lineHeight: CGFloat
    /// The run's `text-align`: every line sits in the widest one's box.
    let align: TextAlignment
    /// One line of text in the run's own style.
    let line: (String) -> Text

    var body: some View {
        VStack(alignment: horizontal, spacing: 0) {
            ForEach(Array(lines.enumerated()), id: \.offset) { _, text in
                line(text)
                    // The breaks are spent: the line keeps its own width.
                    .fixedSize()
                    // Centred in the line box: half the (negative) leading on each side.
                    .frame(height: lineHeight)
            }
        }
    }

    private var horizontal: HorizontalAlignment {
        switch align {
        case .center: return .center
        case .trailing: return .trailing
        case .leading: return .leading
        }
    }

    /// The lines to stack, or nil when the ordinary label already steps right.
    ///   - exactLines: true when `text` holds every break the run will have.
    ///   - naturalHeight: the face's own line height.
    static func lines(of text: String, exactLines: Bool, lineHeight: CGFloat?,
                      naturalHeight: CGFloat) -> [String]? {
        // Half a pixel of difference is rounding, not a tight line.
        guard exactLines, let lineHeight, lineHeight >= 0, lineHeight < naturalHeight - 0.5 else { return nil }
        let lines = text.components(separatedBy: "\n")
        // A single line is centred by the pinned box already, unless it has no height at all:
        // `line-height: 0` (wave 60, round 7) leaves a box of 0 with the letters around it.
        return lines.count > 1 || lineHeight == 0 ? lines : nil
    }
}
