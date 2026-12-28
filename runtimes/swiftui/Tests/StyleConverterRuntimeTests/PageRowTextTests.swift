//
//  PageRowTextTests.swift
//  Wave 60 (lane ios, fifth round) — lines of text with boxes in them.
//  The numbers are Chrome's for the same row of the page.
//

import XCTest
@testable import StyleConverterRuntime

final class PageRowTextTests: XCTestCase {

    private static let red = (204, 0, 0), blue = (0, 102, 204), sky = (153, 204, 255), peach = (255, 204, 153), pale = (204, 221, 238), grey = (118, 118, 118)
    private typealias Rows = RowTextExcerpts

    /// The words before the badge stood 44px too far right, under it: the strip of the badge was left out of the line.
    @MainActor
    func testALineThatEndsWithABadgeIsMovedByTheWholeLine() throws {
        try assertDrawn(Rows.rightWithBadge, height: 36, nil, (214, 4, 342, 18))
        try assertDrawn(Rows.rightWithBadge, height: 36, Self.red, (299, 4, 342, 18))
    }

    /// `display: -webkit-box` arrives as FLEX: the members became items beside the text.
    @MainActor
    func testAClampedParagraphKeepsItsMembersInTheText() throws {
        try assertDrawn(Rows.clampLink, height: 72, Self.blue, (50, 19, 104, 30))
        try assertDrawn(Rows.clampLink, height: 72, nil, (1, 3, 338, 30), within: 3)
        try assertDrawn(Rows.clampBadge, height: 72, Self.red, (0, 2, 43, 16))
        try assertDrawn(Rows.clampBadge, height: 72, nil, (0, 2, 339, 30), within: 3)
    }

    /// A line with members ran on to the edge and was cut there.
    @MainActor
    func testAnEllipsisStandsInFrontOfTheEdgeBesideMembers() throws {
        try assertDrawn(Rows.ellipsisBold, height: 36, nil, (1, 3, 334, 14))
        try assertDrawn(Rows.ellipsisBadge, height: 36, nil, (0, 2, 333, 16))
    }

    /// The rest of the address and the badge stood on a line of their own.
    @MainActor
    func testAWordBrokenAnywhereLeavesNoRoomBehind() throws {
        try assertDrawn(Rows.anywhere, height: 72, Self.red, (132, 34, 176, 48))
        try assertDrawn(Rows.breakAll, height: 72, Self.blue, (0, 3, 340, 30))
        try assertDrawn(Rows.breakAll, height: 72, Self.red, (18, 18, 61, 32))
    }

    /// The lines of the larger words were broken at the widths of the small ones.
    @MainActor
    func testABiggerMemberIsMeasuredInItsOwnSize() throws {
        try assertDrawn(Rows.bigMember, height: 108, Self.blue, (1, 1, 323, 35), within: 3)
        try assertDrawn(Rows.bigMember, height: 108, nil, (1, 5, 209, 34))
    }

    /// Line-height 0.9: the lines stood one natural height apart.
    @MainActor
    func testLinesCloserThanTheirLettersKeepTheirStep() throws {
        try assertDrawn(Rows.tightHeading, height: 72, Self.blue, (50, 2, 336, 20), within: 1)
        try assertDrawn(Rows.tightHeading, height: 72, nil, (1, 2, 43, 34), within: 1)
    }

    /// The input of the row kept its own 155px and the buttons their own height.
    @MainActor
    func testAnInputGrowsBetweenButtons() throws {
        try assertDrawn(Rows.wideInputRow, height: 36, nil, (5, 12, 334, 22))
    }

    /// A box among right-to-left words was refused and hung under the line.
    @MainActor
    func testABadgeStandsInItsPlaceInAHebrewLine() throws {
        try assertDrawn(Rows.hebrewBadge, height: 36, Self.red, (190, 2, 233, 16), within: 3)
    }

    /// A check box has no line inside: its lower edge is on the baseline, and its margins make the line higher.
    @MainActor
    func testControlsStandOnTheLine() throws {
        try assertDrawn(Rows.checkLabel, height: 72, nil, (1, 7, 328, 32))
        try assertDrawn(Rows.selectLine, height: 36, nil, (1, 4, 151, 16))
    }

    /// The first item of the chip is an icon: its lower edge is the baseline.
    @MainActor
    func testAChipStandsOnItsFirstItem() throws {
        try assertDrawn(Rows.chip, height: 72, nil, (1, 3, 327, 34))
    }

    /// `clamp()`, `min()` and `max()` were no length and the text kept the inherited size.
    @MainActor
    func testClampAsAFontSize() throws {
        try assertDrawn(Rows.clampSize, height: 36, nil, (1, 4, 57, 23))
        try assertDrawn(Rows.clampVw, height: 36, nil, (1, 3, 51, 19))
    }

    /// `10:00–13:00` has no letter with a direction: the paragraph gives it.
    @MainActor
    func testTimesRunFromTheRight() throws {
        try assertDrawn(Rows.rtlTimes, height: 36, nil, (164, 3, 341, 28))
        // Only a time: `9:30` stands at the right, so the dash has the five signs of `13:00` on its left.
        let sentence = #"\u05e9\u05dc\u05d5\u05dd"#
        let time = Rows.rtlTimes.replacingOccurrences(of: "\(sentence) 9:30\\u201313:00 \(sentence)", with: "9:30\\u201313:00")
        XCTAssertNotEqual(time, Rows.rtlTimes)
        let drawing = try PageDrawing.of(time, width: 342, height: 36)
        let line = CGRect(x: 0, y: 17, width: 342, height: 16), ink = try XCTUnwrap(drawing.ink(in: line))
        func low(_ x: CGFloat) -> Bool {
            drawing.ink(in: CGRect(x: x, y: line.minY, width: 1, height: line.height)).map { $0.height <= 2 } ?? false
        }
        // Four low columns in a row are the dash; a digit has one at its edge.
        let dash = try XCTUnwrap(stride(from: ink.minX, to: ink.maxX, by: 1).first { x in (0..<4).allSatisfy { low(x + CGFloat($0)) } })
        XCTAssertGreaterThan(dash - ink.minX, 28)
    }

    /// The box was measured one line high, and the second line was cut.
    @MainActor
    func testAZeroWidthSpaceIsMeasuredWhereItBreaks() throws {
        try assertDrawn(Rows.zeroWidth, height: 36, nil, (1, 3, 83, 30))
    }
}
