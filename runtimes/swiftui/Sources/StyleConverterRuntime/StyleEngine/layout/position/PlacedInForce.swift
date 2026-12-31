//
//  PlacedInForce.swift
//  StyleEngine/layout/position — wave 62: what holds right now for the place of a
//  box: media blocks and animations.
//
//  Which box contains an absolute one is asked of the whole tree (AncestorLift), before a
//  component resolves its own `@media` blocks. `@media (max-width: 600px) { .close {
//  position: static } }` was therefore unheard on the very screens it is written for. Here
//  the active blocks are laid over the base for the declarations that place a box; the
//  renderer lays them over once more, which changes nothing.
//
//  An animation is no declaration, but it bears on the boxes below: one that moves its box
//  makes it their containing block (css-animations-1 §4, css-transforms-1 §3), one that
//  fades it fades them too.
//
//  Compose twin: PlacedInForce.kt.
//

import Foundation

/// `surface` answers a media query, `keyframes` are those of the document, `around` is what the host inherits.
struct PlacedInForce {
    var keyframes: [String: [IRKeyframeStop]] = [:]
    var around: [IRProperty] = []
    var surface: MediaQueryEvaluator.Environment?

    /// `c` with what its active blocks say about its place, or nil when they say nothing new.
    func changed(_ c: IRComponent) -> IRComponent? {
        guard let surface, let media = c.media, !media.isEmpty else { return nil }
        let held = media.map { block in IRMedia(query: block.query, properties: block.properties.filter { Self.placing.contains($0.type) }) }
            .filter { !$0.properties.isEmpty }
        guard !held.isEmpty else { return nil }
        let merged = StateResolver.resolve(base: c.properties, selectors: nil, media: held, state: ComponentState(),
                                           environment: surface, componentName: c.name)
        return merged == c.properties ? nil : c.withProperties(merged)
    }

    func of(_ c: IRComponent) -> IRComponent { changed(c) ?? c }

    private func animated(_ c: IRComponent) -> Set<String> {
        guard !keyframes.isEmpty, c.properties.contains(where: { $0.type == "AnimationName" }),
              let names = AnimationsExtractor.extract(from: c.properties)?.name else { return [] }
        return Set(names.flatMap { entry -> [String] in
            guard case .identifier(let name) = entry else { return [] }
            return (keyframes[name] ?? []).flatMap { $0.properties.map(\.type) }
        })
    }

    /// Does an animation of `c` make it a containing block?
    func moves(_ c: IRComponent) -> Bool { !animated(c).isDisjoint(with: Self.moving) }

    /// Does an animation of `c` change how much of it is seen?
    func fades(_ c: IRComponent) -> Bool { animated(c).contains("Opacity") }

    private static let moving: Set<String> = ["Transform", "Translate", "Rotate", "Scale", "Perspective", "Filter", "BackdropFilter"]

    /// What AncestorLift, PositionApplier and PaintedItem read of a box.
    private static let placing: Set<String> = moving.union([
        "Position", "Top", "Right", "Bottom", "Left", "InsetBlockStart", "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd",
        "Display", "Opacity", "ZIndex", "WillChange", "Contain", "ClipPath", "MaskImage", "MixBlendMode",
        "Overflow", "OverflowX", "OverflowY", "ColumnCount", "ColumnWidth", "ColumnSpan",
        "Width", "Height", "InlineSize", "BlockSize", "MinWidth", "MaxWidth", "MinHeight", "MaxHeight",
        "FlexDirection", "JustifyContent", "AlignItems", "AlignSelf", "JustifySelf", "JustifyItems",
    ])
}
