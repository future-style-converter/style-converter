//
//  ClipMarginTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class ClipMarginTests: XCTestCase {

    @MainActor
    func testClipMargin() throws {
        try assertPlace(ClipMarginExcerpts.clipMargin, nil, (30, 20, 54, 22), in: CGRect(x: 30, y: 0, width: 24, height: 132))  // overflow-clip-margin: 16px
    }
}
