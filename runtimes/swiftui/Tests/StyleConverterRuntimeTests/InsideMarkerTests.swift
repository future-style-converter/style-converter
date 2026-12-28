//
//  InsideMarkerTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class InsideMarkerTests: XCTestCase {

    @MainActor
    func testInsideMarker() throws {
        try assertPlace(InsideMarkerExcerpts.insideMarker, (219, 234, 254), (24, 0, 134, 56))  // list-style-position: inside
    }
}
