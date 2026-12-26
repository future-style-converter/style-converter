//
//  TextControlLineTests.swift
//  Wave 58 (lane L29, U3) — a text run and the checkbox after it share a line.
//  Twin: TextControlLineTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class TextControlLineTests: XCTestCase {
    func testTheSentenceAndItsCheckboxAreItemsOfOneRow() throws {
        let host = try XCTUnwrap(ComposedRaster.roots(Self.sentence).first)
        let row = try XCTUnwrap(TextControlLine.resolve(host))
        XCTAssertNil(row.text)
        XCTAssertNil(row.meta?.runs)
        XCTAssertEqual(row.children?.count, 2)
        XCTAssertEqual(row.children?.first?.text, "The following checkbox should be red:\u{00A0}")
        XCTAssertEqual(row.children?.last?.id, host.children?.first?.id)
        XCTAssertNil(TextControlLine.resolve(row), "once")
    }

    func testAHostThatStylesItsLineKeepsTheFallback() throws {
        let host = try XCTUnwrap(ComposedRaster.roots(Self.sentence).first)
        let tall = host.properties + [IRProperty(type: "LineHeight", data: .string("40px"))]
        XCTAssertNil(TextControlLine.resolve(host.withProperties(tall)))
    }

    /// Row 11 of the page crosses the checkbox (rows 3 to 15) right of the
    /// sentence, and nothing is left on the line below.
    @MainActor
    func testTheCheckboxIsPaintedBesideTheText() throws {
        let raster = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(Self.sentence).first), height: 60)
        let red = try XCTUnwrap(raster.span(ComposedRaster.red, row: 14))
        XCTAssertGreaterThan(red.upperBound, 290)
        for y in 21..<60 { XCTAssertNil(raster.span(ComposedRaster.red, row: y), "row \(y)") }
    }

    /// css-ui/accent-color-parent-currentcolor, verbatim converter wire.
    private static let sentence = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-ui__accent-color-parent-currentcolor__0-001","name":"wpt__css-ui__accent-color-parent-currentcolor__0","properties":[{"type":"AccentColor","data":{"type":"color","original":"currentColor"}},{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"text":"The following checkbox should be red:","meta":{"runs":[{"text":"The following checkbox should be red: "},{"child":"accent-color-parent-currentcolor__0__0"}]}},{"id":"accent-color-parent-currentcolor__0__0-002","name":"accent-color-parent-currentcolor__0__0","properties":[{"type":"Color","data":{"original":"unset"}}],"slot":{"parent":"wpt__css-ui__accent-color-parent-currentcolor__0-001"},"meta":{"sourceTag":"input","attrs":{"type":"checkbox","checked":true}}}]}
"""#
}
