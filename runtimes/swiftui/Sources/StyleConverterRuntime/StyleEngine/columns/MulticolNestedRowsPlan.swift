//
//  MulticolNestedRowsPlan.swift
//  StyleEngine/columns — wave 58 lane L3 (U1-nested-rows).
//
//  How the renderer asks MulticolNestedRows: with the fragment plans
//  (ColumnsApplier.FragmentPlan) it already holds. Split from the pure file
//  to keep both short.
//

// CoreGraphics for the CGFloat fields of the fragment plan.
import CoreGraphics

// The two call sites of the renderer, kept here so that it holds one line each.
extension MulticolNestedRows {

    /// The cuts the uniform fragment `plan` of an outer container makes in
    /// its only child. Empty for a plan whose fragments are not plain bands
    /// of one strip (cloned decorations, vertical columns).
    static func cuts(in child: IRComponent, plan: ColumnsApplier.FragmentPlan) -> [String: Cuts] {
        guard !plan.vertical, plan.cloneDeclaredHeightsPx == nil else { return [:] }
        return cuts(in: child, columnHeightPx: Double(plan.columnBlockSizePx))
    }

    /// The rows of an inner container whose own uniform `plan` an outer edge
    /// cuts, or nil when it is not cut or a fact is missing.
    static func rows(cuts: Cuts?, plan: ColumnsApplier.FragmentPlan, child: IRComponent,
                     columnCount: Int?) -> [Row]? {
        guard let cuts else { return nil }
        guard let columnCount, !plan.vertical, plan.cloneDeclaredHeightsPx == nil,
              let contentPx = flowHeightPx(child) else {
            return unplanned("its content height, count or direction is not proven")
        }
        let rows = rows(cuts: cuts, innerHeightPx: Double(plan.columnBlockSizePx),
                        contentPx: contentPx, columnCount: columnCount)
        return rows.isEmpty ? unplanned("no row has a height") : rows
    }

    /// The limit, named in the log: a container that an outer edge cuts but
    /// that has no fragment plan of its own (its content fits in its declared
    /// height, so `ColumnsApplier.fragmentPlan` is nil) keeps the old render,
    /// one run of columns that the outer slices cut.
    static func noteCutWithoutPlan(cuts: Cuts?, hasPlan: Bool) {
        if cuts != nil, !hasPlan { _ = unplanned("it has no fragment plan (its content fits)") }
    }

    /// Logs once per reason why a cut container keeps its old render; nil.
    private static func unplanned(_ reason: String) -> [Row]? {
        _ = PropertyTracker.logOnce(
            key: "multicol-nested-rows:" + reason,
            message: "multicol: a container cut by an outer column edge is not drawn as rows — " + reason)
        return nil
    }
}
