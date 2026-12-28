//
//  PageMirroredFloatTests.swift
//  Wave 60 (lane ios, round seven) — floats in a right-to-left block and beside kept white space.
//  The numbers are Chrome's for the same row of a page.
//

import XCTest
@testable import StyleConverterRuntime

final class PageMirroredFloatTests: XCTestCase {

    private typealias Rows = MirroredFloatExcerpts

    /// They stood above the text, as wide as the page.
    @MainActor
    func testFloatsOfARightToLeftBlock() throws {
        try assertDrawn(Rows.atTheRight, height: 72, (153, 204, 255), (292, 0, 342, 30))
        try assertDrawn(Rows.atTheRight, height: 72, nil, (4, 3, 285, 30))
        try assertDrawn(Rows.atTheLeft, height: 72, (153, 204, 255), (0, 0, 50, 30))
        try assertDrawn(Rows.atTheLeft, height: 72, nil, (60, 3, 341, 30))
    }

    /// White-space: pre-wrap beside a float.
    @MainActor
    func testKeptWhiteSpaceFlowsBesideAFloat() throws {
        try assertDrawn(Rows.preWrap, height: 72, nil, (0, 3, 321, 44))
        try assertDrawn(Rows.preLine, height: 72, nil, (0, 3, 265, 44))
    }
}
