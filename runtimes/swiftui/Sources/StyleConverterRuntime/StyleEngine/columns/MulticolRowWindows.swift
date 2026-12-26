//
//  MulticolRowWindows.swift
//  StyleEngine/columns — wave 58 lane L3 (U1-nested-rows).
//
//  Draws the rows MulticolNestedRows plans: one clone of the inner content
//  per inner column, shifted up by what the columns before it have shown and
//  clipped to the column box (the multicolFragmentRow pattern, with rows).
//  Also the environment channel that carries the outer cuts down to the
//  inner container.
//

// SwiftUI for the stacks, the frame/clip modifiers and the environment key.
import SwiftUI

/// The rows of one inner multicol container that an outer column edge cuts.
struct MulticolRowWindows<Content: View>: View {
    /// MulticolNestedRows.rows of this container.
    let rows: [MulticolNestedRows.Row]
    /// The inner used column width and gap (css-multicol-1 §3).
    let columnWidthPx: CGFloat
    let gapPx: CGFloat
    /// The inner content strip, composed once per column.
    @ViewBuilder let content: () -> Content

    var body: some View {
        // Rows stack flush: together they are the unbroken inner box, which
        // the outer slices then cut exactly between two rows.
        VStack(alignment: .leading, spacing: 0) {
            ForEach(rows, id: \.index) { row in
                HStack(alignment: .top, spacing: gapPx) {
                    ForEach(row.windows, id: \.column) { window in
                        content()
                            // Cuts further down belong to this container's
                            // own columns, which no plan models yet.
                            .environment(\.multicolNestedCuts, [:])
                            // Offset before the frame: the frame then clips
                            // the shifted strip to this column's band.
                            .offset(y: -CGFloat(window.consumedPx))
                            .frame(width: columnWidthPx, height: CGFloat(row.heightPx),
                                   alignment: .topLeading)
                            .clipped()
                    }
                }
                // A short last row still takes its full height.
                .frame(height: CGFloat(row.heightPx), alignment: .topLeading)
            }
        }
    }
}

/// Outer cuts by inner container id; empty outside a cut column.
private struct MulticolNestedCutsKey: EnvironmentKey {
    static let defaultValue: [String: MulticolNestedRows.Cuts] = [:]
}

extension EnvironmentValues {
    /// Published by the outer container's fragment row for the subtree of
    /// its child (MulticolNestedRows.cuts), read by the inner container.
    var multicolNestedCuts: [String: MulticolNestedRows.Cuts] {
        get { self[MulticolNestedCutsKey.self] }
        set { self[MulticolNestedCutsKey.self] = newValue }
    }
}
