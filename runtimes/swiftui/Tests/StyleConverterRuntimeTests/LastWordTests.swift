//
//  LastWordTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class LastWordTests: XCTestCase {

    @MainActor
    func testLastWordIsNotCut() throws {
        try assertPlace(LastWordExcerpts.lastWordIsNotCut, nil, (2, 41, 38, 50), in: CGRect(x: 0, y: 36, width: 171, height: 18))  // hyphens: auto
    }
}
