//
//  PhraseStylesTests.swift
//  Wave 58 (item 58.37) — bold and slanted words of a sentence.
//
//  The document is the converter's output for the named WPT tests
//  (schema/conformance/fixtures/v2/text-styles.json). Twin: PhraseStylesTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class PhraseStylesTests: XCTestCase {

    override func setUp() { continueAfterFailure = false }

    private func component(startingWith start: String) throws -> IRComponent {
        // …/runtimes/swiftui/Tests/StyleConverterRuntimeTests/<file> → the repo root.
        var root = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 { root.deleteLastPathComponent() }
        let url = root.appendingPathComponent("schema/conformance/fixtures/v2/text-styles.json")
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(contentsOf: url))
        return try XCTUnwrap(doc.components.first { $0.text?.hasPrefix(start) == true })
    }

    private func words(_ c: IRComponent) throws -> [(String, InlineSpanRing.Style)] {
        let text = Array(try XCTUnwrap(c.text))
        let spans = try XCTUnwrap(PhraseStyles.spans(c.meta?.textStyles, text: c.text, weight: nil))
        return spans.map { (String(text[$0.start..<$0.end]), $0.style) }
    }

    func testTheWordsOfTheSource() throws {
        // css-contain/contain-animation-001: "… and <strong>no red</strong>."
        let bold = try words(component(startingWith: "Test passes if there is a filled green square"))
        XCTAssertEqual(bold.map(\.0), ["no red"])
        XCTAssertEqual(bold[0].1.fontWeight, 700)
        XCTAssertFalse(bold[0].1.italic)
        // css-text-decor/text-decoration-subelements-003: "an <i>extra</i> green underline".
        let slanted = try words(component(startingWith: "Test passes if all the text below"))
        XCTAssertEqual(slanted.map(\.0), ["extra"])
        XCTAssertNil(slanted[0].1.fontWeight)
        XCTAssertTrue(slanted[0].1.italic)
    }

    func testBolderCountsFromTheComponentsWeight() {
        // css-fonts-4 §2.2.1, the relative-weight table.
        XCTAssertEqual([100, 300, 400, 500, 600, 900].map(PhraseStyles.bolder), [400, 400, 700, 700, 900, 900])
    }

    func testOffsetsAreUTF16OnTheWireAndCharactersInTheLabel() throws {
        // One emoji: two UTF-16 units, one character.
        let styles = [IRTextStyle(start: 3, end: 5, bolder: true)]
        let span = try XCTUnwrap(PhraseStyles.spans(styles, text: "\u{1F600} no", weight: nil)?.first)
        XCTAssertEqual([span.start, span.end], [2, 4])
        // Behind an inside list marker the offsets would name other letters.
        XCTAssertNil(PhraseStyles.spans(styles, text: "\u{1F600} no", weight: nil, shifted: true))
        XCTAssertNil(PhraseStyles.spans([IRTextStyle(start: 3, end: 9, bolder: true)], text: "no red", weight: nil))
    }

    func testAGeneratedPrefixMovesTheRanges() {
        let meta = IRMeta(sourceTag: "p", textStyles: [IRTextStyle(start: 0, end: 2, italic: true)])
        let moved = TextRanges.moved(meta, behind: "1. ")
        XCTAssertEqual(moved?.textStyles, [IRTextStyle(start: 3, end: 5, italic: true)])
        XCTAssertEqual(moved?.sourceTag, "p")
        XCTAssertEqual(TextRanges.moved(meta, behind: nil), meta)
    }

    func testTheReaderRefusesWhatNoProducerMayWrite() {
        let good = "[{\"start\":0,\"end\":2,\"fontWeight\":\"bolder\"}]"
        XCTAssertNoThrow(try decode(good))
        for bad in ["{}", "[]", "[{\"start\":3}]", "[{\"start\":4,\"end\":4,\"fontWeight\":\"bolder\"}]",
                    "[{\"start\":0,\"end\":2,\"fontWeight\":700}]", "[{\"start\":0,\"end\":2,\"color\":\"red\"}]"] {
            XCTAssertThrowsError(try decode(bad), bad)
        }
    }

    /// `Int(1e30)` traps, which no `try` catches: without the fix this test ends the process.
    func testAnOffsetNoTextCanHaveIsADecodeError() {
        for list in [#""textStyles":[{"start":0,"end":1e30,"fontWeight":"bolder"}]"#,
                     #""textStyles":[{"start":0,"end":9223372036854775000,"fontWeight":"bolder"}]"#,
                     #""decorations":[{"line":"underline","start":0,"end":1e30}]"#] {
            let json = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"a","name":"a","properties":[],"text":"x","meta":{\#(list)}}]}"#
            XCTAssertThrowsError(try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)), list)
        }
        XCTAssertNil(IRValue.double(1e30).intValue)
        XCTAssertEqual(IRValue.double(-2.5).intValue, -2)
    }

    private func decode(_ list: String) throws -> IRDocument {
        let json = """
        { "irVersion": 2, "minReaderVersion": 2, "components": [
          { "id": "a-1", "name": "A", "properties": [], "text": "no red", "meta": { "textStyles": \(list) } } ] }
        """
        return try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8))
    }

    func testTheFoldMeasuresABoldWordAsBold() throws {
        // 10 pt a letter, 12 pt a bold one: 100 pt plain, 108 pt drawn.
        let text = "ab bold cd"
        let spans = PhraseStyles.spans([IRTextStyle(start: 3, end: 7, bolder: true)], text: text, weight: nil)
        let marks = try XCTUnwrap(FaceMarks(text: text, original: text, spans: spans))
        let measure: (String) -> CGFloat = { s in
            var total: CGFloat = 0
            for piece in marks.pieces(s) {
                let advance: CGFloat = piece.face?.fontWeight == 700 ? 12 : 10
                total += CGFloat(piece.text.count) * advance
            }
            return total
        }
        XCTAssertEqual(measure(marks.text), 108)
        let lines = GreedyLineBreaker.lines(text: marks.text, maxWidth: 105, measure: measure)
        XCTAssertEqual(lines.map(FaceMarks.unmark), ["ab bold", "cd"])
        // In the paragraph's face it would have stayed on one line, too long for the box.
        let plain = GreedyLineBreaker.lines(text: text, maxWidth: 105, measure: { CGFloat($0.count) * 10 })
        XCTAssertEqual(plain, [text])
    }

    func testMarksChangeLettersOnlyAndOnlyForAnotherFace() throws {
        let text = "x non-red. y"
        var style = InlineSpanRing.Style()
        style.fontWeight = 700
        let bold = InlineRunFlow.Span(start: 2, end: 10, style: style, statedLossTypes: [])
        let marked = Array(try XCTUnwrap(FaceMarks(text: text, original: text, spans: [bold])).text)
        XCTAssertEqual(marked.count, text.count)
        // The hyphen is where a line may break.
        XCTAssertEqual(marked[5], "-")
        // Wave 60: a sign is as wide as in its own face; a break after it goes by the sign (FaceMarks.plain).
        XCTAssertNotEqual(marked[9], ".")
        XCTAssertEqual(FaceMarks.plain(try XCTUnwrap(marked[9].unicodeScalars.first)), ".")
        XCTAssertNotEqual(marked[2], "n")
        XCTAssertEqual(FaceMarks.unmark(String(marked)), text)
        // An underline does not move the letters.
        var line = InlineSpanRing.Style()
        line.underline = true
        let ink = InlineRunFlow.Span(start: 2, end: 10, style: line, statedLossTypes: [])
        XCTAssertNil(FaceMarks(text: text, original: text, spans: [ink]))
    }
}
