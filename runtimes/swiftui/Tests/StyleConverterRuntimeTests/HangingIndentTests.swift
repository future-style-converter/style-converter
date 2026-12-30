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

    /// The text behind a `<br>` is a label of its own, and no first line. A positive indent stays as it was.
    func testOnlyTheLabelThatBeginsTheBlockHangs() {
        var text = TextConfig()
        text.textIndentPx = -24
        XCTAssertNil(FirstLineIndent.behindFirstLine(text, capture: true).textIndentPx)
        text.textIndentPx = 24
        XCTAssertEqual(FirstLineIndent.behindFirstLine(text, capture: true).textIndentPx, 24)
    }
}
