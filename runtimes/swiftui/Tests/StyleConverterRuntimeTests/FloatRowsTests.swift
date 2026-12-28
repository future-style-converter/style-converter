//
//  FloatRowsTests.swift
//  Wave 60 (lane ios, sixth round) — floats after words, in lists and cells, and beside the next block.
//  The numbers are Chrome's for the same row of the page.
//

import XCTest
@testable import StyleConverterRuntime

final class FloatRowsTests: XCTestCase {

    private typealias Rows = FloatRowExcerpts
    private static let line = (153, 153, 153), link = (0, 102, 204)

    /// `Total <span style="float: right">`: the price stood below the word.
    @MainActor
    func testAFloatBehindWordsStandsOnTheirLine() throws {
        try assertDrawn(Rows.total, height: 36, nil, (1, 3, 341, 30))
        try assertDrawn(Rows.prices, height: 72, nil, (1, 3, 341, 46))
    }

    /// The float reaches past its own short block into the next paragraph.
    @MainActor
    func testTheNextParagraphStandsBesideTheFloatOfTheOneBefore() throws {
        try assertDrawn(Rows.next, height: 144, nil, (0, 3, 337, 116))
    }

    /// The bullets hang before the shortened lines.
    @MainActor
    func testListsStandBesideAFloat() throws {
        try assertDrawn(Rows.bullets, height: 72, nil, (53, 3, 221, 60))
        try assertDrawn(Rows.inItem, height: 108, nil, (5, 3, 323, 60))
    }

    /// An absolute child refused the card.
    @MainActor
    func testACardKeepsItsFloatUnderABadge() throws {
        try assertDrawn(Rows.badge, height: 108, nil, (8, 1, 341, 67))
        try assertDrawn(Rows.cleared, height: 108, nil, (1, 3, 330, 74))
    }

    /// A line of boxes alone stood half a line too low.
    @MainActor
    func testButtonsWrapBesideAFloat() throws {
        try assertDrawn(Rows.buttons, height: 108, Self.link, (0, 0, 322, 80))
    }

    /// Six boxes of 100px and 6px between them: three stand in a row of 342px. They stood in one row.
    @MainActor
    func testFloatsAloneWrap() throws {
        let float = #"{"type":"Float","data":"LEFT"}"#
        XCTAssertTrue(Rows.thumbs.contains(float))
        let ground = #"{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.4,"b":0.8}}}"#
        // The pictures are no part of a test: boxes of their size.
        let boxes = Rows.thumbs.replacingOccurrences(of: float, with: float + "," + ground)
            .replacingOccurrences(of: #""sourceTag":"img""#, with: #""sourceTag":"div""#)
        try assertDrawn(boxes, height: 144, Self.link, (0, 0, 312, 106))
    }

    /// The cell with the float took the whole width.
    @MainActor
    func testACellWithAFloatLeavesItsNeighbour() throws {
        try assertDrawn(Rows.cell, height: 72, nil, (43, 8, 321, 33))
    }

    /// The second label clears the first one, so it leaves the line of the first field and stands on the next.
    @MainActor
    func testALabelThatClearsStandsBesideItsField() throws {
        let empty = FloatFormExcerpts.form.replacingOccurrences(of: "Anna", with: "").replacingOccurrences(of: "a@b.c", with: "")
        try assertDrawn(empty, height: 72, (34, 34, 34), (1, 6, 34, 40), within: 1.5)
    }

    /// Its lines are shortened, too, and its ground goes on under the float.
    @MainActor
    func testACodeBlockStandsBesideAFloat() throws {
        try assertDrawn(FloatFormExcerpts.pre, height: 108, nil, (1, 6, 324, 72), within: 3)
    }

    /// The word stands on the last line of the box, not on one beside the float.
    @MainActor
    func testAWordStandsOnTheLastLineOfABoxWithAFloat() throws {
        try assertDrawn(FloatFormExcerpts.boxed, height: 72, nil, (0, 0, 191, 44))
    }
}
