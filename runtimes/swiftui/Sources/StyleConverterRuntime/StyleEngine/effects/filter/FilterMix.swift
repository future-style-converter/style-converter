//
//  FilterMix.swift
//  StyleEngine/effects/filter — wave 59 (lane L9).
//
//  `(1 - a) · content + a · filtered(content)`: how sepia() and invert() apply an
//  amount between nothing and everything (filter-effects-1 §6.1).
//
//  Both layers have the content's own coverage A, so the weights must be ADDED.
//  Source-over is right for opaque content only: `.opacity(a)` makes the upper
//  layer's coverage A·a, and a half-transparent box kept too much of its own
//  colour (sepia(80%) on rgba(52,152,219,.5): (95,117,129) for (90,92,95)).
//
//  Each layer is flattened by its own `.compositingGroup()` first. Without that a
//  Text in the added layer over a translucent background lost its filter: white
//  words under sepia(80%) stayed (255,255,255) instead of (255,255,242).
//

import SwiftUI

struct FilterMix: View {
    let base: AnyView
    let filtered: AnyView
    /// 0 … 1; outside it the end is taken.
    let amount: Double

    var body: some View {
        if amount <= 0 {
            base
        } else if amount >= 1 {
            filtered
        } else {
            ZStack {
                base.compositingGroup().opacity(1 - amount)
                filtered.compositingGroup().opacity(amount).blendMode(.plusLighter)
            }
            .compositingGroup()        // the sum stays among these two
        }
    }
}
