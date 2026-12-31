//
//  AbsposMaxWidth.swift
//  StyleEngine/layout/position — wave 62: the width of an absolute box with `width: auto`
//  and a `max-width`: a toast, a bubble.
//
//  CSS 2.1 §10.3.7 makes such a box as wide as its content on one line, or as the room there
//  is, and §10.4 then lays it out again with `max-width` as its width when that is less. The
//  frame knew the limit only after the lines were broken for the whole room: the box had the
//  height of the wider text, and its lines were broken a second time inside.
//
//  Only a box whose content does not fit on one line gets a width; any other keeps its own.
//  A vertical box keeps its own as well: there the width counts the columns, not the line.
//

import CoreGraphics

enum AbsposMaxWidth {

    /// `content` is asked only when the rule applies: the outer width of a box on one line, and the least.
    /// `staticRoom` is what a box without left and right has from its place to the edge (§10.3.7, StaticPlaceShift).
    static func filling(_ style: ComponentStyle, _ box: IRComponent, containing: CGFloat, insets: InsetRect?, staticRoom: CGFloat? = nil,
                        content: (IRComponent) -> TableFittedColumns.Want?) -> SizeConfig {
        var size = style.size
        guard size.width == nil || size.width == .auto, size.aspectRatio == nil,
              let limit = SizeApplierResolve.constraint(size.maxWidth, ctx: style.spacing.context, parent: containing),
              let want = content(inFlow(box)) else { return size }
        let band = StyleBuilder.contentBoxInflation(style).h
        let between = containing - (insets?.left ?? 0) - (insets?.right ?? 0)
        let room = min(between, staticRoom ?? between) - (FlexItemExtent.margins(box) ?? 0)
        if let used = wrapped(line: CGFloat(want.line), least: CGFloat(want.least), room: room, most: limit + band) {
            size.width = .exact(px: Double(SizeApplierMath.declaredFromFrame(used, inflate: band)))
        }
        return size
    }

    /// The used width of a box that breaks its line, nil for one that need not.
    static func wrapped(line: CGFloat, least: CGFloat, room: CGFloat, most: CGFloat) -> CGFloat? {
        let used = min(max(least, room), most)
        return line > used + 0.02 ? used : nil
    }

    /// `box` as its content sees it: one out of the flow has no width for those that measure a line. Its margins are
    /// left out as well, they are no part of its width.
    static func inFlow(_ box: IRComponent) -> IRComponent {
        box.withProperties(box.properties.filter { $0.type != "Position" && !$0.type.hasPrefix("Margin") })
    }
}
