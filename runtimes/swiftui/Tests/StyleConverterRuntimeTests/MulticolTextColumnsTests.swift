//
//  MulticolTextColumnsTests.swift
//  Wave 58 lane L27: text directly in a multicol container, on the boxes of WPT
//  css-overflow/line-clamp/discard/discard-multicol-001, -002 and -004. Lines
//  are measured with 8px per character.
//

import XCTest
@testable import StyleConverterRuntime

final class MulticolTextColumnsTests: XCTestCase {

    private let mono: (String) -> CGFloat = { CGFloat($0.count) * 8 }

    /// The columns of box `at` of a page: 27ch wide, three columns, two lines high.
    private func columns(_ name: String, _ at: Int) throws -> [String]? {
        let boxes = try CalcSizeAndTextIR.roots(name).filter { root in
            root.properties.contains { $0.type == "ColumnCount" }
        }
        let box = boxes[at]
        var style = StyleBuilder.build(from: box.properties)
        style.size.boxSizing = .contentBox // what WPT capture presumes
        style.size.width = .exact(px: 27 * 8)
        style.size.height = .exact(px: 40)
        let used = try XCTUnwrap(MulticolCaptureBox(style: style, properties: box.properties, gapPx: 8))
        XCTAssertEqual(used.used.count, 3)
        return MulticolTextColumns.resolve(box, box: used, lineHeight: 20) { clamp in
            GreedyLineBreaker.lines(text: box.text ?? "", maxWidth: CGFloat(used.used.widthPx),
                                    measure: self.mono, clamp: clamp)
        }
    }

    func testDiscardDropsTheLineAfterTheLastColumn() throws {
        let three = ["Line 1\nLine 2", "Line 3\nLine 4", "Line 5\nLine 6"]
        for name in ["discard-multicol-001", "discard-multicol-004"] {
            XCTAssertEqual(try columns(name, 0), three, name)
            XCTAssertEqual(try columns(name, 1), three, name)
        }
    }

    func testBlockEllipsisMarksTheLastKeptLine() throws {
        XCTAssertEqual(try columns("discard-multicol-002", 0), ["Line 1\nLine 2", "Line 3\nLine 4", "Line 5\nLine 6…"])
    }

    func testShare() {
        let share = { (lines: Int, capacity: Int?, auto: Bool) in
            MulticolTextColumns.share(lineCount: lines, columns: 3, capacity: capacity, fillAuto: auto, discard: false)
        }
        XCTAssertEqual(share(6, nil, false), .init(perColumn: 2, kept: 6))
        XCTAssertEqual(share(6, 6, false), .init(perColumn: 2, kept: 6))
        XCTAssertEqual(share(6, 6, true), .init(perColumn: 6, kept: 6))
        // More columns than asked for: they overflow to the right.
        XCTAssertEqual(share(8, 2, false), .init(perColumn: 2, kept: 8))
        // One line alone in a column breaks `orphans` / `widows`.
        XCTAssertNil(share(3, nil, false))
        XCTAssertNil(share(7, 2, false))
    }
}
