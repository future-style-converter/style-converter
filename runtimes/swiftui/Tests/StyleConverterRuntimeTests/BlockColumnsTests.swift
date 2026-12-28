//
//  BlockColumnsTests.swift
//  Wave 60, round 9. The places are those of Chrome, in CSS px from the corner of the row: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class BlockColumnsTests: XCTestCase {

    @MainActor
    func testMargins() throws {
        // auto height: paragraphs with default margins
        try assertRow(BlockColumnsExcerpts.marginsV8cols2, nil, (1, 3, 338, 73),
                      in: CGRect(x: 0, y: 0, width: 342, height: 144))
    }

    @MainActor
    func testSpanner() throws {
        // auto height: spanning heading first
        try assertRow(BlockColumnsExcerpts.spannerV8cols4, nil, (0, 3, 336, 62),
                      in: CGRect(x: 0, y: 0, width: 342, height: 108))
        // auto height: spanning heading in the middle
        try assertRow(BlockColumnsExcerpts.spannerV8cols5, nil, (1, 3, 290, 78),
                      in: CGRect(x: 0, y: 0, width: 342, height: 144))
    }

    /// css-overflow-4 §5.3: a box that discards what overflows its columns stays one box, or the rows behind the first are all kept.
    func testDiscardingBoxStaysWhole() {
        func paragraph(_ id: String, _ properties: [IRProperty] = []) -> IRComponent {
            IRComponent(id: id, name: id, properties: properties, selectors: nil, media: nil, children: nil, slot: nil,
                        text: "Following words", pseudos: nil, meta: nil)
        }
        func box(_ properties: [IRProperty]) -> IRComponent {
            let spanner = paragraph("s", [IRProperty(type: "ColumnSpan", data: .string("ALL"))])
            return IRComponent(id: "c", name: "c", properties: [IRProperty(type: "ColumnCount", data: .int(3))] + properties, selectors: nil,
                               media: nil, children: [paragraph("a"), spanner, paragraph("b")], slot: nil, text: nil, pseudos: nil, meta: nil)
        }
        let ids = { (c: IRComponent) in (c.children ?? []).map(\.id) }
        XCTAssertEqual(ids(ColumnTextAmongBlocks.blocks(box([]))), ["c#row0", "s", "c#row2"])
        let discarding = box([IRProperty(type: "Continue", data: .string("DISCARD"))])
        XCTAssertEqual(ids(ColumnTextAmongBlocks.blocks(discarding)), ["a", "s", "b"])
    }

    @MainActor
    func testList() throws {
        // auto height: a list in columns
        try assertRow(BlockColumnsExcerpts.listV8cols7, nil, (5, 3, 221, 44),
                      in: CGRect(x: 0, y: 0, width: 342, height: 72))
        // columns with a list
        try assertRow(BlockColumnsExcerpts.listV7cols7, nil, (5, 3, 221, 44),
                      in: CGRect(x: 0, y: 0, width: 342, height: 72))
    }
}
