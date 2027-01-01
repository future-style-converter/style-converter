//
//  UnevenLines.swift
//  StyleEngine/typography/inline — wave 60 (lines whose height is no whole number).
//
//  `font-size: 0.9rem; line-height: 1.5` is a line of 21.6px. A browser lays the lines
//  out at 0, 21.6, 43.2 … and draws each on the row of pixels its baseline is nearest to
//  ON THE PAGE, so they stand 22, 21, 22, 22, 21 apart. The text engine rounds every line
//  up: the last lines of a paragraph stood pixels too low, and in a table each second one.
//
//  LineRows gives every line its own whole height; which one is 21 and which 22 hangs on
//  where the text starts, and only the finished layout knows that. So the text is laid out
//  once unseen, for its size and its baselines, and drawn over that with its place known.
//
//  The place counts from the corner of the PAGE (StylePageSpace), not of the window: a page that scrolls keeps its
//  lines, and no text is laid out again while it does. For the same reason the way a sticky box has moved is taken off.
//

import SwiftUI

struct UnevenLines: View {
    let label: PlaceholderLabel
    @Environment(\.stickyAround) private var stickyAround

    private var isMoved: Bool { stickyAround?.shifts.isEmpty == false }

    var body: some View {
        let made = Self.next()
        placed(0).hidden().overlay(alignment: .topLeading) {
            GeometryReader { place in
                let at = place.frame(in: StylePageSpace.space)
                // Scaled or turned, a moved text has no rows of pixels to keep to: one phase for all places.
                let y = isMoved && abs(at.height - place.size.height) > 0.01 ? 0 : at.minY - StickySpace.shifted(stickyAround?.shifts ?? [], place).height
                PlacedLines(label: placed(Self.phase(y)), made: made)
                    .equatable()
                    .frame(width: place.size.width, height: place.size.height, alignment: .topLeading)
            }
        }
    }

    /// Counts the labels made here: a label cannot be compared with another one, its number can.
    private static var made = 0
    private static func next() -> Int {
        made += 1
        return made
    }

    /// The part of a pixel of `y`, in the 1/64 px a browser counts in.
    static func phase(_ y: CGFloat) -> CGFloat {
        let unit = (y * 64).rounded() / 64
        return unit - unit.rounded(.down)
    }

    /// How often such a text was laid out. A test scrolls a page and counts.
    static var drawn = 0

    private func placed(_ phase: CGFloat) -> PlaceholderLabel {
        var label = label
        label.linePhase = phase
        return label
    }
}

/// The label at its place. SwiftUI asks the reader around it again at every step of a scroller; the same label at the
/// same part of a pixel is not laid out again.
private struct PlacedLines: View, Equatable {
    let label: PlaceholderLabel
    let made: Int

    static func == (a: PlacedLines, b: PlacedLines) -> Bool { a.made == b.made && a.label.linePhase == b.label.linePhase }

    var body: some View {
        let _ = UnevenLines.drawn += 1
        label
    }
}

/// The page's own coordinates: they move with it when it scrolls.
enum StylePageSpace {
    static let name = "style-page"
    /// The screen the page scrolls behind.
    static let window = "style-page-window"
    /// The window's, where a component is drawn without a page.
    static var space: CoordinateSpace { .named(name) }
}

extension PlaceholderLabel {

    /// Lines of a broken height, and more than one of them as far as the letters tell. A box on a line, an upright
    /// run, a clamp and letters filled with a gradient count their own rows.
    var mayHaveUnevenLines: Bool {
        guard wptCaptureMode, linePhase == nil, horizontalWritingMode, verticalUprightStack == nil, clipTextGradient == nil,
              textConfig.lineClampLimit == nil, let text = rawText, !text.contains(LineAtom.mark) else { return false }
        let size = textConfig.fontSize ?? 16
        let line = ComponentRenderer.effectiveLineHeight(declared: textConfig.lineHeight, declaredNormal: textConfig.lineHeightIsNormal,
                                                         fontSizePx: size, wptCaptureMode: true)
        // Lines closer than the letters are high have their own way (TightLineStack).
        guard let line, abs(line - line.rounded()) > 0.02,
              line >= LineBoxMetrics.contentHeight(fontSizePx: size, design: textConfig.fontDesign, faceName: textConfig.fontFaceName)
        else { return false }
        // A text that would fit even if every letter were one em wide has one line.
        return text.contains("\n") || (wrapWidth.map { CGFloat(text.count) * size > $0 } ?? false)
    }
}
