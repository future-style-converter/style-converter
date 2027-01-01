//
//  StickyShiftTests.swift
//  Wave 63: the arithmetic of `position: sticky` against the table both phones share. Twin: StickyShiftTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class StickyShiftTests: XCTestCase {

    private struct Row: Decodable {
        let `case`: String
        let box, size, marginMin, marginMax, blockMin, blockMax, viewMin, viewMax: CGFloat
        let insetMin, insetMax: CGFloat?
        let maxWins: Bool
        let want: CGFloat
    }

    func testTheSharedTable() throws {
        let file = (0..<5).reduce(URL(fileURLWithPath: #filePath)) { url, _ in url.deletingLastPathComponent() }
            .appendingPathComponent("tools/titan/fixtures/sticky-shift/table.json")
        let rows = try JSONDecoder().decode([Row].self, from: Data(contentsOf: file))
        XCTAssertEqual(rows.count, 33)
        for row in rows {
            let shift = StickyShift.of(box: row.box, size: row.size, marginMin: row.marginMin, marginMax: row.marginMax,
                                       blockMin: row.blockMin, blockMax: row.blockMax, viewMin: row.viewMin, viewMax: row.viewMax,
                                       insetMin: row.insetMin, insetMax: row.insetMax, maxWins: row.maxWins)
            XCTAssertEqual(shift, row.want, accuracy: 0.01, row.case)
        }
    }
}
