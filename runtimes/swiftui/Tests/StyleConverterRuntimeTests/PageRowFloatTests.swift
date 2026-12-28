//
//  PageRowFloatTests.swift
//  Wave 60 (lane ios, fifth round) — floats inside a line and beside centred boxes, a larger check box.
//  The numbers are Chrome's for the same row of the page.
//

import XCTest
@testable import StyleConverterRuntime

final class PageRowFloatTests: XCTestCase {

    private static let green = (0, 170, 119), sky = (153, 204, 255)
    private typealias Rows = RowFloatExcerpts

    /// The float was lifted out of the inline-block: its ground began behind the float, and a right float
    /// stood at the edge of the page.
    @MainActor
    func testAnInlineBlockKeepsItsFloats() throws {
        try assertDrawn(Rows.inlineBlock, height: 72, Self.green, (0, 0, 60, 22))
        try assertDrawn(Rows.inlineBlock, height: 72, nil, (0, 0, 192, 44))
        try assertDrawn(Rows.inlineRight, height: 36, Self.green, (51, 0, 111, 22), within: 3)
    }

    /// `h4 { display: flex }` with a rule in `::after` lost the weight the browser's sheet gives a heading.
    @MainActor
    func testAHeadingThatIsARowStaysBold() throws {
        try assertDrawn(Rows.ruledHeading, height: 36, nil, (1, 3, 46, 12), within: 1)
    }

    /// And so it is beside its float.
    @MainActor
    func testAHeadingStaysBoldBesideItsFloat() throws {
        try assertDrawn(Rows.boldHeading, height: 36, nil, (0, 0, 236, 22))
    }

    /// `auto` margins were 0 beside a float.
    @MainActor
    func testAutoMarginsBesideAFloat() throws {
        try assertDrawn(Rows.autoBlock, height: 36, Self.sky, (131, 0, 211, 16))
        try assertDrawn(Rows.autoRoot, height: 36, Self.sky, (164, 0, 244, 16))
        try assertDrawn(Rows.autoLeft, height: 36, Self.sky, (262, 0, 342, 16))
    }

    /// A check box of 18px was drawn at 13px.
    @MainActor
    func testACheckBoxOfADeclaredSize() throws {
        let drawing = try PageDrawing.of(Rows.wideCheck, width: 342, height: 36)
        let mark = try XCTUnwrap(drawing.bounds((118, 118, 118), in: CGRect(x: 0, y: 0, width: 26, height: 36)))
        XCTAssertEqual(mark.width, 18, accuracy: 1)
        XCTAssertEqual(mark.height, 18, accuracy: 1)
    }

    /// A field beside a label with a generated star stood on its lower edge, the label 6px too low.
    @MainActor
    func testAFieldBesideABoxOfWordsStandsOnItsText() throws {
        try assertDrawn(Rows.requiredStar, height: 36, nil, (1, 6, 40, 15))
    }

    /// The Hebrew letters of a list that starts with the system font come from Arial, as in the browser.
    func testLettersTheSystemFontLacksComeFromTheNextFamily() {
        let families = ["system-ui", "-apple-system", "Segoe UI", "Arial", "sans-serif"].map(IRValue.string)
        var text = TextConfig()
        InstalledNamedFonts.apply(to: &text, properties: [IRProperty(type: "FontFamily", data: .array(families))], enabled: true)
        XCTAssertEqual(text.fontFaceName, SystemUiLine.faceName)
        XCTAssertEqual(text.otherLettersFace, "ArialMT")
    }
}
