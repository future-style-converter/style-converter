//
//  PageBoxSizesTests.swift
//  Wave 64 — how wide and how high boxes of ordinary pages are. Twin: PageBoxSizesTest.kt.
//

import SwiftUI
import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

final class PageBoxSizesTests: XCTestCase {

    private func p(_ type: String, _ word: String) -> IRProperty { IRProperty(type: type, data: .string(word)) }
    private func px(_ type: String, _ px: Double) -> IRProperty { IRProperty(type: type, data: .object(["px": .double(px)])) }

    private func box(_ id: String, _ properties: [IRProperty], text: String? = nil, _ children: [IRComponent]? = nil) -> IRComponent {
        IRComponent(id: id, name: id, properties: properties, selectors: nil, media: nil, children: children, slot: nil,
                    text: text, pseudos: nil, meta: nil)
    }

    /// `flex: 0 0 80px` with 14px of padding is 108px wide once the row is solved; the basis must not say 80 again.
    func testASolvedItemHasNoBasisInPx() {
        let basis = IRProperty(type: "FlexBasis", data: .object(["value": .object(["px": .double(80)]), "normalizedPixels": .double(80)]))
        let sized = FlexRowContent.sized(box("a", [basis, px("PaddingLeft", 14), px("PaddingRight", 14)]), 108)
        XCTAssertFalse(sized.properties.contains { $0.type == "FlexBasis" })
    }

    /// css-grid-1 §11.5: a `minmax(70px, auto)` row is as high as its content, and never lower than 70px.
    func testRowsBetweenALeastHeightAndTheirContent() {
        let rows = GridTrackMath.rowHeights(template: nil, autoRows: .minmax(min: 70, max: nil), rowCount: 2,
                                            items: [(cell: GridCell(col: 0, row: 0, colSpan: 1, rowSpan: 1), height: 34), (cell: GridCell(col: 0, row: 1, colSpan: 1, rowSpan: 1), height: 88)])
        XCTAssertEqual(rows, [70, 88])
    }

    /// css-flexbox-1 §9.4 step 11: the outer size is the line's, so 12px of margin on each side make the box 24px narrower.
    func testAStretchedItemLeavesRoomForItsMargins() {
        XCTAssertEqual(FlexAutoMargins.bleed([px("MarginLeft", 12), px("MarginRight", 12)], horizontal: true), -24)
        XCTAssertEqual(FlexAutoMargins.bleed([px("MarginLeft", -12)], horizontal: true), 12)
    }

    /// Six cards of 90px with 10px under each, in three columns: 600 / 3, the last margin counted too (css-multicol-1 §7.1).
    func testColumnsAreNoLowerThanAnEqualShare() {
        let cards = MulticolWholeBoxes.columns(heights: [90, 100, 100, 100, 100, 100], count: 3, leads: [0, 10, 10, 10, 10, 10], trail: 10)
        XCTAssertEqual(cards.height, 200)
        XCTAssertEqual(cards.slots.map(\.columnIndex), [0, 0, 1, 1, 2, 2])
        XCTAssertEqual(cards.slots.map(\.yOffsetPx), [0, 90, -10, 90, -10, 90])
    }

    /// A heading over all columns, then boxes that stay whole: the columns begin below it, with their rule.
    func testColumnsBeginBelowTheHeadingAcrossThem() {
        let avoid = p("BreakInside", "AVOID")
        let words = box("w", [], text: "words"), card = box("c", [px("Height", 60), avoid])
        let columns = IRProperty(type: "ColumnCount", data: .int(2)), rule = p("ColumnRuleStyle", "SOLID")
        let out = ColumnTextAmongBlocks.blocks(box("a", [columns, rule], [box("h", [p("ColumnSpan", "ALL")], text: "Guide"), words, card, words]))
        XCTAssertEqual(out.children?.count, 2)
        XCTAssertEqual(out.children?.last?.children?.map(\.id), ["w", "c", "w"])
        XCTAssertTrue(out.children?.last?.properties.contains { $0.type == "ColumnRuleStyle" } == true)
        XCTAssertFalse(out.properties.contains { $0.type.hasPrefix("Column") })
    }

    /// A child's ground over the round corner casts no shadow of its own (css-backgrounds-3 §6.1).
    func testAGroundOverARoundCornerIsSeen() {
        let round = [px("BorderTopLeftRadius", 10)]
        let shadow = IRProperty(type: "BoxShadow", data: .array([.object(["x": .object(["px": .double(0)]), "y": .object(["px": .double(2)]),
                                                                           "blur": .object(["px": .double(8)])])]))
        let ground = IRProperty(type: "BackgroundColor", data: .object(["srgb": .object(["r": .double(1), "g": .double(0), "b": .double(0)])]))
        func covers(_ own: [IRProperty], _ child: [IRProperty]) -> Bool {
            BoxShadowConfig.coversCorners(box("a", own, [box("b", child)]), StyleBuilder.build(from: own))
        }
        XCTAssertTrue(covers(round + [shadow], [ground]))
        XCTAssertFalse(covers(round + [shadow], []))
        XCTAssertFalse(covers([shadow], [ground]))
        XCTAssertFalse(covers(round + [shadow, p("OverflowX", "HIDDEN"), p("OverflowY", "HIDDEN")], [ground]))
    }

    /// Two floats beside each other and one that clears the left one only need the calculator, a heading before them or not.
    func testAClearingFloatIsPlacedByTheCalculator() {
        func float(_ id: String, _ side: String, _ width: Double, _ more: [IRProperty] = []) -> IRComponent {
            box(id, [p("Float", side), IRProperty(type: "Width", data: .double(width)), px("Height", 40)] + more)
        }
        let floats = [float("l", "LEFT", 60), float("r", "RIGHT", 36), float("c", "LEFT", 60, [p("Clear", "LEFT")])]
        let host = FloatFlowHost.applied(box("a", [p("Display", "FLOW_ROOT")], [box("h", [], text: "Title")] + floats))
        XCTAssertEqual(host.meta?.floatFlow, .onlyFloats)
    }
}
