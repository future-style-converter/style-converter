//
//  RunDecorationsTests.swift
//  Wave 57 — the own line of an element whose text is painted run by run, on
//  the wire of css-text-decor/text-decoration-inset-orthogonal-block-001:
//  `<u>vertical<div>horizontal</div>text</u>`.
//

import XCTest
@testable import StyleConverterRuntime

final class RunDecorationsTests: XCTestCase {

    @MainActor
    func testTheRunsOfAnUnderlinedElementAreUnderlined() throws {
        // A green line is told from the black letters; the author's has none.
        let wire = Self.wire.replacingOccurrences(of: #""line":"underline""#, with: #""line":"underline","color":"green""#)
        let green = try VerticalDocRaster.box(wire, side: 400, VerticalDocRaster.isGreen)
        // Three stacked lines of 80 px or so: the first run's line in the first
        // of them, the last run's in the third.
        XCTAssertGreaterThan(green.width, 150)
        XCTAssertGreaterThan(green.height, 150)
        XCTAssertLessThan(green.minY, 90)
    }

    /// The reference page draws the pieces as separate `<u>` elements: each line
    /// is 10 px short at both of its ends.
    @MainActor
    func testEveryRunIsInsetAtBothEnds() throws {
        let inset = try outerLines(Self.runWire)
        let full = try outerLines(Self.runWire.replacingOccurrences(of: #","inset":"10px""#, with: ""))
        XCTAssertEqual([inset.count, full.count], [2, 2])
        for (short, long) in zip(inset, full) {
            XCTAssertEqual(Double(short.lowerBound), Double(long.lowerBound + 10), accuracy: 1)
            XCTAssertEqual(Double(short.upperBound), Double(long.upperBound - 10), accuracy: 1)
        }
    }

    /// Wave 58: a vertical block flow (VerticalTextAmongBlocks) draws the line of
    /// the whole container under each piece and logs that the inset is left out.
    @MainActor
    func testAVerticalBlockFlowDrawsWholeLinesWithoutTheInset() throws {
        let flow = try XCTUnwrap(VerticalTextAmongBlocks.rewrite(try root(Self.wire), effective: try root(Self.wire).properties))
        XCTAssertEqual(flow.children?.map(\.text), ["vertical", "horizontal", "text"])
        let plain = Self.wire.replacingOccurrences(of: #","inset":"10px""#, with: "")
        XCTAssertEqual(try VerticalDocRaster.box(green(Self.wire), side: 400, VerticalDocRaster.isGreen),
                       try VerticalDocRaster.box(green(plain), side: 400, VerticalDocRaster.isGreen))
    }

    private func green(_ wire: String) -> String {
        wire.replacingOccurrences(of: #""line":"underline""#, with: #""line":"underline","color":"green""#)
    }

    /// Where the first and the last run's line start and end, across the page.
    @MainActor
    private func outerLines(_ wire: String) throws -> [Range<Int>] {
        let green = wire.replacingOccurrences(of: #""line":"underline""#, with: #""line":"underline","color":"green""#)
        let box = try VerticalDocRaster.box(green, side: 400, VerticalDocRaster.isGreen)
        // No line at all: let the count fail rather than read outside the picture.
        guard box.height > 6 else { return [] }
        return try [Int(box.minY) + 2, Int(box.maxY) - 3].compactMap { y in
            let ink = try VerticalDocRaster.runs(green, side: 400, y: y, VerticalDocRaster.isGreen)
            guard let first = ink.first, let last = ink.last else { return nil }
            return first.lowerBound..<last.upperBound
        }
    }

    func testAPartialLineAndNoWireKeepTheLabelsOwnFlags() throws {
        let ranged = Self.wire.replacingOccurrences(of: #""line":"underline""#, with: #""line":"underline","start":0,"end":4"#)
        XCTAssertNil(DecorationWire.runLines(try root(ranged)))
        let plain = Self.wire.replacingOccurrences(of: #""decorations":[{"line":"underline","inset":"10px"}],"#, with: "")
        XCTAssertNil(DecorationWire.runLines(try root(plain)))
    }

    private func root(_ components: String) throws -> IRComponent {
        let doc = #"{"irVersion":2,"minReaderVersion":2,"components":[\#(components)]}"#
        return try XCTUnwrap(JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components.first)
    }

    /// The same element with lines that start at the other end: no block flow is
    /// modelled for it, so its text is still painted run by run.
    private static let runWire = wire.replacingOccurrences(
        of: #"{"type":"TextIndent""#, with: #"{"type":"Direction","data":"RTL"},{"type":"TextIndent""#)

    private static let wire = #"""
        {"id":"u","name":"u","properties":[{"type":"WritingMode","data":"SIDEWAYS_LR"},{"type":"TextIndent","data":{"type":"length","px":40}},{"type":"FontSize","data":{"px":64,"original":{"type":"length","px":64}}}],"text":"verticaltext","meta":{"sourceTag":"u","decorations":[{"line":"underline","inset":"10px"}],"runs":[{"text":"vertical"},{"child":"div"},{"text":"text"}]}},
        {"id":"div","name":"div","properties":[{"type":"WritingMode","data":"HORIZONTAL_TB"}],"slot":{"parent":"u"},"text":"horizontal"}
        """#
}
