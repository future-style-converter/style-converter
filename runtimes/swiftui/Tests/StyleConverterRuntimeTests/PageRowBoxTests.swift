//
//  PageRowBoxTests.swift
//  Wave 60 (lane ios, fifth round) — boxes in rows, columns and grids.
//  The numbers are Chrome's for the same row of the page.
//

import XCTest
@testable import StyleConverterRuntime

final class PageRowBoxTests: XCTestCase {

    private static let red = (204, 0, 0), blue = (0, 102, 204), sky = (153, 204, 255), peach = (255, 204, 153), pale = (204, 221, 238), grey = (118, 118, 118)
    private typealias Rows = RowBoxExcerpts

    /// `::before { content: " "; display: table }` made a line of a space over the text.
    @MainActor
    func testAClearfixAddsNoLine() throws {
        try assertDrawn(Rows.clearfix, height: 36, nil, (1, 3, 62, 28))
    }

    /// A `display: none` box between two words broke the line.
    @MainActor
    func testAHiddenSiblingLeavesTheLineWhole() throws {
        try assertDrawn(Rows.hiddenSibling, height: 36, nil, (2, 3, 40, 12))
        try assertDrawn(Rows.termAndValue, height: 36, nil, (1, 3, 71, 12))
    }

    /// The generated bar was as wide as the page.
    @MainActor
    func testABarUnderAWordIsAsWideAsTheWord() throws {
        try assertDrawn(Rows.activeTab, height: 36, Self.red, (0, 15, 57, 17))
    }

    /// `align-content: normal` stretches the tracks and the lines.
    @MainActor
    func testRowsStretchInABoxOfADeclaredHeight() throws {
        try assertDrawn(Rows.gridRow, height: 36, Self.sky, (0, 0, 342, 35))
        try assertDrawn(Rows.gridRow, height: 36, Self.peach, (171, 0, 254, 35))
        try assertDrawn(Rows.wrapGrow, height: 72, Self.peach, (173, 0, 342, 34))
        try assertDrawn(Rows.wrapGrow, height: 72, Self.sky, (0, 0, 342, 71))
    }

    /// The items ran on under the limit, or took one column each.
    @MainActor
    func testAColumnWrapsAtItsMaxHeight() throws {
        try assertDrawn(Rows.columnWrap, height: 72, Self.sky, (0, 0, 66, 20))
        try assertDrawn(Rows.columnWrap, height: 72, Self.peach, (0, 22, 40, 42))
    }

    /// `50%` of a box as wide as its content is half of the content.
    @MainActor
    func testSharesOfAHuggingRowAreOfItsContent() throws {
        try assertDrawn(Rows.percentBasis, height: 36, Self.sky, (0, 0, 49, 35))
        try assertDrawn(Rows.percentBasis, height: 36, Self.peach, (49, 0, 98, 35))
        try assertDrawn(Rows.percentWidth, height: 36, Self.peach, (41, 0, 82, 35), within: 3)
    }

    /// The members kept the paragraph in one column.
    @MainActor
    func testAParagraphWithMembersFillsItsColumns() throws {
        try assertDrawn(Rows.columnsMembers, height: 72, Self.blue, (0, 19, 98, 30))
        try assertDrawn(Rows.columnsMembers, height: 72, nil, (0, 3, 332, 71))
    }

    /// A column ended behind a paragraph, and the margin at its top stayed.
    @MainActor
    func testParagraphsAreCutBetweenLines() throws {
        try assertDrawn(Rows.columnsParagraphs, height: 72, nil, (0, 3, 335, 46))
        try assertDrawn(Rows.columnsHeading, height: 72, nil, (0, 3, 335, 62))
    }

    /// `size="10"` is ten letters wide.
    @MainActor
    func testTheSizeOfAnInputIsItsWidth() throws {
        try assertDrawn(Rows.inputSize, height: 36, Self.grey, (0, 0, 83, 21), within: 3)
    }

    /// `margin-inline: auto 20px`: its end is the left side, by its own direction or its parent's.
    @MainActor
    func testMarginsOfARightToLeftBox() throws {
        try assertDrawn(Rows.rtlAuto, height: 36, Self.pale, (20, 0, 120, 16))
        try assertDrawn(Rows.rtlAutoIn, height: 36, Self.pale, (20, 0, 120, 16))
        try assertDrawn(Rows.rtlAutoIn, height: 36, Self.peach, (222, 16, 322, 32))
    }

    /// A `display: table` box hugs its list, and the title is as wide as the box.
    @MainActor
    func testATitleStandsInTheMiddleOfABoxAsWideAsItsList() throws {
        try assertDrawn(Rows.tableTitle, height: 72, nil, (8, 8, 162, 49))
        // The first line is the title.
        let title = try XCTUnwrap(PageDrawing.of(Rows.tableTitle, width: 342, height: 72).ink(in: CGRect(x: 0, y: 0, width: 342, height: 20)))
        XCTAssertEqual(title.minX, 57, accuracy: 2)
        XCTAssertEqual(title.maxX, 111, accuracy: 2)
    }

    /// `border-start-start-radius` of a right-to-left box is at the top right: 14px there, none at the bottom right.
    @MainActor
    func testFlowNamedCornersFollowTheBox() throws {
        let drawing = try PageDrawing.of(Rows.rtlCorners, width: 342, height: 36)
        func filled(_ x: CGFloat, _ y: CGFloat) -> Bool { drawing.bounds(Self.sky, in: CGRect(x: x, y: y, width: 1, height: 1)) != nil }
        XCTAssertFalse(filled(137, 2))
        XCTAssertTrue(filled(137, 25))
        XCTAssertFalse(filled(1, 26))
        XCTAssertTrue(filled(2, 2))
    }

    /// The corner is of the box's own direction, not of the text around it.
    func testAFlowNamedCornerFollowsTheBoxItIsOn() {
        let corner = IRProperty(type: "BorderStartStartRadius", data: .object(["px": .double(14)]))
        for (direction, name) in [("RTL", "BorderTopRightRadius"), ("LTR", "BorderTopLeftRadius")] {
            let own = [IRProperty(type: "Direction", data: .string(direction)), corner]
            XCTAssertTrue(FlowBorderSides.physical(own).contains { $0.type == name }, direction)
        }
    }
}
