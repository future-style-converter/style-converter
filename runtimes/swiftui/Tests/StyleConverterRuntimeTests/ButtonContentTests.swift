//
//  ButtonContentTests.swift
//  Wave 60, round 10. The places are those of Chrome, in CSS px from the corner of the row: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class ButtonContentTests: XCTestCase {

    @MainActor
    func testCentred() throws {
        // plain buttons with children in a flex row
        try assertRow(ButtonContentExcerpts.centredX9rows7, (162, 162, 162), (131, 0, 223, 23),
                      in: CGRect(x: 130, y: 0, width: 120, height: 36))
        // button stretched beside a high field, bold and icon
        try assertRow(ButtonContentExcerpts.centredY1rows6, (187, 187, 187), (0, 17, 342, 60),
                      in: CGRect(x: 0, y: 0, width: 342, height: 60))
        // button heights: px, min, two lines
        try assertRow(ButtonContentExcerpts.centredY1rows7, nil, (10, 6, 201, 45),
                      in: CGRect(x: 0, y: 0, width: 342, height: 60))
        // button in a stretched grid
        try assertRow(ButtonContentExcerpts.centredY1rows8, (187, 187, 187), (290, 20, 314, 30),
                      in: CGRect(x: 0, y: 18, width: 342, height: 18))
        // button align-items center / start
        try assertRow(ButtonContentExcerpts.centredY1rows9, nil, (61, 5, 85, 14),
                      in: CGRect(x: 0, y: 0, width: 342, height: 18))
    }

    @MainActor
    func testSeveralLines() throws {
        // button width 100%, height 40, long words
        try assertRow(ButtonContentExcerpts.severalLinesY2rows8, nil, (22, 8, 128, 35),
                      in: CGRect(x: 0, y: 0, width: 342, height: 60))
        // button max-width and height, left aligned
        try assertRow(ButtonContentExcerpts.severalLinesY2rows9, (187, 187, 187), (0, 7, 342, 50),
                      in: CGRect(x: 0, y: 0, width: 342, height: 50))
    }

    @MainActor
    func testBadge() throws {
        // button with a badge pseudo, stretched
        try assertRow(ButtonContentExcerpts.badgeY2rows13, nil, (23, 18, 44, 23),
                      in: CGRect(x: 0, y: 18, width: 342, height: 18))
    }

    @MainActor
    func testHugging() throws {
        // button display:block, auto margins, width 100%
        try assertRow(ButtonContentExcerpts.huggingY1rows10, (212, 212, 212), (9, 5, 194, 66),
                      in: CGRect(x: 0, y: 0, width: 342, height: 80))
    }
}
