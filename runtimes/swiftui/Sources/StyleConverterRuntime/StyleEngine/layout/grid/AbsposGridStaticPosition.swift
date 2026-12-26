//
//  AbsposGridStaticPosition.swift
//  StyleConverterRuntime — wave 11 (lane IOS grid-abspos).
//
//  The STATIC POSITION of an absolutely-positioned child of a GRID
//  container. css-grid-1 §9: an abspos child is NOT a grid item — it is
//  out-of-flow and takes no grid cell (the renderer's wave-3 partition,
//  ComponentRenderer.isOutOfFlow, already keeps it out of grid
//  placement; the pins in AbsposGridStaticPositionTests re-assert that
//  for grid-shaped children). css-grid-1 §9.2: with auto insets its
//  static position is determined "as if it were the sole grid item in a
//  grid area whose edges coincide with the CONTENT edges of the grid
//  container" — i.e. the child self-aligns (align-self / justify-self,
//  defaulting to the container's align-items / justify-items,
//  css-align-3 §6.1) inside the container's CONTENT box.
//
//  Geometry: the wave-8 overlay ZStack anchors positioned children at
//  the PADDING-box corner (border-band inset — css-position-3 §3.1's
//  containing block for children WITH explicit insets, which is why the
//  anchor itself must not move). The §9.2 shift computed here therefore
//  starts from the padding-box corner: padding-start edge (padding box →
//  content box) + the sole-item alignment offset within the content
//  extent. Applied per axis, and ONLY on axes with NO explicit inset —
//  css-position-3 §3.5: a non-auto inset replaces the static position
//  on that axis (PositionApplier owns it then).
//
//  Shared-semantics contract: the Compose runtime carries the twin grid
//  static-position math (wave 57: AbsposGridArea on both, which also
//  knows the child's grid lines); both platforms pin IDENTICAL (childPx,
//  contentPx, alignment) → offset tables where the scenarios overlap
//  (the css-grid abspos/grid-abspos-staticpos-* WPT family), the same
//  discipline as the wave-10 flex AbsposStaticAlignment tables.
//

// CoreGraphics for CGFloat/CGSize in the view-level convenience.
import CoreGraphics

enum AbsposGridStaticPosition {

    // MARK: - alignment resolution

    /// Container-side items keyword → static-position alignment base.
    /// css-align-3 §6.1 for the abspos static position: only the
    /// positional keywords move the box — `stretch`/`normal` behave as
    /// `start` for an absolutely-positioned box (no stretching without
    /// two insets), `auto`/`baseline`/distribution keywords carry no
    /// static-position claim either. Nil → the caller keeps the start
    /// (content-box origin) anchor, which IS the §9.2 start outcome.
    static func base(ofItems keyword: AlignmentKeyword?) -> AbsposStaticAlignment.Base? {
        switch keyword {
        // start-family: start + the LTR self-start fold (the runtime's
        // horizontal-tb LTR normalization — same fold as the wire table
        // in AbsposStaticAlignment.baseOf).
        case .start, .selfStart:
            return .start
        // The lone center keyword.
        case .center:
            return .center
        // end-family: end + the LTR self-end fold. The converter folds
        // `flex-end` on *-items to .end already (FlexboxExtractor).
        case .end, .selfEnd:
            return .end
        // stretch/normal/auto/baseline/space-* → start behaviour (§6.1
        // abspos rules) — expressed as "no claim" so offset stays 0.
        default:
            return nil
        }
    }

    // MARK: - geometry

    /// The grid container's CONTENT extent on one axis — the §9.2
    /// alignment container. Box-sizing aware (wave 11): under an
    /// effective `box-sizing: content-box` (the WPT capture default, or
    /// an explicit declaration) the DECLARED size already IS the content
    /// box (css-sizing-3 §3), so it is used verbatim; under the
    /// unset/border-box status quo the content box is declared − padding
    /// − painted borders (CSS 2.1 §8.1), via the same resolver helpers
    /// the percent channels use so geometry can never disagree with
    /// paint. Nil when the container's size is indefinite or the
    /// subtraction degenerates (≤ 0) — the caller then degrades to the
    /// start outcome instead of inventing geometry.
    static func contentExtent(_ style: ComponentStyle, vertical: Bool) -> CGFloat? {
        // Definite declared size on this axis, resolved through the
        // shared basis lane (percent/vh handling identical to the
        // containing-block channels). Nil = indefinite → no extent.
        guard let declared = ContainingBlockBasis.definiteBorderBox(style: style,
                                                                    vertical: vertical)
        else { return nil }
        // content-box declaration: declared size IS the content extent.
        if style.size.boxSizing == .contentBox {
            // Degenerate (≤ 0) declarations publish nil, never negative.
            return declared > 0 ? declared : nil
        }
        // border-box status quo: subtract the padding band + painted
        // borders (border-style:none = used width 0, CSS 2.1 §8.5.3).
        let v = declared
            - ContainingBlockBasis.paddingBand(style: style, vertical: vertical)
            - ContainingBlockBasis.borderBand(style: style, vertical: vertical)
        // Over-padded boxes publish nil, never negative.
        return v > 0 ? v : nil
    }

