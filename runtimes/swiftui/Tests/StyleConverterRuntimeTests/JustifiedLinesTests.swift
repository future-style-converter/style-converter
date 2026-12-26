//
//  JustifiedLinesTests.swift
//  Wave 58 lane L27: `text-align: justify`. Lines are measured with 8px per
//  character.
//

import XCTest
@testable import StyleConverterRuntime

final class JustifiedLinesTests: XCTestCase {

    private let mono: (String) -> CGFloat = { CGFloat($0.count) * 8 }

    /// block-ellipsis-032's third box: clamped to one line, so that line is not
    /// the last one of its paragraph, and it is stretched.
    func testAClampedLineIsJustified() throws {
        let box = try XCTUnwrap(try CalcSizeAndTextIR.roots("block-ellipsis-032").first {
            JustifiedLines.extract(from: $0.properties) != nil
        })
        let justify = try XCTUnwrap(JustifiedLines.extract(from: box.properties))
        let gaps = justify.gaps(lines: ["This text is justified…"], paragraphLines: [2], maxWidth: 29 * 8, measure: mono)
        // 29 − 23 characters of room over three spaces.
        XCTAssertEqual(gaps, [4: 16, 9: 16, 12: 16])
    }

    func testLastLinesStayFlushLeft() {
        let lines = ["aa bb", "cc", "dd ee", "ff gg"]
        let gaps = JustifiedLines().gaps(lines: lines, paragraphLines: [3, 1], maxWidth: 80, measure: mono)
        // Line 2 has no space; lines 3 and 4 end their paragraphs.
        XCTAssertEqual(gaps, [2: 40])
        let all = JustifiedLines(lastLines: true).gaps(lines: lines, paragraphLines: [3, 1], maxWidth: 80, measure: mono)
        XCTAssertEqual(all, [2: 40, 11: 40, 17: 40])
    }

    func testTextJustifyNoneTurnsItOff() {
        let align = IRProperty(type: "TextAlign", data: .string("JUSTIFY"))
        let none = IRProperty(type: "TextJustify", data: .string("NONE"))
        XCTAssertEqual(JustifiedLines.extract(from: [align]), JustifiedLines())
        XCTAssertNil(JustifiedLines.extract(from: [align, none]))
    }
}
