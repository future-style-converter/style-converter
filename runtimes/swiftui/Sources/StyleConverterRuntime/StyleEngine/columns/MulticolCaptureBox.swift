//
//  MulticolCaptureBox.swift
//  StyleEngine/columns — wave 56 lane L17.
//
//  The used box of a multicol container, as the passes of this lane need it
//  before layout: content size, gap and §3 columns. ComponentRenderer only
//  builds it (WPT capture only, like every multicol pass since wave 21) and
//  asks it questions; the gates live here.
//

// CoreGraphics for CGFloat (the renderer's size lane answers in it).
import CoreGraphics

/// The resolved facts of one block-level, horizontal multicol container.
struct MulticolCaptureBox {
    /// The container's typed `column-*` values.
    let columns: ColumnsConfig
    /// The §3 used columns (count and width).
    let used: MulticolMath.UsedColumns
    /// The used column gap in px.
    let gapPx: Double
    /// The definite content width.
    let widthPx: Double
    /// The definite content height, or nil for auto.
    let heightPx: Double?
    /// The font size its children inherit.
    let fontSizePx: Double

    /// Nil for a box that is no multicol container, or has no definite width.
    ///
    /// - Parameters:
    ///   - properties: the container's own resolved properties.
    ///   - gapPx: the renderer's `multicolUsedGapPx`, the one gap resolver.
    init?(style: ComponentStyle, properties: [IRProperty], gapPx: CGFloat) {
        // Flex and grid boxes keep their own layout (css-multicol-1 §2).
        guard let columns = style.columns, columns.isMulticolContainer, style.layout.display == .block,
              // Vertical text stacks its columns downward: not modelled here.
              WritingModeExtractor.extract(from: properties)?.isVertical != true,
              let width = ContainingBlockBasis.contentBox(style: style, vertical: false).map(Double.init),
              let used = MulticolMath.usedColumns(availableWidthPx: width, requestedCount: columns.count,
                                                  requestedWidthPx: columns.widthPx, gapPx: Double(gapPx))
        else { return nil }
        self.columns = columns
        self.used = used
        self.gapPx = Double(gapPx)
        widthPx = width
        heightPx = ContainingBlockBasis.contentBox(style: style, vertical: true).map(Double.init)
        fontSizePx = Double(style.spacing.context.fontSizePx)
    }

    /// The sliced-children plan and the content width it was made for, or
    /// nil when no child is cut (MulticolSlicePlan has the rules).
    ///
    /// - Parameters:
    ///   - children: the in-flow children, in the order they are composed.
    func slicePlan(children: [IRComponent]) -> (plan: MulticolSlicePlan, widthPx: Double)? {
        let specs = MulticolSpannerFlow.specsFor(children: children)
        let box = MulticolSlicePlan.Container(used: used, gapPx: gapPx, widthPx: widthPx, heightPx: heightPx,
                                              fillAuto: columns.fillAuto, fontSizePx: fontSizePx)
        return MulticolSlicePlan.run(children: children, specs: specs, in: box)
            .map { ($0, widthPx) }
    }
}