    /// The container's resolved padding START edge (top or leading, px)
    /// — the padding-box → content-box shift on one axis. Rides the
    /// SAME resolver lane PaddingApplier paints with (percent padding
    /// resolves against the viewport width, the documented
    /// PaddingApplier fallback basis) so the shift always agrees with
    /// the painted inset.
    static func paddingStartEdge(_ style: ComponentStyle, top: Bool) -> CGFloat {
        // Block axis reads the top edge, inline axis the left edge.
        paddingEdge(style, top ? \.top : \.left)
    }

    /// One padding edge, resolved the way PaddingApplier paints it.
    static func paddingEdge(_ style: ComponentStyle, _ side: KeyPath<PaddingConfig, LengthValue>) -> CGFloat {
        // No padding config → the padding box IS the content box.
        guard let p = style.spacing.padding else { return 0 }
        // Shared resolution — mirrors ContainingBlockBasis.paddingBand
        // per edge, byte-for-byte.
        switch SpacingResolver.resolve(p[keyPath: side], ctx: style.spacing.context, isPadding: true) {
        case .px(let n):      return n
        case .percent(let f): return f * CGFloat(style.spacing.context.viewportWidth)
        case .auto, .skip:    return 0
        }
    }

    // MARK: - view-level convenience

    /// The shift (from the overlay's padding-box top-leading anchor) of one
    /// abspos child of a grid container: `AbsposGridArea.plan` says where the
    /// child stands in the content box, this adds the padding band. Zero when
    /// the parent is no grid container (the flex lane computes its own shift),
    /// and on an axis whose inset is not measured from a grid area: there
    /// PositionApplier offsets from the padding box, the untouched anchor.
    ///
    /// The declared child px is read as the FRAME extent (border-box status
    /// quo). A child or container without a definite extent cannot be aligned
    /// ahead of measurement (an image has no declared size): it stands at the
    /// start edge of its area, and AbsposGridMeasured adds the rest in layout.
    static func staticOffset(parentStyle: ComponentStyle,
                             containerProperties: [IRProperty],
                             childProperties: [IRProperty], hasItems: Bool = true) -> CGSize {
        guard parentStyle.layout7?.display == .grid else { return .zero }
        let plan = areaPlan(parentStyle: parentStyle, containerProperties: containerProperties,
                            childProperties: childProperties, hasItems: hasItems)
        let size = SizeExtractor.extract(from: childProperties)
        // SwiftUI mirrors the overlay under `direction: rtl`: its leading edge
        // is the right one, and an x offset runs to the left.
        let mirrored = isMirrored(containerProperties)
        let dx = shift(plan.x, child: exactPx(size.width), mirrored: mirrored,
                       content: contentExtent(parentStyle, vertical: false).map(Double.init),
                       padding: Double(paddingEdge(parentStyle, mirrored ? \.right : \.left)))
        let dy = shift(plan.y, child: exactPx(size.height), mirrored: false,
                       content: contentExtent(parentStyle, vertical: true).map(Double.init),
                       padding: Double(paddingStartEdge(parentStyle, top: true)))
        return CGSize(width: dx, height: dy)
    }

    /// The child's area and alignment, with the container's own gaps.
    /// `hasItems`: is there an item in the flow, which could size an `auto` track?
    static func areaPlan(parentStyle: ComponentStyle, containerProperties: [IRProperty],
                         childProperties: [IRProperty], hasItems: Bool = true) -> AbsposGridArea.Plan {
        let gap = GapApplier.resolve(parentStyle.spacing.gap, context: parentStyle.spacing.context)
        // Wave 59 (L8 U7): `fr` and `auto` tracks and named lines, as px and numbers.
        let mode = containerProperties.last { $0.type == "WritingMode" }
        let vertical = ValueExtractors.extractKeyword(mode?.data)?.uppercased().hasPrefix("VERTICAL") == true
        let container = AbsposGridTracks.container(
            containerProperties, inline: contentExtent(parentStyle, vertical: vertical).map(Double.init),
            block: contentExtent(parentStyle, vertical: !vertical).map(Double.init),
            columnGap: Double(gap.column), rowGap: Double(gap.row), hasItems: hasItems)
        return AbsposGridArea.plan(container: container,
                                   child: AbsposGridTracks.child(containerProperties, childProperties),
                                   columnGap: Double(gap.column), rowGap: Double(gap.row))
    }

    /// Does the container's `direction: rtl` mirror the overlay?
    static func isMirrored(_ containerProperties: [IRProperty]) -> Bool {
        containerProperties.last(where: { $0.type == "Direction" })?.data.stringValue?.uppercased() == "RTL"
    }

    /// One axis of the shift, from the anchor edge of the padding box.
    static func shift(_ axis: AbsposGridArea.Axis, child: Double?, mirrored: Bool,
                              content: Double?, padding: Double) -> Double {
        if axis.insetOwned { return axis.insetAnchor.map { padding + $0 } ?? 0 }
        guard let child, let content else {
            // Start of the area, when that edge is the anchor's; else the padding edge.
            return padding + (axis.reversed == mirrored ? axis.span.from : 0)
        }
        // From the anchor edge: the start distance when the axis runs that way.
        if axis.reversed == mirrored { return padding + axis.fromStart(child: child, content: content) }
        return padding + content - child - axis.fromStart(child: child, content: content)
    }

    /// A definite px size, nil for every other kind.
    private static func exactPx(_ value: LengthValue?) -> Double? {
        if case .exact(let px)? = value { return px }
        return nil
    }
}
