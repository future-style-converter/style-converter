//
//  PageEmphasisTests.swift
//  Wave 60 (lane ios, round seven) — text-emphasis.
//  The numbers are Chrome's for the same row of a page.
//

import XCTest
@testable import StyleConverterRuntime

final class PageEmphasisTests: XCTestCase {

    private typealias Rows = EmphasisExcerpts

    /// Nothing was drawn.
    @MainActor
    func testDotsStandOverTheWords() throws {
        try assertDrawn(Rows.dots, height: 36, (204, 0, 0), (36, 2, 116, 3))
    }
}
