//
//  FilterChain.swift
//  StyleEngine/effects/filter — how StyleBuilder puts a box's filter into its chain of effects.
//

import SwiftUI

extension View {
    // Chain helper; identity on nil. `radius` is the element's border
    // radius — used ONLY to clip the lane BF-I backdrop backplate to the
    // rounded border box; it does not affect the foreground filter chain,
    // and defaults to nil (square) for callers that have no radius in hand.
    // `currentColor` is the element's resolved `color` for the
    // drop-shadow() colour default (filter-effects-1 §6.1) — StyleBuilder
    // threads `style.text.color` like it does for border sides (retro
    // A7#1); nil bottoms out on the shared capture-mode ink chain.
    func engineFilter(_ config: FilterConfig?,
                      radius: BorderRadiusConfig? = nil,
                      elementOpacity: Double = 1,
                      currentColor: Color? = nil) -> some View {
        modifier(FilterApplier(config: config, radius: radius,
                               elementOpacity: elementOpacity,
                               currentColor: currentColor))
    }

    /// The effects of a box with a drop-shadow(), in the order of CSS
    /// (filter-effects-1 §5): filtered, then cut by its `clip-path`, faded and
    /// blended. What the box cuts by itself is cut before that: the shadow of a
    /// box with `overflow: hidden` lies outside of it. The colour filters give the
    /// same picture either way, so all other boxes keep their order.
    @ViewBuilder
    func engineShadowOfWhole(_ style: ComponentStyle) -> some View {
        if style.castsShadow {
            engineOutline(StyleBuilder.hoistedOutline(style), radius: style.borderRadius, currentColor: style.text.color)
                .engineFilter(style.filter, radius: style.borderRadius, currentColor: style.text.color)
                .engineClipPath(style.clipPath)
                .engineOpacity(style.opacity)
                .engineBlendMode(style.blend)
        } else {
            self
        }
    }
}

extension ComponentStyle {
    /// Is there a drop-shadow() in its `filter`?
    var castsShadow: Bool { filter?.castsShadow ?? false }
}
