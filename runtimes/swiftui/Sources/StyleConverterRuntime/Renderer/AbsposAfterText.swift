//
//  AbsposAfterText.swift
//  Renderer — wave 60, round 8.
//
//  Where an absolute box stands on an axis without an inset, when the text of its plain parent block comes before it:
//  a block-level box stands where the next line would begin, under the lines of that text (CSS 2.1 §10.6.4, the static
//  position: the place the box would have in the flow). A box that is inline by itself stands behind the last letter,
//  at the top of that line, on every axis without an inset (`Inbox <span style="position: absolute; top: 0">3</span>`).
//  An axis with one goes on through AbsposBlockStaticPosition's rule for boxes without text.
//

import SwiftUI

enum AbsposAfterText {

    private static let inlineTags: Set<String> = [
        "span", "a", "b", "i", "em", "strong", "small", "code", "sup", "sub", "u", "s", "label", "img", "button", "input", "abbr", "cite", "mark",
    ]

    /// The text of `parent` before `child`, or nil when anything but text stands there, or nothing does.
    static func textBefore(_ child: IRComponent, in parent: IRComponent) -> String? {
        guard let runs = parent.meta?.runs, let at = runs.firstIndex(where: { $0.child == child.id || $0.child == child.name }),
              !isInline(child) || !declares(across, child.properties) || !declares(down, child.properties),
              parent.meta?.textStyles == nil,
              !InlineTagShrinkToFit.isInlineLevel(parent) else { return nil }
        let earlier = runs[..<at]
        let kids = parent.children ?? []
        let isFree = earlier.allSatisfy { run in
            guard let name = run.child else { return true }
            return kids.first { $0.id == name || $0.name == name }.map(ComponentRenderer.isOutOfFlow) ?? false
        }
        let text = earlier.compactMap(\.text).joined()
        return isFree && text.contains { !$0.isWhitespace } ? text : nil
    }

    /// Does anything of the flow come after `child`?
    static func lineGoesOn(after child: IRComponent, in parent: IRComponent) -> Bool {
        let runs = parent.meta?.runs ?? []
        guard let at = runs.firstIndex(where: { $0.child == child.id || $0.child == child.name }) else { return false }
        return runs[(at + 1)...].contains { run in
            guard let name = run.child else { return run.text?.contains { !$0.isWhitespace } ?? false }
            return parent.children?.first { $0.id == name || $0.name == name }.map { !ComponentRenderer.isOutOfFlow($0) } ?? false
        }
    }

    static func isInline(_ child: IRComponent) -> Bool { inlineTags.contains(child.meta?.sourceTag?.lowercased() ?? "") }

    static func declares(_ types: Set<String>, _ properties: [IRProperty]) -> Bool {
        properties.contains { types.contains($0.type) && ValueExtractors.extractKeyword($0.data)?.lowercased() != "auto" }
    }

    static let across: Set<String> = ["Left", "Right", "InsetInlineStart", "InsetInlineEnd"]
    static let down: Set<String> = ["Top", "Bottom", "InsetBlockStart", "InsetBlockEnd"]
}

extension ComponentRenderer {

    /// The distance of `child` from the corner of this box's padding box, zero on an axis with an inset.
    func staticPlaceAfterText(_ child: IRComponent, style: ComponentStyle, properties: [IRProperty], used: CGSize?) -> CGSize {
        guard AbsposBlockStaticPosition.isBlockContainer(properties),
              WritingModeExtractor.extract(from: properties)?.isVertical != true,
              DirectionExtractor.extract(from: properties)?.direction != .rightToLeft,
              let text = AbsposAfterText.textBefore(child, in: component) else { return .zero }
        var shift = CGSize.zero
        let isInline = AbsposAfterText.isInline(child)
        if !isInline, !AbsposAfterText.declares(AbsposAfterText.across, child.properties) {
            shift.width = AbsposGridStaticPosition.paddingEdge(style, \.left)
        }
        guard isInline || !AbsposAfterText.declares(AbsposAfterText.down, child.properties) else { return shift }
        let band = ContainingBlockBasis.paddingBand(style: style, vertical: false)
        guard let width = flexContentSize(style: style, vertical: false) ?? used.map({ $0.width - band }) ?? containingBlockWidth
        else { return shift }
        var config = style.text
        InstalledNamedFonts.apply(to: &config, properties: properties, enabled: true)
        let size = config.fontSize ?? 16
        let line = Self.effectiveLineHeight(declared: config.lineHeight, declaredNormal: config.lineHeightIsNormal,
                                            fontSizePx: size, wptCaptureMode: true)
            ?? LineBoxMetrics.contentHeight(fontSizePx: size, design: config.fontDesign, faceName: config.fontFaceName)
        let label = PlaceholderLabel(name: component.name, rawText: text, color: nil, textConfig: config, backgroundColor: nil,
                                     wptCaptureMode: true, lang: component.meta?.lang, horizontalWritingMode: true)
        let lines = config.noWrap || config.preservesSpaces ? text.components(separatedBy: "\n") : label.lines(at: width, clamp: nil)
        let count = max(1, lines.count)
        if isInline {
            // Behind the last letter and the space after it, on a line that starts at the left edge.
            guard config.textAlign == .leading else { return .zero }
            if !AbsposAfterText.declares(AbsposAfterText.down, child.properties) {
                shift.height = AbsposGridStaticPosition.paddingEdge(style, \.top) + CGFloat(count - 1) * line
            }
            if !AbsposAfterText.declares(AbsposAfterText.across, child.properties) {
                // A space that ends the line is no part of it (css-text-3 §4.1.2).
                let keepsSpace = config.preservesSpaces || AbsposAfterText.lineGoesOn(after: child, in: component)
                var end = label
                end.rawText = (lines.last ?? "") + (text.last?.isWhitespace == true && keepsSpace ? "\u{A0}" : "")
                shift.width = AbsposGridStaticPosition.paddingEdge(style, \.left) + CGFloat(end.extents().line)
            }
            return shift
        }
        shift.height = AbsposGridStaticPosition.paddingEdge(style, \.top) + CGFloat(count) * line
        return shift
    }
}
