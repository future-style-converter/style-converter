//
//  LeastSize.swift
//  StyleEngine/layout/flexbox — wave 60 (a-least-height-is-the-height-of-a-low-box).
//
//  CSS 2.1 §10.7: a box with `min-height` whose content is lower is laid out as if that
//  minimum were its height. So `align-items: center` centres in it, a footer goes to its lower
//  edge and `flex: 1` fills it (css-flexbox-1 §9.4 step 8, §9.7). A percentage in such a box
//  still has no height to count from (§10.5): the box is as high as its content says first.
//
//  Twin: Compose's flex and grid layouts take the minimum from their constraints.
//

import CoreGraphics

enum LeastSize {

    /// The used size of an axis whose content is `content` long, or nil when the content fills the minimum.
    static func room(_ least: CGFloat?, content: CGFloat) -> CGFloat? {
        guard let least, least.isFinite, least > content else { return nil }
        return least
    }

    /// The length of a line of items before anything grows or shrinks (css-flexbox-1 §9.3).
    static func length(_ items: [CSSFlexMath.ItemInput], gap: CGFloat) -> CGFloat {
        let sizes = items.reduce(CGFloat(0)) { $0 + max($1.basis, $1.min) + $1.outer }
        return max(0, sizes + gap * CGFloat(max(0, items.count - 1)))
    }
}
