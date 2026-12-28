//
//  SystemFontLineTests.swift
//  Wave 60 (lane ios, sixth round) — a line of the system font that fills its box to a tenth of a pixel.
//  The numbers are Chrome's for the same row of the page.
//

import XCTest
@testable import StyleConverterRuntime

final class SystemFontLineTests: XCTestCase {

    private typealias Rows = SystemFontExcerpts

    /// UIKit's medium is 510 on the axis of the font, CSS's is 500: the line was 0.2px too wide and broke.
    @MainActor
    func testAFullLineOfWeight500StaysWhole() throws {
        try assertDrawn(Rows.full, height: 36, nil, (1, 4, 102, 16))
    }

    /// A tenth of a pixel less, and the last word goes down as in the browser.
    @MainActor
    func testALineATenthTooWideBreaks() throws {
        try assertDrawn(Rows.tight, height: 36, nil, (1, 3, 252, 35))
        try assertDrawn(Rows.bold, height: 36, nil, (1, 3, 224, 35))
    }
}
