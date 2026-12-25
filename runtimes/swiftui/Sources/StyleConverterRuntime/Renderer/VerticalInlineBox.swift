//
//  VerticalInlineBox.swift
//  Renderer — wave 57 (lane L6, U1): the border of an inline box inside a
//  VERTICAL line.
//
//  `<span style="border-left: 20px …">a</span>` (css-writing-modes/
//  inline-box-border-vlr-001) made its line 20 px too wide and pushed the
//  glyph 20 px right. CSS 2.1 §10.8.1: the borders and padding of an inline
//  box do not count towards the line box; in a vertical line those are the
//  LEFT and RIGHT ones (css-writing-modes-4 §6).
//
//  Compose twin: core/renderer/VerticalInlineBox.kt. Its other half, the
//  page-wide first box, never happened here: a hugging SwiftUI label is not
//  stretched by its parent.
//

import SwiftUI

enum VerticalInlineBox {
    /// The left and right bands of `component` when it is an inline text leaf
    /// in a vertical line, as the NEGATIVE insets that take them out of its
    /// reported size; nil when it has none or is not one.
    ///
    /// Physical longhands only: `border-inline-*` lie on the line's own axis in
    /// a vertical mode and do count there.
    static func overhang(_ component: IRComponent, effective: [IRProperty]) -> EdgeInsets? {
        // Only a childless run: a box around boxes is a flow of its own.
        guard component.children?.isEmpty ?? true, component.text?.isEmpty == false else { return nil }
        // Cheap test first: hardly any leaf declares a side band at all.
        let physical = component.properties.filter {
            $0.type.hasPrefix("BorderLeft") || $0.type.hasPrefix("BorderRight")
                || $0.type == "PaddingLeft" || $0.type == "PaddingRight"
        }
        guard !physical.isEmpty,
              WritingModeExtractor.extract(from: effective)?.isVertical == true,
              // A block paragraph's borders do size its block axis.
              InlineTagShrinkToFit.isInlineLevel(component) else { return nil }
        // The bands the box chain itself keeps free, read off the same style.
        let style = StyleBuilder.build(from: physical)
        let border = AllBordersConfig.bandInsets(style.borderSides)
        let left = border.leading + px(style.spacing.padding?.left)
        let right = border.trailing + px(style.spacing.padding?.right)
        // Nothing to hang out: keep the view tree untouched.
        guard left > 0 || right > 0 else { return nil }
        return EdgeInsets(top: 0, leading: -left, bottom: 0, trailing: -right)
    }

    /// A px padding, 0 when absent or relative (a `%` needs a containing block
    /// this pure rule does not see).
    private static func px(_ value: LengthValue?) -> CGFloat {
        guard case .exact(let px)? = value else { return 0 }
        return CGFloat(px)
    }
}

/// Reports the box without its band and lets the band paint outside: the line
/// gets the width of the glyphs, the border the place Chrome gives it.
struct VerticalInlineOverhang: ViewModifier {
    let insets: EdgeInsets?

    func body(content: Content) -> some View {
        // Negative padding shrinks the reported frame and shifts the content.
        if let insets { content.padding(insets) } else { content }
    }
}
