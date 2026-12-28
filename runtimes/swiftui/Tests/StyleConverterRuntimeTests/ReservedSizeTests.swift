//
//  ReservedSizeTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class ReservedSizeTests: XCTestCase {

    @MainActor
    func testReserved() throws {
        try assertPlace(ReservedSizeExcerpts.reservedBoxes118, nil, (0, 0, 108, 68))  // contain-intrinsic-size: 100px 60px
        try assertPlace(ReservedSizeExcerpts.reservedBoxes119, nil, (0, 0, 108, 48))  // contain-intrinsic-width: 100px
        try assertPlace(ReservedSizeExcerpts.reservedBoxes120, nil, (0, 0, 118, 48))  // contain-intrinsic-inline-size: 110px
        try assertPlace(ReservedSizeExcerpts.reservedBoxes121, nil, (0, 0, 118, 68))  // contain-intrinsic-height: 60px
        try assertPixels(ReservedSizeExcerpts.reservedPaint114, nil, 0, give: 4, in: CGRect(x: 12, y: 10, width: 30, height: 30))  // content-visibility: hidden
    }
}
