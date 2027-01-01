//
//  PaintedLater.swift
//  StyleEngine/layout/position — wave 62: a box of the flow that is painted after
//  absolute boxes of its host (PaintSequence).
//
//  It keeps its place in the flow, unseen, and hands itself to the host together with
//  that place; the host draws it at its turn. A box that is no view of its own (a
//  phrase drawn by its line) hands nothing over and stays where the line paints it.
//
//  Compose twin: PaintedLater.kt.
//

import SwiftUI

/// Box id -> the box and where it stands.
struct PaintedLaterKey: PreferenceKey {
    struct Box {
        let place: Anchor<CGRect>
        let view: AnyView
        /// Wave 63: the boxes a sticky box in it must know (StickyAround), and where they stand. They are around the unseen
        /// copy only, and write themselves in on the way up to the host.
        var rooms: Set<String> = []
        var edges: [String: Anchor<CGRect>] = [:]
    }

    static let defaultValue: [String: Box] = [:]
    static func reduce(value: inout [String: Box], nextValue: () -> [String: Box]) {
        value.merge(nextValue()) { first, _ in first }
    }
}

private struct PaintedLaterIds: EnvironmentKey {
    static let defaultValue: Set<String> = []
}

extension EnvironmentValues {
    /// The boxes of the nearest host's flow that it draws itself.
    var paintedLater: Set<String> {
        get { self[PaintedLaterIds.self] }
        set { self[PaintedLaterIds.self] = newValue }
    }
}

private struct OnlyMeasured: EnvironmentKey {
    static let defaultValue = false
}

extension EnvironmentValues {
    /// Below the unseen copy of a box that its host draws later.
    var isOnlyMeasured: Bool {
        get { self[OnlyMeasured.self] }
        set { self[OnlyMeasured.self] = newValue }
    }
}

/// Every component comes through here: it hands itself over when its host asked for it.
struct PaintedLater: View {
    let component: IRComponent
    @Environment(\.paintedLater) private var ids
    @Environment(\.staticBelow) private var below
    @Environment(\.stickyGhost) private var ghost
    @Environment(\.styleViewport) private var viewport
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        if let ghost {
            // Wave 63: of a block that is drawn twice each copy shows other boxes.
            let force = PlacedInForce(surface: .init(surfaceWidthPx: viewport?.width ?? 390, prefersDark: scheme == .dark))
            switch ghost.role(component, force) {
            case .holds: whole.environment(\.stickyGhost, ghost.inside(force.of(component)))
            case .seen: whole.environment(\.stickyGhost, nil)
            case .unseen: whole.environment(\.stickyGhost, nil).environment(\.isOnlyMeasured, true).opacity(0).allowsHitTesting(false)
            }
        } else {
            whole
        }
    }

    @ViewBuilder
    private var whole: some View {
        if ids.contains(component.id) {
            Handed(component: component).placing(below[component.id])
        } else {
            ComponentRenderer(component: component).placing(below[component.id])
        }
    }

    /// Apart, because reading the whole environment draws a view again with every change of it.
    private struct Handed: View {
        let component: IRComponent
        @Environment(\.self) private var around

        var body: some View {
            // The host draws a second one: a view cannot be shown away from its own place.
            let box = ComponentRenderer(component: component).environment(\.paintedLater, [])
            box
                // One copy of what is inside it, not one more for every level of such boxes.
                .environment(\.isOnlyMeasured, true)
                .opacity(0)
                .accessibilityHidden(true)
                .anchorPreference(key: PaintedLaterKey.self, value: .bounds) { place in
                    // It stands below another view there, but reads what holds here.
                    [component.id: .init(place: place, view: AnyView(box.environment(\.self, around)), rooms: around.stickyAround?.rooms ?? [])]
                }
        }
    }
}

extension View {
    /// Draws box `id` of this view's flow above all that this view has painted so far.
    /// `cut` applies the edges of the host, on its whole border box.
    func paintingLater<Cut: View>(_ id: String, cut: @escaping (AnyView) -> Cut) -> some View {
        overlayPreferenceValue(PaintedLaterKey.self, alignment: .topLeading) { boxes in
            cut(AnyView(GeometryReader { geo in
                if let box = boxes[id] {
                    let place = geo[box.place]
                    box.view
                        .frame(width: place.width, height: place.height, alignment: .topLeading)
                        .offset(x: place.minX, y: place.minY)
                        .stickyRooms(box.edges.mapValues { geo[$0] })
                }
            }))
        }
    }
}
