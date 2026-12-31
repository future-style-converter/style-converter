//
//  PositionedRtlOrigin.swift
//  StyleEngine/layout/position — wave 56 (lane L5, U5).
//
//  The PHYSICAL left/right origin of an out-of-flow box inside an RTL
//  container. Twin of the Compose runtime's PositionedParentRtlOrigin.kt.
//
//  ## The measured defect (wave56-open, ios)
//  selectors/dir-style-02a rows 6 and 9: a 358px `position: absolute;
//  direction: rtl` box holds a run at `left: 4.61px` and its full stop at
//  `left: 0`. iOS painted both at the RIGHT edge, in mirrored order (ink
//  ending at x373 where the reference starts at x16). css-writing-modes/
//  dynamic-offset-rtl-001 has the same shape: `left: 70px` landed 70px from
//  the right edge of its 100px parent.
//
//  Why: SwiftUI resolves a frame's `.leading` alignment AND the x of
//  `.offset` in the ambient layoutDirection, and `direction: rtl` on the
//  container is what sets that environment (TypographyApplier). So the whole
//  placement PositionApplier builds is mirrored: x' = W − w − left.
//
//  ## What the spec says
//  CSS 2.1 §10.3.7 / css-position-3 §3.1: `left` is the offset from the
//  containing block's LEFT edge whatever its `direction`. Only the LOGICAL
//  insets follow the direction (css-logical-1 §4.1) — and those the mirror
//  gets right, because PositionExtractor folds them as LTR first.
//
//  ## The fix
//  A box with exactly one physical inline inset is placed under a FORCED
//  left-to-right environment, and its own subtree gets the ambient direction
//  back, so nothing inside the box can tell. Left-to-right containers keep
//  the exact modifier chain they had.
//

import SwiftUI

/// The decision, pure over the IR (pinned in PositionedRtlOriginTests).
enum PositionedRtlOrigin: Equatable {
    /// Exactly one of `left` / `right`, in px: place it physically.
    case physical
    /// No physical inline inset. For a logical one the mirror IS the spec's
    /// answer (inset-inline-start under RTL measures from the right edge),
    /// and an all-auto box keeps its direction-relative static position.
    case directionRelative
    /// Wave 58 (L44): logical insets only, on a box that declares `direction`.
    /// css-logical-1 §4.3 maps them by the box's own direction, which need not
    /// be the container's. Read for relative boxes (RelativeOffsetPlacement).
    case ownDirection(isRTL: Bool)
    /// More than one inline inset, at least one physical: CSS 2.1 §10.3.7
    /// drops `left` under RTL. Not modelled — today's placement stays, with a
    /// breadcrumb. The Compose twin declines `left` + `right` too.
    case bothInsets
    /// A percentage or otherwise non-px inset. No RTL carrier in the corpus,
    /// so today's (mirrored) placement stays, with a breadcrumb.
    case notPx

    /// Read the box's OWN declarations. `component.properties` rather than
    /// the folded LayoutAggregate: the aggregate has already merged the
    /// logical sides into left/right, and the difference is the whole point.
    static func decide(_ properties: [IRProperty]) -> PositionedRtlOrigin {
        // A logical inset resolves to one of the two physical sides, so next
        // to a physical one it is a second inset on the same axis.
        let logical = isDeclared("InsetInlineStart", properties)
            || isDeclared("InsetInlineEnd", properties)
        // The strict `{"px": N}` reader AbsposInsetStretch sizes with: nil
        // for `auto`, a percentage or a calc().
        let px = AbsposInsetStretch.strictInsets(from: properties)
        let declaredLeft = isDeclared("Left", properties)
        let declaredRight = isDeclared("Right", properties)
        switch (declaredLeft, declaredRight) {
        case (false, false):
            let own = ValueExtractors.normalize(ValueExtractors.extractKeyword(
                properties.last(where: { $0.type == "Direction" })?.data))
            return logical && !own.isEmpty ? .ownDirection(isRTL: own == "RTL") : .directionRelative
        case (true, true):   return .bothInsets
        case (true, false) where logical, (false, true) where logical: return .bothInsets
        case (true, false):  return px?.left != nil ? .physical : .notPx
        case (false, true):  return px?.right != nil ? .physical : .notPx
        }
    }

    /// Is this side declared with anything but `auto`? The last declaration
    /// wins, as in the extractors' fold.
    private static func isDeclared(_ type: String, _ properties: [IRProperty]) -> Bool {
        guard let data = properties.last(where: { $0.type == type })?.data else { return false }
        return ValueExtractors.normalize(ValueExtractors.extractKeyword(data)) != "AUTO"
    }

    /// What a declined shape records when it meets an RTL container.
    var breadcrumb: String? {
        switch self {
        case .physical, .directionRelative, .ownDirection: return nil
        case .bothInsets: return "[PositionedRtlOrigin] two inline insets under direction:rtl — §10.3.7 over-constraint not modelled"
        case .notPx:      return "[PositionedRtlOrigin] non-px left/right under direction:rtl — placed from the mirrored edge"
        }
    }
}

/// PositionApplier's anchored offset, made physical when it must be. A
/// ViewModifier because the applier is a static function and only a modifier
/// can read the ambient direction (the PercentInsetPositioned pattern).
struct AnchoredInsetPlacement: ViewModifier {
    /// The CONTAINER's direction: this modifier sits outside the box's own
    /// typography chain, so the box's own `direction` is not visible here.
    @Environment(\.layoutDirection) private var ambient

    /// The box's decision.
    let origin: PositionedRtlOrigin
    /// The corner and offset PositionApplier resolved from the insets.
    let alignment: Alignment
    let dx: CGFloat
    let dy: CGFloat

    func body(content: Content) -> some View {
        // A declined shape under RTL is named, once.
        let _ = logDecline()
        if ambient == .rightToLeft, origin == .physical {
            content
                // The box and everything in it keep the container's direction.
                .environment(\.layoutDirection, ambient)
                // `minWidth: 0` pins the frame to the PROPOSED width (the
                // containing block's) even under a wider box; without it the
                // frame would grow with the box and the RTL stack around it
                // would push the surplus out on the wrong side.
                .frame(minWidth: 0, maxWidth: .infinity,
                       minHeight: alignment.vertical == .bottom ? 0 : nil, maxHeight: .infinity, alignment: alignment)
                .offset(x: dx, y: dy)
                // Outermost: a frame resolves `.leading`, and an offset its
                // x, in the environment installed AROUND them.
                .environment(\.layoutDirection, .leftToRight)
        } else {
            content
                // Flow-filling frame so we can anchor to a corner of whatever
                // ZStack mounts this box (parent overlay for absolute,
                // canvas-root FixedHoistOverlay for hoisted roots).
                // Wave 62: hung from the right or the bottom, a box larger than its containing block sticks out on
                // the other side (CSS 2.1 §10.3.7); without the 0 the frame grew with it, away from that edge.
                .frame(minWidth: alignment.horizontal == .trailing ? 0 : nil, maxWidth: .infinity,
                       minHeight: alignment.vertical == .bottom ? 0 : nil, maxHeight: .infinity, alignment: alignment)
                .offset(x: dx, y: dy)
        }
    }

    /// Record why a box under an RTL container was not placed physically.
    private func logDecline() {
        guard ambient == .rightToLeft, let message = origin.breadcrumb else { return }
        PropertyTracker.logOnce(key: "positioned-rtl-origin-\(origin)", message: message)
    }
}
