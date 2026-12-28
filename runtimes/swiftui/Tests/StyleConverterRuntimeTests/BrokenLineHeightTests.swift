//
//  BrokenLineHeightTests.swift
//  Wave 60 (lane ios, sixth round) — lines whose height is no whole number of pixels.
//  The numbers are Chrome's for the same row of the page.
//

import XCTest
@testable import StyleConverterRuntime

final class BrokenLineHeightTests: XCTestCase {

    private typealias Rows = BrokenLineExcerpts

    /// The top row of ink of every line.
    @MainActor
    private func tops(_ doc: String, height: CGFloat, before x: CGFloat = 342) throws -> [Int] {
        let drawing = try PageDrawing.of(doc, width: 342, height: height)
        var out: [Int] = [], inside = false
        for y in 0..<Int(height) {
            let has = drawing.ink(in: CGRect(x: 0, y: CGFloat(y), width: x, height: 1)) != nil
            if has, !inside { out.append(y) }
            inside = has
        }
        return out
    }

    /// 21.6px a line: the text engine rounded each one up, and the third stood a pixel too low.
    @MainActor
    func testLinesStandWhereTheBrowserPutsThem() throws {
        XCTAssertEqual(try tops(Rows.block, height: 108), [5, 27, 48])
        XCTAssertEqual(try tops(Rows.list, height: 144), [5, 27, 48, 70])
    }

    /// The second line of a cell stood 2px too low, and the word of the badge with it.
    @MainActor
    func testTheSecondLineOfACell() throws {
        try assertDrawn(Rows.cells, height: 144, nil, (5, 10, 323, 63), within: 1)
    }

    /// Which line is 22px high and which 21 hangs on where the text begins.
    func testTheRowsHangOnThePhase() {
        let edges = [ShiftedSpanLineGrowth.Edge](), strut = (up: CGFloat(16), down: CGFloat(5.6))
        func heights(_ phase: CGFloat) -> [CGFloat]? {
            LineRows.of(spans: nil, edges: edges, lineCount: 5, strut: strut, phase: phase).map { zip($0.up, $0.down).map { $0 + $1 } }
        }
        XCTAssertEqual(heights(0), [22, 21, 22, 21, 22])
        XCTAssertEqual(heights(0.25), [22, 21, 22, 22, 21])
        XCTAssertNil(LineRows.of(spans: nil, edges: edges, lineCount: 5, strut: strut))
    }
}
