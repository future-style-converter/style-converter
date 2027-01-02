//
//  StickyShiftModifier.swift
//  StyleEngine/layout/position — wave 63: moves a sticky box as it is drawn.
//
//  Between the box's effects and its margin (StyleBuilder.applyRoom): everything of the box moves, its slot in the
//  parent stays, and so no neighbour moves (css-position-3 §3.4).
//
//  From iOS 17 on `visualEffect` hands over the geometry of the pass that draws. Before that a GeometryReader does; it
//  takes all the room it gets, so an unseen copy keeps the size. Both move the box in the frame the page scrolls in.
//

import SwiftUI

struct StickyShiftModifier: ViewModifier {
    let sticky: StickyStyle?
    /// The marker of a list item that may stick; drawn here whether it does or not.
    var marker: StickyMarker?
    #if DEBUG
    /// A test runs the way of iOS 16 on a newer system.
    static var usesReader = false
    #else
    static let usesReader = false
    #endif

    func body(content: Content) -> some View {
        if let marker {
            marker.join(AnyView(content)).modifier(StickyShiftModifier(sticky: sticky))
        } else if let sticky {
            content.coordinateSpace(name: StickySpace.inside(sticky.id))
                .modifier(StickyMover(sticky: sticky))
                .coordinateSpace(name: StickySpace.outside(sticky.id))
        } else {
            content
        }
    }
}

extension View {
    /// A box after its own effects: the space around its transform, and the move if it sticks.
    func stickyMoved(_ style: ComponentStyle) -> some View {
        modifier(StickyTurn(id: style.stickyTurn)).modifier(StickyShiftModifier(sticky: style.sticky, marker: style.stickyMarker))
            // Wave 64: outside of the move, which is no place to scroll to.
            .modifier(PageReachNote(says: style.saysItsEnd))
    }
}

/// The space around the transform of box `id`; the one inside it is named by `ComponentRenderer.stickyRoom`.
private struct StickyTurn: ViewModifier {
    let id: String?
    func body(content: Content) -> some View {
        if let id { content.coordinateSpace(name: StickySpace.turned(id)) } else { content }
    }
}

private struct StickyMover: ViewModifier {
    let sticky: StickyStyle
    /// An unseen copy stays: it only keeps a size.
    @Environment(\.isOnlyMeasured) private var isOnlyMeasured
    /// `.offset` counts from the right where the text runs from right to left; the geometry does not.
    @Environment(\.layoutDirection) private var direction

    func body(content: Content) -> some View {
        let sticky = sticky, isTurned = direction == .rightToLeft
        if #available(iOS 17.0, macCatalyst 17.0, *), !StickyShiftModifier.usesReader {
            content.visualEffect { box, place in box.offset(Self.turned(sticky.offset(place), isTurned)) }
        } else if isOnlyMeasured {
            content
        } else {
            content.environment(\.isOnlyMeasured, true).opacity(0).allowsHitTesting(false).accessibilityHidden(true)
                .overlay(alignment: .topLeading) {
                    GeometryReader { place in
                        content.frame(width: place.size.width, height: place.size.height, alignment: .topLeading)
                            .offset(Self.turned(sticky.offset(place), isTurned))
                    }
                }
        }
    }

    private static func turned(_ way: CGSize, _ isTurned: Bool) -> CGSize {
        CGSize(width: isTurned ? -way.width : way.width, height: way.height)
    }
}
