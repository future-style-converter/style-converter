//
//  ControlLooksTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class ControlLooksTests: XCTestCase {

    @MainActor
    func testDark() throws {
        try assertPlace(ControlLooksExcerpts.dark, (59, 59, 59), (60, 9, 84, 44), in: CGRect(x: 60, y: 0, width: 24, height: 132))  // color-scheme: dark
    }

    @MainActor
    func testBare() throws {
        try assertPlace(ControlLooksExcerpts.bare, (146, 146, 146), (42, 18, 43, 19), in: CGRect(x: 0, y: 18, width: 171, height: 18))  // appearance: none
    }

    @MainActor
    func testSized() throws {
        try assertPlace(ControlLooksExcerpts.sized, (118, 118, 118), (0, 0, 22, 28))  // field-sizing: content
    }

    @MainActor
    func testBars() throws {
        try assertPlace(ControlLooksExcerpts.bars, nil, (60, 7, 84, 13), in: CGRect(x: 60, y: 0, width: 24, height: 132))  // accent-color: #dc2626
    }
}
