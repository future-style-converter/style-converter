// typography/inline — wave 59 (lane L3): `backdrop-filter` on an inline box.
import SwiftUI

/// filter-effects-2 §2 filters what lies under the border box. For a box in
/// several pieces Chrome takes the one rectangle around all of them, with the
/// corners of that rectangle: in its picture of filter-effects/backdrop-filter-
/// border-radius-change the letter beside the short first line is blurred too.
///
/// Limit: the first pass leaves out the whole paragraph, not only this box, so a
/// box over its own neighbours' letters would not filter them.
/// Twin: InlineBackdrop.kt.
struct InlineBackdrop: View {
    let plan: BackdropPlan
    let radius: BorderRadiusConfig
    /// The rectangle around the pieces, in the text's own space.
    let around: CGRect

    var body: some View {
        Color.clear
            .frame(width: around.width, height: around.height)
            .modifier(BackdropApplier(plan: plan, radius: radius))
            .offset(x: around.minX, y: around.minY)
    }

    /// The filter `properties` declare, or nil for none and for one that changes nothing.
    static func plan(of properties: [IRProperty]) -> BackdropPlan? {
        guard let chain = FilterExtractor.extract(from: properties.filter { $0.type == "BackdropFilter" })?.backdrop,
              !chain.isEmpty else { return nil }
        return shown(BackdropPlan.plan(from: chain))
    }

    /// `plan`, or nil when it draws nothing; a refused chain is named in the log.
    static func shown(_ plan: BackdropPlan) -> BackdropPlan? {
        BackdropLog.reportOnce(plan)
        return plan.isIdentity ? nil : plan
    }

    /// The rectangle around `pieces`, all `height` high.
    static func around(_ pieces: [(left: CGFloat, top: CGFloat, width: CGFloat)], height: CGFloat) -> CGRect? {
        guard let left = pieces.map(\.left).min(), let top = pieces.map(\.top).min(),
              let right = pieces.map({ $0.left + $0.width }).max(),
              let last = pieces.map(\.top).max() else { return nil }
        return CGRect(x: left, y: top, width: right - left, height: last + height - top)
    }
}

/// Leaves a paragraph with a filtered box out of the first pass, which draws the backdrop.
struct HiddenFromBackdrop: ViewModifier {
    let isActive: Bool
    @Environment(\.backdropPass) private var pass

    func body(content: Content) -> some View {
        content.opacity(isActive && isSampling ? 0 : 1)
    }

    private var isSampling: Bool {
        if case .sampling = pass { return true }
        return false
    }
}
