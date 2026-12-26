//
//  RelativeInsetBasis.swift
//  StyleEngine/layout/position — wave 58 (lane L1).
//
//  The box a RELATIVE box's percentage insets count from. CSS 2.1 §10.1
//  rule 2: the nearest BLOCK CONTAINER ancestor, so an inline parent is
//  skipped; css-position-3 §relpos-insets: a percentage of an indefinite
//  height is 0.
//
//  `containingBlockWidth/Height` cannot answer both. A `<span>` writes nil
//  into it although the block around it has a height (position-relative-002
//  read `top: -100%` as 0), and with both axes nil nobody can tell "auto
//  height" from "not known" (position-relative-008's row moved down by 100pt
//  for a `top: 100%` that means nothing). This channel says which it is.
//
//  Compose needs no twin: there -002 keeps its number (the block is 100 px)
//  and a table row takes no inset at all.
//

import SwiftUI

struct RelativeInsetBasis: Equatable {
    /// The block container's content box; a nil height is an `auto` one.
    var width: CGFloat?
    var height: CGFloat?

    /// What `component` hands its in-flow children: its own content box, or,
    /// from an inline box, the block it was itself placed in.
    static func below(_ component: IRComponent, width: CGFloat?, height: CGFloat?,
                      inherited: RelativeInsetBasis?) -> RelativeInsetBasis? {
        if InlineTagShrinkToFit.isInlineLevel(component) { return inherited }
        return RelativeInsetBasis(width: width, height: height)
    }
}

private struct RelativeInsetBasisKey: EnvironmentKey {
    /// Nil at a root: its block container is the page, which this channel does not model.
    static let defaultValue: RelativeInsetBasis? = nil
}

extension EnvironmentValues {
    /// Written for every in-flow child, read for `position: relative` only.
    var relativeInsetBasis: RelativeInsetBasis? {
        get { self[RelativeInsetBasisKey.self] }
        set { self[RelativeInsetBasisKey.self] = newValue }
    }
}
