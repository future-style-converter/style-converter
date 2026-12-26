//
//  VerticalTextAmongBlocksTests.swift
//  Wave 58 (L5 U7) — text beside a block child in a vertical container, on the
//  recorded document of css-text-decor/text-decoration-inset-orthogonal-block-001.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class VerticalTextAmongBlocksTests: XCTestCase {

    override func setUp() { VerticalDocRaster.inter(true) }
    override func tearDown() { VerticalDocRaster.inter(false); super.tearDown() }

    private func host() throws -> IRComponent {
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(
            #"{"irVersion":2,"minReaderVersion":2,"components":[\#(Self.wire)]}"#.utf8))
        return try XCTUnwrap(doc.components.first)
    }

    func testEachTextEntryBecomesABlock() throws {
        let host = try host()
        let flow = try XCTUnwrap(VerticalTextAmongBlocks.rewrite(host, effective: host.properties))
        XCTAssertEqual(flow.children?.map(\.text), ["vertical", "horizontal", "text"])
        XCTAssertNil(flow.text)
        XCTAssertTrue(VerticalTextAmongBlocks.isRewritten(flow))
        // `text-indent` moves the first line only.
        let reset = flow.children?.map { child in child.properties.contains { $0.type == "TextIndent" } }
        XCTAssertEqual(reset, [false, false, true])
        // Rewritten once: the result is no candidate again.
        XCTAssertNil(VerticalTextAmongBlocks.rewrite(flow, effective: flow.properties))
        // Horizontal, rtl and `pre` containers keep their flow.
        XCTAssertNil(VerticalTextAmongBlocks.rewrite(host, effective: []))
        for wire in [#"{"type":"Direction","data":"RTL"}"#, #"{"type":"WhiteSpace","data":"PRE"}"#] {
            let more = try verticalWire(wire)
            XCTAssertNil(VerticalTextAmongBlocks.rewrite(host, effective: host.properties + more))
        }
    }

    /// Chrome: three blocks side by side; "vertical" is 218 px tall and stands
    /// 40 px (`text-indent`) above the bottom of the box, which ends with the
    /// tallest block.
    @MainActor
    func testTheBlocksStandSideBySide() throws {
        let ink = try VerticalDocRaster.box(Self.wire, VerticalDocRaster.isBlack)
        XCTAssertLessThan(ink.minY, 20)
        XCTAssertLessThan(ink.maxY, 300)
        // The line of "vertical" runs upwards beside it: one stretch in one of
        // the first columns. In the stacked picture every line was horizontal.
        var longest = 0
        for x in stride(from: 40, to: 80, by: 2) {
            let runs = try VerticalDocRaster.runs(Self.wire, x: x, VerticalDocRaster.isBlack)
            for run in runs { longest = max(longest, run.count) }
        }
        XCTAssertEqual(longest, 218, accuracy: 8)
    }

    private static let wire = #"""
{"id":"wpt__css-text-decor__text-decoration-inset-orthogonal-block-001__1-166","name":"wpt__css-text-decor__text-decoration-inset-orthogonal-block-001__1","properties":[{"type":"WritingMode","data":"SIDEWAYS_LR"},{"type":"TextIndent","data":{"type":"length","px":40}},{"type":"FontSize","data":{"px":64,"original":{"type":"length","px":64}}}],"text":"verticaltext","meta":{"sourceTag":"u","decorations":[{"line":"underline","inset":"10px"}],"runs":[{"text":"vertical"},{"child":"text-decoration-inset-orthogonal-block-001__0__0"},{"text":"text"}]}},
{"id":"text-decoration-inset-orthogonal-block-001__0__0-167","name":"text-decoration-inset-orthogonal-block-001__0__0","properties":[{"type":"WritingMode","data":"HORIZONTAL_TB"}],"slot":{"parent":"wpt__css-text-decor__text-decoration-inset-orthogonal-block-001__1-166"},"text":"horizontal"}
"""#
}
