//
//  TightLines.swift
//  StyleEngine/typography/inline — wave 60 (lines-lower-than-their-letters).
//
//  `line-height: .9`, or a member in a larger font on a line of fixed height: a browser's lines
//  stand closer than the font's own ascent and descent (CSS 2.1 §10.8.1, negative leading).
//  SwiftUI never draws the lines of one Text closer than that, so the second line stood too low.
//  Such a paragraph is drawn line by line, each one an ordinary label, at the heights the line
//  boxes have. The same pieces make the columns of a paragraph with members (css-multicol-1 §7).
//

import SwiftUI

extension PlaceholderLabel {

    typealias LinePart = (label: PlaceholderLabel, x: CGFloat, y: CGFloat, width: CGFloat, height: CGFloat)

    /// This paragraph's lines in a box `width` wide; nil when it has to stay one text.
    func ownLines(width: CGFloat) -> (whole: PlaceholderLabel, chars: [Character],
                                      lines: [(line: FloatTextPieces.Line, hyphen: Bool)], lineHeight: CGFloat)? {
        guard wptCaptureMode, horizontalWritingMode, !textConfig.noWrap, !textConfig.preservesSpaces, blockEllipsisClamp == nil,
              textConfig.lineClampLimit == nil, (textConfig.textIndentPx ?? 0) == 0, textConfig.hanging == nil, textConfig.justified == nil,
              textConfig.hyphenationLimits == nil, leadingMarker.isEmpty, verticalUprightStack == nil, !minContentWidth else { return nil }
        // Letters in their drawn case, so that offsets mean the same before and after.
        let written = rawText ?? name
        let cased = TextTransformApplier.renderString(written, textCase: textConfig.textCase, capitalize: textConfig.capitalizeWords)
        guard cased.count == written.count else { return nil }
        var whole = self
        whole.rawText = cased
        whole.textConfig.textCase = nil
        whole.textConfig.capitalizeWords = false
        let lineHeight = whole.usedLine
        guard let lines = whole.floatLines(width: width, lineHeight: lineHeight), !lines.isEmpty else { return nil }
        return (whole, Array(cased), lines, lineHeight)
    }

    /// The lines `range` as a label of their own, `width` wide.
    static func part(_ of: PlaceholderLabel, _ chars: [Character], _ lines: ArraySlice<(line: FloatTextPieces.Line, hyphen: Bool)>,
                     width: CGFloat?) -> PlaceholderLabel {
        var label = of.sliced(lines.first?.line.start ?? 0, lines.last?.line.end ?? 0, of: chars)
        if lines.last?.hyphen == true {
            label.rawText = (label.rawText ?? "") + (of.textConfig.hyphenateCharacter ?? AutoHyphenation.defaultHyphenCharacter)
        }
        if let width {
            label.wrapWidth = width
            label.fillWidth = true
        }
        return label
    }

    /// The lines one by one, when they are lower than their letters.
    func tightLines() -> [LinePart]? {
        // A text without members has TightLineStack.
        guard wptCaptureMode, inlineSpans?.isEmpty == false, let width = wrapWidth, width > 0 else { return nil }
        let size = textConfig.fontSize ?? 16
        // The largest letters decide; a box on the line is no letter.
        let sizes = [size] + (inlineSpans ?? []).filter { $0.style.atom == nil && $0.style.strut == nil }
            .map { $0.style.fontSizePx ?? ($0.style.fontSizeEm ?? 1) * size }
        let tallest = LineBoxMetrics.contentHeight(fontSizePx: sizes.max() ?? size, design: textConfig.fontDesign, faceName: textConfig.fontFaceName)
        // Half a pixel is rounding: the ordinary path stands right there.
        guard usedLine + 0.5 < tallest, let own = ownLines(width: width), own.lines.count > 1 else { return nil }
        var y: CGFloat = 0
        return own.lines.indices.map { i in
            let height = own.lines[i].line.height.map { CGFloat($0) } ?? own.lineHeight
            defer { y += height }
            return (Self.part(own.whole, own.chars, own.lines[i...i], width: fillWidth ? width : nil), 0, y, width, height)
        }
    }

    /// The text shared out over the columns of `box`, a label for each.
    func columnParts(_ box: MulticolCaptureBox) -> [PlaceholderLabel]? {
        let width = CGFloat(box.used.widthPx)
        guard let own = ownLines(width: width), own.lineHeight > 0,
              own.lines.allSatisfy({ $0.line.height.map { abs(CGFloat($0) - own.lineHeight) < 0.5 } ?? true }) else { return nil }
        let capacity = box.heightPx.map { Int((CGFloat($0) + 0.5) / own.lineHeight) }
        guard let share = MulticolTextColumns.share(lineCount: own.lines.count, columns: box.used.count, capacity: capacity,
                                                    fillAuto: box.columns.fillAuto, discard: box.columns.continueDiscard) else { return nil }
        return stride(from: 0, to: share.kept, by: share.perColumn).map { from in
            Self.part(own.whole, own.chars, own.lines[from..<min(from + share.perColumn, share.kept)], width: width)
        }
    }
}
