//
//  BackgroundPositionConfig.swift
//  StyleEngine/background — Phase 4.
//
//  Holds the parsed BackgroundPositionX and BackgroundPositionY values.
//  CSS lets you write `background-position: left center` shorthand,
//  which the Kotlin converter pre-expands to the two longhands we
//  consume here. Each axis is one of:
//    keyword  (TOP / RIGHT / BOTTOM / LEFT / CENTER)
//    length   ({px: N})
//    percent  (0..100)
//    farEdge  (`right 10px`: px inwards from the right or bottom edge)
//

import Foundation

// Per-axis value. Symmetric between X and Y.
enum BackgroundAxisPosition: Equatable {
    // Normalised keyword label, e.g. "LEFT". Applier maps to 0/0.5/1.
    case keyword(String)
    // Absolute pixels.
    case px(Double)
    // Percent 0..100; applier divides by 100 for UnitPoint math.
    case percent(Double)
    // Pixels inwards from the far edge: `right 10px`, `bottom 10px`.
    case farEdge(Double)
    /// A share beside a length (`calc(50% + 0.25rem)`), read with the free space (PositionText).
    case text(String)
}

struct BackgroundPositionConfig: Equatable {
    // Horizontal axis — nil when no BackgroundPositionX in IR.
    var x: BackgroundAxisPosition? = nil
    // Vertical axis — nil when no BackgroundPositionY in IR.
    var y: BackgroundAxisPosition? = nil
    // One place per image layer where the list has several (css-backgrounds-3 §2.1); x and y are then the first one's.
    var layers: [Place] = []

    struct Place: Equatable {
        var x: BackgroundAxisPosition?
        var y: BackgroundAxisPosition?
    }

    // The place of layer `index`; a shorter list starts again.
    func place(_ index: Int) -> Place {
        layers.isEmpty ? Place(x: x, y: y) : layers[index % layers.count]
    }

    // True when either axis was provided. Applier short-circuits on nil.
    var hasAny: Bool { x != nil || y != nil }
}
