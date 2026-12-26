import SwiftUI
import XCTest
@testable import StyleConverterRuntime

/// The two last rows of css-text-decor/text-decoration-color, in the converter's
/// own words. TWIN: GlyphInkTest.kt.
final class GlyphInkTests: XCTestCase {

    private func generic(_ declarations: [(String, String)]) throws -> [IRProperty] {
        try declarations.map { name, value in
            let json = #"{"type":"Generic","data":{"propertyName":"\#(name)","rawValue":"\#(value)","_unmapped":true}}"#
            return try JSONDecoder().decode(IRProperty.self, from: Data(json.utf8))
        }
    }

    func testTransparentLettersWithABlackOutline() throws {
        let ink = try XCTUnwrap(GlyphInk.of(generic([
            ("-webkit-text-fill-color", "transparent"), ("-webkit-text-stroke-width", "1px"),
            ("-webkit-text-stroke-color", "black")]), fontSizePx: 16))
        XCTAssertEqual(ink.fill?.a, 0)
        XCTAssertEqual(ink.strokePx, 1)
        XCTAssertEqual(ink.stroke, CSSTokenParser.color("#000"))
    }

    func testTheUnderlineOfOutlinedLettersHasTheColourOfTheOutline() throws {
        let ink = try XCTUnwrap(GlyphInk.of(generic([
            ("-webkit-text-stroke-width", "thin"), ("-webkit-text-stroke-color", "LinkText")]), fontSizePx: 48))
        XCTAssertNil(ink.fill)
        XCTAssertEqual(ink.strokePx, 1)
        // Chrome 155: rgb(0 0 238) under black letters.
        let link = Color(.sRGB, red: 0, green: 0, blue: 238.0 / 255, opacity: 1)
        XCTAssertEqual(ink.lineColor(textColor: .black), link)
        // Without an outline it is the fill's, else the text's.
        let red = try XCTUnwrap(CSSTokenParser.color("#f00"))
        XCTAssertEqual(GlyphInk(fill: red, strokePx: 0, stroke: nil).lineColor(textColor: .black), GlyphInk.color(red))
        XCTAssertEqual(GlyphInk(fill: nil, strokePx: 0, stroke: red).lineColor(textColor: .black), .black)
    }

    func testTheWidthKeywordsArePartsOfTheFontSize() throws {
        func px(_ width: String, _ size: CGFloat) throws -> CGFloat {
            try XCTUnwrap(GlyphInk.of(generic([("-webkit-text-stroke-width", width)]), fontSizePx: size)).strokePx
        }
        // getComputedStyle in Chrome 155.
        XCTAssertEqual(try px("thin", 16), 0.333333, accuracy: 1e-4)
        XCTAssertEqual(try px("medium", 16), 1, accuracy: 1e-4)
        XCTAssertEqual(try px("thick", 16), 1.66667, accuracy: 1e-4)
        XCTAssertEqual(try px(".1em", 32), 3.2, accuracy: 1e-4)
    }

    func testTheShorthandNamesBothInEitherOrder() throws {
        let ink = GlyphInk(fill: nil, strokePx: 2, stroke: CSSTokenParser.color("#f00"))
        XCTAssertEqual(GlyphInk.of(try generic([("-webkit-text-stroke", "2px red")]), fontSizePx: 16), ink)
        XCTAssertEqual(GlyphInk.of(try generic([("-webkit-text-stroke", "rgb(255, 0, 0) 2px")]), fontSizePx: 16), ink)
    }

    func testOtherUntypedDeclarationsSayNothing() throws {
        XCTAssertNil(GlyphInk.of(try generic([("-webkit-text-decoration", "dotted red underline")]), fontSizePx: 16))
        XCTAssertNil(GlyphInk.of([], fontSizePx: 16))
    }
}
