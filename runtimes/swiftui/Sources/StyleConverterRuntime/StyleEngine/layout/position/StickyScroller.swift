//
//  StickyScroller.swift
//  StyleEngine/layout/position — wave 63: which box a sticky box keeps in view of.
//
//  css-position-3 §3.4 takes the nearest scrollport: a box with `overflow` hidden, auto or scroll on either axis
//  (css-overflow-3 §3.1). `visible` beside such an axis computes to auto; `clip` alone scrolls nothing. The body's own
//  overflow belongs to the page.
//
//  Nearest along the containing blocks, not along the parents: a static box with `overflow: hidden` neither cuts nor scrolls
//  an absolute box that counts from further out (css-overflow-3 §3), so it is not the scroller of what sticks in that one
//  either. StickyAround.inside carries that down the tree. Twin: StickyScroller.kt.
//

enum StickyScroller {

    /// Is `box` the scrollport of a sticky box somewhere in it? A box without a box, the body and a phrase are none:
    /// `overflow` is not for inline boxes (css-overflow-3 §3.1).
    static func holds(_ box: IRComponent) -> Bool {
        box.meta?.role != "body-root" && !ContentsUnboxing.isDisplayContents(box.properties) && !StickyLimit.isPhrase(box) && scrolls(box)
            && StickyLimit.anywhere(box.children ?? [])
    }

    /// Whose scrollport a box starts from: its parent's, or that of the box that contains it (css-position-3 §2.1).
    enum Start { case parent, positioned, transformed }

    static func start(_ box: IRComponent) -> Start {
        guard !ContentsUnboxing.isDisplayContents(box.properties) else { return .parent }
        switch StickyPaint.position(box) {
        case "ABSOLUTE": return .positioned
        case "FIXED": return .transformed
        default: return .parent
        }
    }

    static func containsAbsolute(_ box: IRComponent) -> Bool {
        let isPositioned = ["RELATIVE", "ABSOLUTE", "FIXED", "STICKY"].contains(StickyPaint.position(box))
        return isPositioned && !ContentsUnboxing.isDisplayContents(box.properties) || containsFixed(box)
    }

    /// Transforms and their like hold fixed boxes too.
    static func containsFixed(_ box: IRComponent) -> Bool {
        !ContentsUnboxing.isDisplayContents(box.properties)
            && (TransformContainingBlock.establishes(box.properties) || OutOfFlowContainingBlock.establishes(box.properties))
    }

    private static let axes: Set<String> = ["Overflow", "OverflowX", "OverflowY", "OverflowBlock", "OverflowInline"]

    static func scrolls(_ box: IRComponent) -> Bool {
        // `overflow: auto` on a table does nothing.
        TableOverflow.resolve(box).properties.contains { p in
            axes.contains(p.type) && ["HIDDEN", "AUTO", "SCROLL"].contains(ValueExtractors.normalize(ValueExtractors.extractKeyword(p.data)))
        }
    }
}
