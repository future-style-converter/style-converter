//
//  AbsposDeadAutoMargin.swift
//  StyleEngine/layout/position — wave 58 (lane L26): the auto margins of an
//  absolutely positioned box that have nothing to share.
//
//  css-position-3 §4 (CSS 2.1 §10.3.7 / §10.6.4): when an inset or the size on
//  an axis is `auto`, the auto margins of that axis are 0 — the free space goes
//  into the auto inset. AbsposAutoMargin solves the other case and left this one
//  alone as "the identity", but MarginApplier still drew the `auto` by expanding
//  the box to the whole overlay and pushing it to the far side: in
//  css-flexbox/abspos/flex-abspos-staticpos-margin-001 the box with
//  `margin-top: auto` hung 10 px too low, the one with `margin-left: auto`
//  stood 16 px too far right.
//

import Foundation

enum AbsposDeadAutoMargin {

    /// `margin` with every dead `auto` side set to 0, for an absolute or fixed box.
    /// Called twice: before the stretch, for the axes two insets stretch, and after
    /// the auto-margin solve, for what that left (an axis without both insets).
    /// An axis with a limit waits for the solve: a box that `max-width` keeps from
    /// filling the room has free space after all (CSS 2.1 §10.4, `beforeStretch`).
    static func zeroed(_ margin: MarginConfig?, size: SizeConfig,
                       properties: [IRProperty], beforeStretch: Bool = false) -> MarginConfig? {
        guard var m = margin else { return nil }
        let zero = LengthValue.exact(px: 0)
        // Horizontal: left + width + right must all be given for an auto to live.
        let anchoredX = isDeclared("Left", or: "InsetInlineStart", in: properties)
            && isDeclared("Right", or: "InsetInlineEnd", in: properties)
        let waitsX = beforeStretch && !(isAuto(size.minWidth) && isAuto(size.maxWidth))
        if !anchoredX || isAuto(size.width) && !waitsX {
            if case .auto = m.left { m.left = zero }
            if case .auto = m.right { m.right = zero }
        }
        // Vertical: the same with top + height + bottom.
        let anchoredY = isDeclared("Top", or: "InsetBlockStart", in: properties)
            && isDeclared("Bottom", or: "InsetBlockEnd", in: properties)
        let waitsY = beforeStretch && !(isAuto(size.minHeight) && isAuto(size.maxHeight))
        if !anchoredY || isAuto(size.height) && !waitsY {
            if case .auto = m.top { m.top = zero }
            if case .auto = m.bottom { m.bottom = zero }
        }
        return m
    }

    /// An absent size is the initial value, `auto`.
    private static func isAuto(_ v: LengthValue?) -> Bool {
        guard let v else { return true }
        if case .auto = v { return true }
        return false
    }

    /// Is this inset anything but `auto`? A percentage or a calc() this runtime
    /// cannot read as px still anchors its side, so only the keyword and an
    /// absent property count as auto (unlike AbsposInsetStretch.strictInsets).
    private static func isDeclared(_ physical: String, or logical: String,
                                   in properties: [IRProperty]) -> Bool {
        for type in [physical, logical] {
            guard let data = properties.last(where: { $0.type == type })?.data else { continue }
            var keyword = data.stringValue
            if case .object(let o) = data { keyword = o["keyword"]?.stringValue }
            if keyword?.lowercased() != "auto" { return true }
        }
        return false
    }
}
