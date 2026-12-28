//
//  ClonedBoxTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class ClonedBoxTests: XCTestCase {

    @MainActor
    func testClonedBoxes() throws {
        try assertPlace(ClonedBoxExcerpts.clonedBoxes, (219, 234, 254), (4, 34, 113, 48), in: CGRect(x: 0, y: 30, width: 171, height: 18))  // box-decoration-break: clone
    }
}
