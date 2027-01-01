//
//  StickyMarker.swift
//  StyleEngine/lists — wave 63: the marker of a sticky list item moves with it.
//
//  In CSS the marker is a part of its item (css-lists-3 §3.1). Here it is drawn beside the item or over it, and would stay
//  behind. So the item is told how the two stand together, and joins them where all of it is moved (StickyShiftModifier).
//

import SwiftUI

struct StickyMarker {
    let itemId: String
    let join: (AnyView) -> AnyView
}

private struct StickyMarkerKey: EnvironmentKey { static let defaultValue: StickyMarker? = nil }

extension EnvironmentValues {
    var stickyMarker: StickyMarker? {
        get { self[StickyMarkerKey.self] }
        set { self[StickyMarkerKey.self] = newValue }
    }
}

extension ComponentRenderer {

    /// May `child` move while the page scrolls?
    func maySlide(_ child: IRComponent) -> Bool { stickyAround != nil && StickyLimit.mayStick(child) }

    /// `item` with its marker. `join` puts the two together: here, or in the item itself when that may stick.
    @ViewBuilder
    func withMarker<Item: View, Joined: View>(_ child: IRComponent, _ item: Item,
                                              @ViewBuilder _ join: @escaping (AnyView) -> Joined) -> some View {
        if maySlide(child) {
            item.environment(\.stickyMarker, StickyMarker(itemId: child.id) { AnyView(join($0)) })
        } else {
            join(AnyView(item))
        }
    }
}
