//
//  UprightLineTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class UprightLineTests: XCTestCase {

    @MainActor
    func testUpright() throws {
        try assertPlace(UprightLineExcerpts.upright, nil, (5, 3, 14, 109))  // text-orientation: upright
    }

    @MainActor
    func testCombined() throws {
        try assertPlace(UprightLineExcerpts.combined, nil, (5, 18, 25, 48), in: CGRect(x: 0, y: 18, width: 171, height: 30))  // text-combine-upright: all
    }
}
