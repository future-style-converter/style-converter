//
//  HangingIndentTests.swift
//  Wave 61: a negative `text-indent` (css-text-3 §8.1). Every letter is 10px wide.
//

import XCTest
@testable import StyleConverterRuntime

final class HangingIndentTests: XCTestCase {

    private let mono: (String) -> CGFloat = { CGFloat($0.count) * 10 }

    /// Boxes and underlines of the lines below stand where their letters stand: behind the strip.
    func testWhatIsDrawnOverALaterLineCountsItsStrip() {
        let text = "aa bb\ncc dd"
        let measurer = DecorationRunMeasurer(drawn: text, pieces: [], lineLeads: FirstLineIndent.lineLeads(text, hang: 24), base: mono)
        XCTAssertEqual(measurer.x(0, 3), 30)
        XCTAssertEqual(measurer.x(6, 6), 24)
        XCTAssertEqual(measurer.x(6, 9), 54)
        XCTAssertEqual(measurer.cellStart(6, 9), 54)
        XCTAssertEqual(measurer.lineWidth(0, 5), 50)
        XCTAssertEqual(measurer.lineWidth(6, 11), 74)
        // The strip belongs to the line, not to a letter of it.
        XCTAssertEqual(measurer.advance(6, 11), 50)
    }

    /// Justified: the first line fills its own, larger room.
    func testTheFirstLineIsStretchedOverItsOwnRoom() {
        let gaps = JustifiedLines().gaps(lines: ["aa bb cc", "dd ee", "ff"], paragraphLines: [3], maxWidth: 70,
                                         firstLineMore: 24, measure: mono)
        XCTAssertEqual(gaps, [2: 7, 5: 7, 11: 20])
    }

    /// Wave 63: `<span hidden>x</span>HHH…<div>a block</div>`: what puts nothing on the line leaves the text its first line,
    /// and only that is indented (css-text-3 §8.1).
    @MainActor
    func testTheTextBehindAHiddenBoxBeginsTheBlock() throws {
        VerticalDocRaster.inter(true)
        defer { VerticalDocRaster.inter(false) }
        /// Where the letters of the first and of the second line start.
        func starts(_ first: String, tag: String = "span", block: Bool = true, space: String = "") throws -> [Int?] {
            let words = Array(repeating: "HHHH", count: 12).joined(separator: " ")
            let run = block ? #",{"child":"d"}"# : ""
            let end = block ? #",{"id":"d","name":"d","slot":{"parent":"p"},"properties":[{"type":"Height","data":{"type":"length","px":5}}]}"# : ""
            let json = #"""
            {"id":"p","name":"p","text":"\#(words)","meta":{"runs":[{"child":"s"},{"text":"\#(space)\#(words)"}\#(run)]},"properties":[{"type":"TextIndent","data":{"type":"length","px":40}},
              {"type":"FontSize","data":{"px":20}},{"type":"LineHeight","data":{"original":{"type":"length","px":30}}}]},
            {"id":"s","name":"s","slot":{"parent":"p"},"meta":{"sourceTag":"\#(tag)"},"properties":[\#(first)]}\#(end)
            """#
            return try [15, 45].map { try VerticalDocRaster.runs(json, y: $0, VerticalDocRaster.isBlack).first?.lowerBound }
        }
        let none = #"{"type":"Display","data":"NONE"}"#
        for (name, got) in try [("hidden", starts(none)), ("hidden, no block", starts(none, block: false)), ("an empty phrase", starts("")), ("hidden, a space", starts(none, space: " ")),
                                ("a hidden block", starts(none, tag: "div"))] {
            XCTAssertEqual(try XCTUnwrap(got[0], name), 41, accuracy: 3, name)
            XCTAssertEqual(try XCTUnwrap(got[1], name), 1, accuracy: 3, name)
        }
        // A block has the first line for itself, however low it is.
        XCTAssertEqual(try XCTUnwrap(starts(#"{"type":"Height","data":{"type":"length","px":1}}"#, tag: "div")[0]), 1, accuracy: 3)
    }

    /// The text behind a `<br>` is a label of its own, and no first line, whatever the sign (wave 63).
    func testOnlyTheLabelThatBeginsTheBlockIsIndented() {
        var text = TextConfig()
        text.textIndentPx = -24
        XCTAssertNil(FirstLineIndent.behindFirstLine(text, capture: true).textIndentPx)
        text.textIndentPx = 24
        XCTAssertNil(FirstLineIndent.behindFirstLine(text, capture: true).textIndentPx)
        XCTAssertEqual(FirstLineIndent.behindFirstLine(text, capture: false).textIndentPx, 24)
    }
}
