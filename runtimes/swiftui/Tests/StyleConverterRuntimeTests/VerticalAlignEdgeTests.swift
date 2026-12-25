//
//  VerticalAlignEdgeTests.swift
//  Wave 57 (lane L4, unit U2) — `vertical-align: top` puts a box at the line
//  box's edge; it is not a baseline shift for the letters inside it. Pinned on
//  the baked line box of css-text/bidi/empty-span-001.
//

import XCTest
@testable import StyleConverterRuntime

final class VerticalAlignEdgeTests: XCTestCase {

    /// The declaration as the wire carries it, through the production reader.
    private func offset(_ keyword: String) throws -> CGFloat {
        let doc = Self.line.replacingOccurrences(of: "\"TOP\"", with: "\"\(keyword)\"")
        let box = try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[0]
        return VerticalAlignExtractor.extract(from: box.properties)?.offsetPx ?? 0
    }

    func testTheLineEdgesMoveNoLetters() throws {
        // CSS 2.1 §10.8.1: aligned with the line box, wherever the baseline is.
        XCTAssertEqual(try offset("TOP"), 0)
        XCTAssertEqual(try offset("BOTTOM"), 0)
        XCTAssertEqual(try offset("TEXT_TOP"), 0)
    }

    func testTheBaselineShiftsStay() throws {
        // `super` raises and `sub` lowers the glyphs themselves.
        XCTAssertGreaterThan(try offset("SUPER"), 0)
        XCTAssertLessThan(try offset("SUB"), 0)
    }

    /// empty-span-001's first baked line box, without its glyph boxes.
    private static let line = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__bidi__empty-span-001__1-060","name":"wpt__css-text__bidi__empty-span-001__1","properties":[{"type":"Direction","data":"LTR"},{"type":"Width","data":{"type":"length","px":80.97}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"UnicodeBidi","data":"NORMAL"},{"type":"TextAlign","data":"LEFT"},{"type":"Position","data":"RELATIVE"},{"type":"Display","data":"INLINE_BLOCK"},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"meta":{"sourceTag":"span"}}]}
"""#
}
