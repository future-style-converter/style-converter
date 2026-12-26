//
//  ExactFontSizeTests.swift
//  Wave 59 (lane L7, U10) — a font size keeps its fraction.
//
//  Must fail with `Font.css` back to `.custom(name, size: size)`.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class ExactFontSizeTests: XCTestCase {

    /// The <h3> of css-text-decor/text-decoration-color, 18.72 px: 5 px too wide at 19.
    @MainActor
    func testAFractionalSizeIsDrawnAsItIsMeasured() throws {
        let line = "Each line of this test should match its"
        let name = "Helvetica-Bold"
        let face = try XCTUnwrap(UIFont(name: name, size: 18.72))
        let exact = NSAttributedString(string: line, attributes: [.font: face]).size().width
        // (Other text sizes scale on a device; Catalyst has none to test with.)
        let text = Text(line).font(.css(name, size: 18.72, textSize: .large)).fixedSize()
        let drawn = try XCTUnwrap(ImageRenderer(content: text).uiImage).size.width
        XCTAssertEqual(drawn, exact, accuracy: 1.5)
    }
}
