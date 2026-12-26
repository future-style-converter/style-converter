//
//  ContentsPosition.swift
//  StyleEngine/layout/position — wave 58 (lane L1).
//
//  `position` on a `display: contents` element does nothing: css-display-3
//  §2.7 blockifies an absolute or fixed box but exempts the display types that
//  make no box (none, contents). css-display/display-contents-oof-001 and -002
//  were sent to the page corner as a red box instead of leaving the word in the
//  flow.
//
//  The declarations are dropped before anything classifies the document, so the
//  lift, the positioned-ancestor chain and ContentsUnboxing all see one answer.
//  Twin: Compose ContentsPosition.kt.
//

enum ContentsPosition {
    /// What only a positioned box reads (`z-index` too: it applies to positioned boxes).
    private static let positioning: Set<String> = [
        "Position", "Top", "Right", "Bottom", "Left", "InsetBlockStart",
        "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd", "ZIndex",
    ]

    static func rewrite(_ roots: [IRComponent]) -> [IRComponent] { roots.map(deep) }

    private static func deep(_ c: IRComponent) -> IRComponent {
        let out = c.children == nil ? c : c.withChildren(c.children?.map(deep))
        // A state or media bucket could change `display` later: leave such a box alone.
        guard ContentsUnboxing.isDisplayContents(c.properties),
              (c.selectors ?? []).isEmpty, (c.media ?? []).isEmpty,
              c.properties.contains(where: { positioning.contains($0.type) }) else { return out }
        return out.withProperties(c.properties.filter { !positioning.contains($0.type) })
    }
}
