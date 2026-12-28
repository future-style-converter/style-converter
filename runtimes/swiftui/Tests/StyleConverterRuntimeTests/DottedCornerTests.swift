//
//  DottedCornerTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class DottedCornerTests: XCTestCase {

    @MainActor
    func testDottedCorner() throws {
        try assertPixels(DottedCornerExcerpts.dottedCornerPaint023, nil, 71, give: 3, in: CGRect(x: 120, y: 0, width: 10, height: 10))  // border-right-style: dotted
        try assertPixels(DottedCornerExcerpts.dottedCornerPaint032, nil, 71, give: 3, in: CGRect(x: 0, y: 0, width: 10, height: 10))  // border-block-start-style: dotted
        try assertPixels(DottedCornerExcerpts.dottedCornerPaint041, nil, 71, give: 3, in: CGRect(x: 120, y: 70, width: 10, height: 10))  // border-inline-end-style: dotted
    }
}
