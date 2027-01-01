//
//  StickyInsets.swift
//  StyleEngine/layout/position — wave 63: the four insets of a sticky box, by the sides of the screen.
//
//  css-position-3 §3.4 measures a share against the scrollport and not against the containing block, so it stays a share
//  here. `inset-inline-*` turns with the box's own direction. A value nobody can read is said to be so and is never 0.
//

import CoreGraphics

struct StickyInsets: Equatable, Sendable {

    struct Side: Equatable, Sendable {
        var px: CGFloat = 0
        /// Of the scrollport's extent, 0...1.
        var share: CGFloat = 0
        func used(of extent: CGFloat) -> CGFloat { px + share * extent }
    }

    var top: Side?
    var right: Side?
    var bottom: Side?
    var left: Side?
    /// A side holds something that is no length, share or `auto`.
    var isUnread = false

    var hasAny: Bool { top != nil || right != nil || bottom != nil || left != nil || isUnread }

    static let types: Set<String> = [
        "Top", "Right", "Bottom", "Left", "InsetBlockStart", "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd",
    ]

    /// The last declaration of a side counts, by whichever of its two names.
    static func of(_ properties: [IRProperty], isRTL: Bool) -> StickyInsets {
        var out = StickyInsets()
        for p in properties where types.contains(p.type) {
            let (side, isUnread) = read(p.data)
            out.isUnread = out.isUnread || isUnread
            switch p.type {
            case "Top", "InsetBlockStart": out.top = side
            case "Bottom", "InsetBlockEnd": out.bottom = side
            case "Left": out.left = side
            case "Right": out.right = side
            case "InsetInlineStart": if isRTL { out.right = side } else { out.left = side }
            default: if isRTL { out.left = side } else { out.right = side }
            }
        }
        return out
    }

    /// The insets of `box` with their variables and late lengths. A `var()` with no value is no declaration
    /// (css-variables-1 §3); an expression nobody can work out is an inset nobody can read. `viewport` nil: only whether
    /// they can be read.
    static func used(_ box: IRComponent, _ variables: VariableStore, isRTL: Bool, viewport: CGSize? = nil) -> StickyInsets {
        let written = box.properties.filter { types.contains($0.type) }
        guard !written.isEmpty else { return StickyInsets() }
        var bases = CalcEvaluator.EvalContext()
        bases.percentBasisPx = 100
        if let viewport { (bases.viewportWidth, bases.viewportHeight) = (viewport.width, viewport.height) }
        let valid = written.filter { p in
            DynamicValueResolver.dynamicExpression(p.data).map { VarSubstitutor.substitute($0, store: variables) != nil } ?? true
        }
        let used = DynamicValueResolver.resolve(properties: valid, variables: variables, calc: bases, isPage: true)
        var out = StickyInsets.of(used, isRTL: isRTL)
        out.isUnread = out.isUnread || used.count < valid.count
        return out
    }

    private static let none: Set<String> = ["auto", "initial", "unset", "revert", "revert-layer"]

    private static func read(_ data: IRValue) -> (Side?, Bool) {
        if let percent = PercentInsetResolve.percentOf(data) {
            return (Side(px: PercentInsetResolve.offsetOf(data) ?? 0, share: percent / 100), false)
        }
        if let px = data["px"]?.doubleValue { return (Side(px: CGFloat(px)), false) }
        if let word = ValueExtractors.extractKeyword(data)?.lowercased(), none.contains(word) { return (nil, false) }
        return (nil, true)
    }
}
