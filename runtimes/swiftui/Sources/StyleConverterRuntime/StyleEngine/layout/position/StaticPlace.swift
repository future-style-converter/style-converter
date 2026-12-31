//
//  StaticPlace.swift
//  StyleEngine/layout/position — wave 62: the static position of a box that is
//  drawn elsewhere (AncestorLift). The box without size that stays in the
//  wrapper reports its corner; the box that left it stands there on the axes
//  without an inset. Compose twin: StaticPlace.kt.
//

import SwiftUI

/// The axes on which a lifted box has no inset. Not on the wire (`IRMeta.staticAxes`).
struct StaticAxes: Equatable {
    let x: Bool, y: Bool
    /// How much of the box lies before that place.
    var share = StaticShare()
    /// No width of its own: as wide as its content, up to the edge (CSS 2.1 §10.3.7).
    var fits = false

    /// That room for a box at `from` in a containing block of `width`: on both sides of a centre.
    func room(from: CGFloat, width: CGFloat) -> CGFloat {
        max(0, share.x == 0 ? width - from : share.x == 1 ? from : 2 * min(from, width - from))
    }
    var any: Bool { x || y }

    /// `box` moved back by its share. For the box alone: with an inset on the other axis it is stretched over the layer next.
    func shared(_ box: AnyView) -> AnyView {
        let x = self.x ? share.x : 0, y = self.y ? share.y : 0
        return x == 0 && y == 0 ? box : AnyView(box.modifier(StaticShareShift(x: x, y: y)))
    }
}

/// Box id -> the corner its marker stands at. Resolved in the same layout pass.
struct StaticPlaceKey: PreferenceKey {
    static let defaultValue: [String: Anchor<CGPoint>] = [:]
    static func reduce(value: inout [String: Anchor<CGPoint>], nextValue: () -> [String: Anchor<CGPoint>]) {
        value.merge(nextValue()) { first, _ in first }
    }
}

/// The box that stays: nothing to see, only its corner is read.
struct StaticPlaceMarker: View {
    let component: IRComponent

    var body: some View {
        let id = String(component.id.dropLast(AncestorLift.place.count))
        Color.clear
            .frame(width: size("Width"), height: size("Height"))
            .anchorPreference(key: StaticPlaceKey.self, value: .topLeading) { [id: $0] }
            .accessibilityHidden(true)
    }

    private func size(_ type: String) -> CGFloat {
        let data = component.properties.last { $0.type == type }?.data
        return data?["px"]?.doubleValue.map { CGFloat($0) } ?? 0
    }
}

private struct StaticBelowKey: EnvironmentKey {
    static let defaultValue: [String: [String]] = [:]
}

extension EnvironmentValues {
    /// Box of the flow -> the absolute boxes that stand under it (AbsposBlockStaticPosition.blockAbove).
    var staticBelow: [String: [String]] {
        get { self[StaticBelowKey.self] }
        set { self[StaticBelowKey.self] = newValue }
    }
}

extension View {
    /// Reports the lower edge of this box as the place of the boxes `ids`.
    @ViewBuilder func placing(_ ids: [String]?) -> some View {
        if let ids {
            transformAnchorPreference(key: StaticPlaceKey.self, value: .bottomLeading) { places, edge in ids.forEach { places[$0] = edge } }
        } else {
            self
        }
    }
}

extension EnvironmentValues {
    /// The corners of the lifted children of this box, from its padding edge.
    var staticPlaces: StaticPlaces {
        get { self[StaticPlacesKey.self] }
        set { self[StaticPlacesKey.self] = newValue }
    }
}

struct StaticPlaces {
    var at: [String: CGPoint] = [:]
    /// The width of the padding box.
    var width: CGFloat = 0
}

private struct StaticRoomKey: EnvironmentKey {
    static let defaultValue: CGFloat? = nil
}

extension EnvironmentValues {
    /// The width up to the edge for a box at its static place. Only its lines are counted for it:
    /// a percentage counts from the containing block (CSS 2.1 §10.1).
    var staticRoom: CGFloat? {
        get { self[StaticRoomKey.self] }
        set { self[StaticRoomKey.self] = newValue }
    }
}

private struct StaticPlacesKey: EnvironmentKey {
    static let defaultValue = StaticPlaces()
}

/// Moves a lifted box to its corner on the axes without an inset.
struct StaticPlaceShift: ViewModifier {
    let id: String
    let axes: StaticAxes?
    @Environment(\.staticPlaces) private var places

    func body(content: Content) -> some View {
        if let axes, let at = places.at[id] {
            let room = axes.x && axes.fits ? axes.room(from: at.x, width: places.width) : nil
            content
                // Its lines are counted for that room too.
                .transformEnvironment(\.staticRoom) { $0 = room ?? $0 }
                .modifier(StaticRoom(width: room))
                .offset(x: axes.x ? at.x : 0, y: axes.y ? at.y : 0)
        } else {
            content
        }
    }
}

/// A layer of positioned boxes over or under a box, which reads the corners from that box.
struct StaticPlaceLayer {
    /// The border of the box: the corners count from its padding edge.
    let band: EdgeInsets
    let content: AnyView

    @ViewBuilder func view(_ marks: [String: Anchor<CGPoint>]) -> some View {
        GeometryReader { geo in
            let places = marks.mapValues { mark -> CGPoint in
                let at = geo[mark]
                return CGPoint(x: at.x - band.leading, y: at.y - band.top)
            }
            content
                .environment(\.staticPlaces, StaticPlaces(at: places, width: geo.size.width - band.leading - band.trailing))
                .frame(width: geo.size.width, height: geo.size.height, alignment: .topLeading)
        }
    }
}

/// Offers a box no more than `width`; the box keeps the size it takes of it.
private struct StaticRoom: ViewModifier {
    let width: CGFloat?

    @ViewBuilder func body(content: Content) -> some View {
        if let width { RoomLayout(width: width) { content } } else { content }
    }

    private struct RoomLayout: Layout {
        let width: CGFloat

        private func offer(_ proposal: ProposedViewSize) -> ProposedViewSize {
            ProposedViewSize(width: min(proposal.width ?? width, width), height: proposal.height)
        }

        func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
            subviews.first?.sizeThatFits(offer(proposal)) ?? .zero
        }

        func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
            subviews.first?.place(at: bounds.origin, proposal: offer(proposal))
        }
    }
}
