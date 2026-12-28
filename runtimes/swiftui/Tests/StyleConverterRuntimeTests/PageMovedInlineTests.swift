//
//  PageMovedInlineTests.swift
//  Wave 60 (lane ios, round seven) — inline elements with position: relative.
//  The numbers are Chrome's for the same row of a page.
//

import XCTest
@testable import StyleConverterRuntime

final class PageMovedInlineTests: XCTestCase {

    private typealias Rows = MovedInlineExcerpts

    /// A nav whose links are `position: relative` stacked them.
    @MainActor
    func testLinksWithABarStandBesideEachOther() throws {
        try assertDrawn(Rows.bar, height: 36, (204, 0, 0), (59, 15, 110, 17))
        try assertDrawn(Rows.spaced, height: 36, (204, 0, 0), (50, 16, 102, 18))
        try assertDrawn(Rows.starred, height: 36, (204, 0, 0), (8, 5, 135, 8))
    }

    /// `top: -3px` did nothing.
    @MainActor
    func testASpanIsMovedAwayFromItsPlace() throws {
        try assertDrawn(Rows.moved, height: 36, (255, 204, 153), (51, 4, 65, 19))
        try assertDrawn(Rows.raised, height: 36, nil, (1, 2, 210, 12))
        try assertDrawn(Rows.zeroLine, height: 36, nil, (1, 0, 209, 12))
    }
}
