//
//  WrapReverseTests.swift
//  Wave 60, round 9. The places are those of Chrome, in CSS px from the corner of the row: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class WrapReverseTests: XCTestCase {

    @MainActor
    func testReversedLines() throws {
        // row-reverse wrap with width 260px
        try assertRow(WrapReverseExcerpts.reversedLines, nil, (23, 5, 189, 42),
                      in: CGRect(x: 0, y: 0, width: 260, height: 60))
    }

    @MainActor
    func testShrinkToFit() throws {
        // wrap row in a float and in inline-flex
        try assertRow(WrapReverseExcerpts.shrinkToFitX8items10, (187, 187, 187), (7, 4, 220, 13),
                      in: CGRect(x: 0, y: 0, width: 342, height: 18))
    }
}
