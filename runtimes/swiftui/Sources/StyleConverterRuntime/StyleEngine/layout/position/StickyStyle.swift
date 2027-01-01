//
//  StickyStyle.swift
//  StyleEngine/layout/position — wave 63: one sticky box, ready to be moved.
//
//  `offset` is the only place that reads geometry. It runs in the pass that draws the box: SwiftUI asks it again when the
//  page scrolls, and nobody's body. All numbers are in the page's own coordinates, so none hangs on what is placed first.
//

import SwiftUI

struct StickyStyle: Equatable, Sendable {
    let id: String
    let insets: StickyInsets
    /// The box's own margins, also when the page collapsed them away (`leading` = left).
    let margins: EdgeInsets
    let around: StickyAround
    let block: StickyBlock
    /// For a layer of a table: the part it is moved with.
    var part: Part?

    struct Part: Equatable, Sendable {
        /// Where the part stands in the table; nil until the table is laid out.
        let place: CGRect?
        /// The sticky parts around it, whose shifts are not in `place`.
        let within: [String]
    }

    /// The way from the normal place to where the box stands now (css-position-3 §3.4). Right and down are positive.
    func offset(_ box: GeometryProxy) -> CGSize {
        let moved = StickySpace.moved(around.moves, box), movedInBlock = StickySpace.moved(around.movesInBlock, box)
        // In the coordinates of the page. That includes the shifts of the sticky boxes around this one, and not its own.
        let own = Self.frame(box, StylePageSpace.space, moved)
        let block = Self.edges(of: self.block, box, own, movedInBlock), view = view(box, own, moved)
        guard let place = whole(box, own, movedInBlock) else { return .zero }
        let down = StickyShift.of(
            box: place.minY, size: place.height, marginMin: margins.top, marginMax: margins.bottom,
            blockMin: block.minY, blockMax: block.maxY, viewMin: view.minY, viewMax: view.maxY,
            insetMin: insets.top?.used(of: view.height), insetMax: insets.bottom?.used(of: view.height), maxWins: false)
        guard insets.left != nil || insets.right != nil else { return CGSize(width: 0, height: down) }
        let across = StickyShift.of(
            box: place.minX, size: place.width, marginMin: margins.leading, marginMax: margins.trailing,
            blockMin: block.minX, blockMax: block.maxX, viewMin: view.minX, viewMax: view.maxX,
            insetMin: insets.left?.used(of: view.width), insetMax: insets.right?.used(of: view.width), maxWins: self.block.isRTL)
        return CGSize(width: across, height: down)
    }

    /// The box as it was laid out: css-position-3 §3.4 knows no transform, so the way of those between it and `space` is
    /// taken off. A box names its spaces inside its own transform, so that one is not among them.
    private static func frame(_ box: GeometryProxy, _ space: CoordinateSpace, _ moved: CGSize) -> CGRect {
        let at = box.frame(in: space), size = box.size
        return CGRect(x: at.midX - moved.width - size.width / 2, y: at.midY - moved.height - size.height / 2,
                      width: size.width, height: size.height)
    }

    /// Of a layer in a table the place of the whole part, in the coordinates of `own`.
    private func whole(_ box: GeometryProxy, _ own: CGRect, _ moved: CGSize) -> CGRect? {
        guard let part else { return own }
        guard let place = part.place else { return nil }
        let inTable = Self.frame(box, .named(StickySpace.start(block.id)), moved), shifted = StickySpace.shifted(part.within, box)
        return CGRect(x: own.minX + place.minX - (inTable.minX - shifted.width), y: own.minY + place.minY - (inTable.minY - shifted.height),
                      width: place.width, height: place.height)
    }

    /// The content box of `block`, in the coordinates of `place`. `moved`: by the transforms inside the block.
    private static func edges(of block: StickyBlock, _ box: GeometryProxy, _ place: CGRect, _ moved: CGSize) -> CGRect {
        let shifted = StickySpace.shifted(block.shifts, box)
        let moved = CGSize(width: moved.width + shifted.width, height: moved.height + shifted.height)
        let start = frame(box, .named(StickySpace.start(block.id)), moved), end = frame(box, .named(StickySpace.end(block.id)), moved)
        let left = place.minX - start.minX + block.bands.leading, top = place.minY - start.minY + block.bands.top
        let right = place.maxX - end.maxX - block.bands.trailing, bottom = place.maxY - end.maxY - block.bands.bottom
        return CGRect(x: left, y: top, width: right - left, height: bottom - top)
    }

    /// The scrollport. An inner one stands at rest here, whatever the page does.
    private func view(_ box: GeometryProxy, _ place: CGRect, _ moved: CGSize) -> CGRect {
        if let scroller = around.scroller { return Self.edges(of: scroller, box, place, moved) }
        // The page does not scroll sideways. Pulled down past its top it counts as not scrolled: the box goes along with it.
        let scrolled = around.screen.window.map { max(0, place.minY - Self.frame(box, .named($0), moved).minY) } ?? 0
        return CGRect(x: 0, y: scrolled, width: around.screen.width, height: around.screen.height)
    }
}

extension StickyStyle {

    #if DEBUG
    /// How often a component of a page with a sticky box, or the page itself, was evaluated. A test scrolls and counts.
    private(set) static var asked = 0
    #endif

    /// Nothing in a release build.
    static func countOne() {
        #if DEBUG
        asked += 1
        #endif
    }

    /// nil for a box that does not stick: another position, no inset, refused, or nothing known around it.
    /// `style` still holds the declared margins; `properties` are the ones in force, inherited ones included.
    static func of(_ box: IRComponent, _ style: ComponentStyle, properties: [IRProperty], around: StickyAround?,
                   insideList: Bool) -> StickyStyle? {
        guard let around, !ContentsUnboxing.isDisplayContents(box.properties) else { return nil }
        countOne()
        guard style.layout7?.position == .sticky, !around.refused.contains(box.id) else { return nil }
        let isRTL = DirectionExtractor.extract(from: properties)?.direction == .rightToLeft
        let insets = StickyInsets.of(properties, isRTL: isRTL)
        guard insets.hasAny, !insets.isUnread else { return nil }
        guard let block = around.block else {
            _ = PropertyTracker.logOnce(key: "sticky:no-box:\(box.id)", message: StickyRefusal.message([box.id: StickyRefusal.noBox]) ?? "")
            return nil
        }
        return StickyStyle(id: box.id, insets: insets, margins: margins(box, style, properties, insideList),
                           around: around, block: block)
    }

    /// Declared, or the browser's own where nothing is declared. `auto` is 0; a share is of the containing block's width.
    private static func margins(_ box: IRComponent, _ style: ComponentStyle, _ properties: [IRProperty], _ insideList: Bool) -> EdgeInsets {
        let context = style.spacing.context, declared = style.spacing.margin
        func px(_ side: LengthValue?) -> CGFloat {
            side.map { BlockFillMargins.usedPx($0, containingWidth: context.containingBlockWidth, context: context) } ?? 0
        }
        // A list in a list has no margins of its own (UABlockEdgeContext).
        let isPlain = insideList && UABlockEdgeContext.isList(box)
        let sheet = isPlain ? (top: 0, bottom: 0) : UABlockMargin.effectiveVertical(
            tag: box.meta?.sourceTag, properties: properties, ownFontSizePx: CGFloat(context.fontSizePx))
        return EdgeInsets(top: px(declared?.top) + sheet.top, leading: px(declared?.left),
                          bottom: px(declared?.bottom) + sheet.bottom, trailing: px(declared?.right))
    }
}
