//
//  FirstItemBaseline.swift
//  StyleEngine/typography/inline — wave 60 (a-chip-with-an-icon-makes-its-line-higher).
//
//  `<span style="display: inline-flex; align-items: center"><img> text</span>` on a line of text:
//  the baseline of a flex container is the one of its first item (css-flexbox-1 §8.5), and a
//  picture's is its lower edge. The line took the words of the chip instead, stood too high and
//  was too low.
//

import CoreGraphics

enum FirstItemBaseline {

    /// The baseline of `box`, `height` high, from its top; nil when its first item is no picture.
    static func of(_ box: IRComponent, height: CGFloat, itemHeight: (IRComponent) -> CGFloat) -> CGFloat? {
        guard MarginCollapse.rawDisplayKeyword(box) == "INLINE_FLEX", let item = box.children?.first,
              item.meta?.sourceTag?.lowercased() == "svg" || ReplacedImageContent.isCandidate(item),
              box.meta?.runs?.first.map({ $0.child == item.name || $0.child == item.id }) ?? true else { return nil }
        var flex = LayoutAggregate()
        FlexboxExtractor.extract(from: box.properties, into: &flex)
        guard flex.flexDirection == nil || flex.flexDirection == .row else { return nil }
        func px(_ types: [String]) -> CGFloat {
            types.reduce(0) { sum, type in sum + CGFloat(ValueExtractors.extractPx(box.properties.last { $0.type == type }?.data) ?? 0) }
        }
        let above = px(["MarginTop", "BorderTopWidth", "PaddingTop"]), below = px(["MarginBottom", "BorderBottomWidth", "PaddingBottom"])
        let own = itemHeight(item), free = height - above - below - own
        switch flex.alignItems {
        case .center: return above + free / 2 + own
        case .end: return above + free + own
        default: return above + own
        }
    }
}
