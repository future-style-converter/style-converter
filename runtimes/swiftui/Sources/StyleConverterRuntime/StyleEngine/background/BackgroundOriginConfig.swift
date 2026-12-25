//
//  BackgroundOriginConfig.swift
//  StyleEngine/background — Phase 4.
//
//  CSS `background-origin` — which box the background positioning area
//  starts from (border-box / padding-box / content-box). IR shape is an
//  array of `{type: "<kind>"}` objects, one per layer. It decides the box a
//  layer is sized and anchored in, so it shows even without a position: a
//  gradient on `content-box` repeats out over the padding.
//  BackgroundOriginBox.swift turns it into insets.
//

import Foundation

// Per-layer origin enum. Normalised from IR strings.
enum BackgroundOriginMode: Equatable {
    case borderBox
    case paddingBox
    case contentBox
}

struct BackgroundOriginConfig: Equatable {
    // All layers' origins, in source order.
    var layers: [BackgroundOriginMode] = []
    // True when the property appeared in IR.
    var hasAny: Bool { !layers.isEmpty }
}
