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
        // The box starts 10 px in: the letters start at 40, the line at 50.
        XCTAssertEqual(green.minX, 40, accuracy: 1)                            // the last run has no start inset
        let first = try VerticalDocRaster.runs(wire, side: 400, y: Int(green.minY) + 2, VerticalDocRaster.isGreen)
        XCTAssertEqual(Double(first.first?.lowerBound ?? 0), 50, accuracy: 1)
        XCTAssertGreaterThan(green.height, 150)
        XCTAssertLessThan(green.minY, 90)
    }

    func testTheInsetTouchesTheTwoEndsOfTheBoxOnly() throws {
        let u = try root(Self.wire)
        let first = try XCTUnwrap(DecorationWire.runLines(u, startsBox: true, endsBox: false)?.first?.extent)
        let last = try XCTUnwrap(DecorationWire.runLines(u, startsBox: false, endsBox: true)?.first?.extent)
        let ten = try XCTUnwrap(DecorationLength.parse("10px"))
        XCTAssertEqual([first.insetStart, first.insetEnd], [ten, .zero])
        XCTAssertEqual([last.insetStart, last.insetEnd], [.zero, ten])
        // Which run holds which end comes from the run plan.
        let plan = try XCTUnwrap(InlineRunPlan.resolve(u.meta?.runs, children: u.children ?? []))
        XCTAssertTrue(plan.isFirst(before: 0, 0))
        XCTAssertTrue(plan.isLast(trailing: 0))
        // A box that opens with its child gives no run the start.
        let opensWithChild = Array((u.meta?.runs ?? []).dropFirst())
        XCTAssertNil(try XCTUnwrap(InlineRunPlan.resolve(opensWithChild, children: u.children ?? [])).firstRunChild)
    }

    func testAPartialLineAndNoWireKeepTheLabelsOwnFlags() throws {
        let ranged = Self.wire.replacingOccurrences(of: #""line":"underline""#, with: #""line":"underline","start":0,"end":4"#)
        XCTAssertNil(DecorationWire.runLines(try root(ranged), startsBox: true, endsBox: true))
        let plain = Self.wire.replacingOccurrences(of: #""decorations":[{"line":"underline","inset":"10px"}],"#, with: "")
        XCTAssertNil(DecorationWire.runLines(try root(plain), startsBox: true, endsBox: true))
    }

    private func root(_ components: String) throws -> IRComponent {
        let doc = #"{"irVersion":2,"minReaderVersion":2,"components":[\#(components)]}"#
        return try XCTUnwrap(JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components.first)
    }

    private static let wire = #"""
        {"id":"u","name":"u","properties":[{"type":"WritingMode","data":"SIDEWAYS_LR"},{"type":"TextIndent","data":{"type":"length","px":40}},{"type":"FontSize","data":{"px":64,"original":{"type":"length","px":64}}}],"text":"verticaltext","meta":{"sourceTag":"u","decorations":[{"line":"underline","inset":"10px"}],"runs":[{"text":"vertical"},{"child":"div"},{"text":"text"}]}},
        {"id":"div","name":"div","properties":[{"type":"WritingMode","data":"HORIZONTAL_TB"}],"slot":{"parent":"u"},"text":"horizontal"}
        """#
}
