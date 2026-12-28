//
//  StaticAcrossTests.swift
//  Wave 60, round 9. The places are those of Chrome, in CSS px from the corner of the row: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class StaticAcrossTests: XCTestCase {

    @MainActor
    func testMiddle() throws {
        // abs, no inset, flex row justify center align center
        try assertRow(StaticAcrossExcerpts.middleX8items34, nil, (161, 10, 181, 19),
                      in: CGRect(x: 0, y: 0, width: 342, height: 36))
    }

    @MainActor
    func testInlineWithTop() throws {
        // abs badge with top only after words in a block
        try assertRow(StaticAcrossExcerpts.inlineWithTopX8items38, (255, 102, 102), (35, 0, 43, 16),
                      in: CGRect(x: 0, y: 0, width: 342, height: 36))
    }
}
