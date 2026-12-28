//
//  OldNamesTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class OldNamesTests: XCTestCase {

    @MainActor
    func testOldNames() throws {
        try assertPlace(OldNamesExcerpts.oldNamesText121, nil, (2, 5, 88, 52))  // word-wrap: break-word
        try assertPlace(OldNamesExcerpts.oldNamesText106, nil, (1, 4, 127, 16))  // text-wrap-mode: nowrap
        try assertPlace(OldNamesExcerpts.oldNamesText068, (222, 222, 222), (10, 3, 31, 31), in: CGRect(x: 10, y: 0, width: 24, height: 132))  // text-align-last: center
    }
}
