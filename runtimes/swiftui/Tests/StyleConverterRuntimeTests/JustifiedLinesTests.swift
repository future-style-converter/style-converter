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

    /// Wave 58 (L47): the lines are counted in the faces they are drawn in. With bold words measured as regular ones
    /// the count was a line short at some widths, and the real last line was stretched.
    @MainActor
    func testTheLastLineOfATextWithBoldWordsIsNotStretched() throws {
        VerticalDocRaster.inter(true); defer { VerticalDocRaster.inter(false) }
        // Short narrow words: several of them go over to the last line in bold, and only a line with a space stretches.
        let words = Array(repeating: "till", count: 40).joined(separator: " ")
        let bold = #"{"start":0,"end":\#(words.count),"fontWeight":"bolder"}"#
        func lastLineEnd(_ align: String, _ width: Int) throws -> Int? {
            let props = #"{"type":"Width","data":{"type":"length","px":\#(width)}},{"type":"TextAlign","data":"\#(align)"}"#
            let json = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"a","name":"a","properties":[\#(props)],"text":"\#(words)","meta":{"textStyles":[\#(bold)]}}]}"#
            let raster = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(json).first), height: 240)
            func isInk(_ x: Int, _ y: Int) -> Bool { raster.rgb(x, y)[0] < 128 }
            let rows = (0..<240).filter { y in (0..<raster.width).contains { isInk($0, y) } }
            // The last line: up from its last row for less than one line box.
            guard let bottom = rows.last else { return nil }
            return (0..<raster.width).last { x in (max(0, bottom - 11)...bottom).contains { isInk(x, $0) } }
        }
        for width in stride(from: 150, through: 340, by: 10) {
            let plain = try XCTUnwrap(lastLineEnd("START", width))
            let justified = try XCTUnwrap(lastLineEnd("JUSTIFY", width))
            XCTAssertEqual(justified, plain, accuracy: 1, "\(width) px")
        }
    }

    func testTextJustifyNoneTurnsItOff() {
        let align = IRProperty(type: "TextAlign", data: .string("JUSTIFY"))
        let none = IRProperty(type: "TextJustify", data: .string("NONE"))
        XCTAssertEqual(JustifiedLines.extract(from: [align]), JustifiedLines())
        XCTAssertNil(JustifiedLines.extract(from: [align, none]))
    }
}
