//
//  VerticalWrapLimit.swift
//  Renderer — wave 57 (lane L5, U6): the length a vertical line may take in a
//  parent that caps its height.
//
//  css-writing-modes-4 §7.3.1: the lines of an orthogonal flow wrap at the
//  height of the containing block, and when that is `auto` at its `max-height`,
//  with `min-height` as the floor of both. Only a definite height was
//  published, so the word of css-writing-modes/available-size-011 (a parent
//  with `max-height: 1em`) stood in one 568 px column instead of four short
//  ones. The limit reaches the direct children only: the `max-height` of a
//  further ancestor does not count (available-size-002 and -004).
//
//  Compose needs no twin file: a `max-height` there is the child's own height
//  constraint, which is what its vertical runs wrap at.
//
//  TODO (next wave): the nearest SCROLLER's height (§7.3.1, last clause), and
//  a line that carries an inline block; see available-size-001 and -003.
//

import SwiftUI

enum VerticalWrapLimit {

    /// The content height at which the lines of `style`'s vertical children
    /// wrap, or nil when neither `height` nor `max-height` is known.
    static func of(_ style: ComponentStyle) -> CGFloat? {
        let ctx = style.spacing.context
        // The declared slots are content sizes under `content-box`, else the
        // bands come off, the rule of `ContainingBlockBasis.contentBox`.
        let bands = style.size.boxSizing == .contentBox ? 0
            : ContainingBlockBasis.paddingBand(style: style, vertical: true)
                + ContainingBlockBasis.borderBand(style: style, vertical: true)
        // A percentage needs a definite basis (CSS 2.1 §10.7), else no limit.
        let basis = ctx.containingBlockHeightPx.map { CGFloat($0) }
        func clamp(_ v: LengthValue?) -> CGFloat? {
            SizeApplierResolve.constraint(v, ctx: ctx, parent: basis ?? 0, allowPercent: basis != nil)
                .map { $0 - bands }
        }
        let known = [ContainingBlockBasis.contentBox(style: style, vertical: true), clamp(style.size.maxHeight)]
        guard let limit = known.compactMap({ $0 }).min() else { return nil }
        // `min-height` wins over both (CSS 2.1 §10.7).
        return max(limit, clamp(style.size.minHeight) ?? 0)
    }
}

private struct VerticalWrapLimitKey: EnvironmentKey {
    static let defaultValue: CGFloat? = nil
}

extension EnvironmentValues {
    /// `VerticalWrapLimit.of` the parent, or nil where something else is the
    /// containing block (a column, a cell area, the page). It wins over
    /// `containingBlockHeight`, so it is written wherever that one is.
    var verticalWrapLimit: CGFloat? {
        get { self[VerticalWrapLimitKey.self] }
        set { self[VerticalWrapLimitKey.self] = newValue }
    }
}
