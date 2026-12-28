//
//  LinePlaceTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class LinePlaceTests: XCTestCase {

    @MainActor
    func testUnderlineUnder() throws {
        try assertPlace(LinePlaceExcerpts.underlineUnder, nil, (0, 30, 141, 32), in: CGRect(x: 0, y: 30, width: 171, height: 18))  // text-underline-position: under
    }

    @MainActor
    func testAutospace() throws {
        try assertPlace(LinePlaceExcerpts.autospace, (119, 119, 119), (24, 18, 137, 19), in: CGRect(x: 0, y: 18, width: 171, height: 18))  // text-autospace: normal
    }

    @MainActor
    func testBidiOverride() throws {
        try assertPlace(LinePlaceExcerpts.bidiOverride, nil, (64, 4, 84, 13), in: CGRect(x: 60, y: 0, width: 24, height: 132))  // unicode-bidi: bidi-override
    }

    @MainActor
    func testBaselineSource() throws {
        try assertPlace(LinePlaceExcerpts.baselineSource, (221, 221, 238), (0, 20, 103, 30), in: CGRect(x: 0, y: 12, width: 171, height: 18))  // baseline-source: first
    }

    @MainActor
    func testTextBox() throws {
        try assertPlace(LinePlaceExcerpts.textBoxText071, nil, (2, 0, 136, 22))  // text-box-edge: cap alphabetic
        try assertPlace(LinePlaceExcerpts.textBoxText072, nil, (2, 0, 136, 22))  // text-box-trim: trim-both
    }
}
