//
//  BoxShadowConfig.swift
//  StyleEngine/effects/shadow — Phase 5.
//
//  Path mirrors irmodels/properties/effects/shadow/BoxShadow.kt.
//
//  CSS `box-shadow` is a comma-separated list of shadow layers. Each
//  layer has up to five fields:
//    offset-x, offset-y, blur-radius (optional), spread-radius (optional),
//    colour (optional, defaults to currentColor), inset (optional keyword).
//
//  SwiftUI's built-in `.shadow(...)` is outset-only and supports exactly
//  one layer per call; we therefore keep an array of layers so the
//  applier can stack multiple `.shadow()` modifiers. Inset shadows are
//  drawn through a masked overlay inside the applier.
//

// SwiftUI for Color, CoreGraphics for CGFloat.
import SwiftUI

// One shadow in the box-shadow list. `blur` and `spread` are optional so
// we can tell a zero-value shadow from a shadow that omitted those args.
struct BoxShadowLayer: Equatable {
    // Horizontal offset in points — positive shifts right.
    var x: CGFloat = 0
    // Vertical offset in points — positive shifts down (CSS convention).
    var y: CGFloat = 0
    // Blur radius in points. Zero = crisp shadow. SwiftUI treats the
    // `.shadow(radius:)` arg as roughly CSS blur / 2 visually, so we
    // divide at apply time.
    var blur: CGFloat = 0
    // Spread in points — grows/shrinks the shadow rectangle before blur.
    // SwiftUI has no spread primitive; applier approximates via a
    // scaled Shape overlay.
    var spread: CGFloat = 0
    // Nil → CSS `currentColor` fallback; applier uses `.primary`.
    var color: Color? = nil
    // `inset` keyword — renders the shadow inside the border box.
    var inset: Bool = false
}

// Full box-shadow config — list of layers plus a helper predicate.
struct BoxShadowConfig: Equatable {
    // Paint order follows CSS spec: first layer is drawn topmost; list
    // order matches the IR array order.
    var layers: [BoxShadowLayer] = []

    // True when there's anything to paint.
    var hasAny: Bool { !layers.isEmpty }
}

extension BoxShadowConfig {
    /// Does this element fill its border box with opaque paint, so that
    /// `.shadow` (a shadow of the opaque pixels) equals the CSS border-box
    /// shadow? Decided from the declared `background-color` alone.
    /// A box with no colour or a translucent one is not opaque. A colour the
    /// extractor could not resolve (`dynamic`/`unknown`) counts as opaque:
    /// the paint is unknown, so the pre-wave-56 `.shadow` path is kept.
    /// A background image without a colour also keeps it — the gradient or
    /// picture normally covers the box and its alpha is not knowable here.
    /// Wave 64: can a ground below `box` lie over its round corner? `.shadow` would cast that square corner too, but the
    /// shadow is that of the border box alone (css-backgrounds-3 §6.1).
    static func coversCorners(_ box: IRComponent, _ style: ComponentStyle) -> Bool {
        guard style.boxShadow?.hasAny == true, style.borderRadius != nil, !StyleBuilder.ownOverflowClipIsRounded(style.visibility) else { return false }
        return (box.children ?? []).contains(where: paintsGround)
    }

    private static func paintsGround(_ box: IRComponent) -> Bool {
        box.properties.contains { ["BackgroundColor", "BackgroundImage"].contains($0.type) } || ReplacedImageContent.isCandidate(box)
            || (box.children ?? []).contains(where: paintsGround)
    }

    static func hasOpaqueFill(background: ColorValue?, hasImage: Bool) -> Bool {
        if hasImage { return true }
        switch background {
        case nil: return false
        case .srgb(_, _, _, let a)?: return a >= 1
        case .dynamic?, .unknown?: return true
        }
    }
}
