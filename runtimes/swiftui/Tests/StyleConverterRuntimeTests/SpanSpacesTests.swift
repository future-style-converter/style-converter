//
//  SpanSpacesTests.swift
//  Wave 61: a space at the start or the end of a span is as wide as the span's words. It was measured in the line's
//  size: a line of small capitals with a 24px word was held for 2px narrower than it is drawn, one word too many
//  stood on it, SwiftUI broke it once more, and the lines lay over each other.
//

import XCTest
@testable import StyleConverterRuntime

final class SpanSpacesTests: XCTestCase {

    private func pieces(_ text: String, _ spans: [(Int, Int, CGFloat)]) throws -> [String] {
        let made = spans.map { span -> InlineRunFlow.Span in
            var style = InlineSpanRing.Style()
            style.fontSizePx = span.2
            return InlineRunFlow.Span(start: span.0, end: span.1, style: style, statedLossTypes: [])
        }
        let marks = try XCTUnwrap(FaceMarks(text: text, original: text, spans: made))
        return marks.pieces(marks.text).map { "\($0.text)@\(Int($0.face?.fontSizePx ?? 0))" }
    }

    func testTheSpacesOfASpanAreItsOwn() throws {
        // "B" "IG" " W" "ORD": the space comes with the W, whatever stands before it; the word stays one piece.
        XCTAssertEqual(try pieces("BIG WORD", [(0, 1, 24), (1, 3, 17), (3, 5, 24), (5, 8, 17)]), ["B@24", "IG@17", " @24", "W@24", "ORD@17"])
        XCTAssertEqual(try pieces("a word b", [(1, 6, 24)]), ["a@0", " @24", "word@24", " b@0"])
        XCTAssertEqual(try pieces("a word b", [(2, 7, 24)]), ["a @0", "word@24", " @24", "b@0"])
        // Outside of a span it is the line's, between two words of one it was the span's before.
        XCTAssertEqual(try pieces("a word b", [(2, 6, 24)]), ["a @0", "word@24", " b@0"])
        XCTAssertEqual(try pieces("a big word", [(1, 10, 24)]), ["a@0", " @24", "big@24", " @24", "word@24"])
    }

    /// The small capitals of a `<small>` are 0.7 of ITS size, not of the size its line has.
    func testTheSmallCapitalsOfASmallWord() throws {
        let word = IRComponent(id: "s", name: "s", properties: [], selectors: nil, media: nil, children: nil, slot: nil,
                               text: "Word", pseudos: nil, meta: IRMeta(sourceTag: "small"))
        let own = [IRProperty(type: "FontFamily", data: .array([.string("Georgia")])), IRProperty(type: "FontSize", data: .object(["px": .double(20)])),
                   IRProperty(type: "FontVariantCaps", data: .string("SMALL_CAPS"))]
        let line = IRComponent(id: "p", name: "p", properties: own, selectors: nil, media: nil, children: [word], slot: nil,
                               text: "A Word", pseudos: nil, meta: IRMeta(sourceTag: "p"))
            .withContent(text: "A Word", children: [word], runs: [IRRun(text: "A "), IRRun(child: "s")])
        let drawn = try XCTUnwrap(DrawnSmallCaps.applied(line).children?.first)
        let size = try XCTUnwrap(drawn.children?.first?.properties.first { $0.type == "FontSize" }?.data)
        XCTAssertEqual(size["original"]?["value"]?.doubleValue, 70)
        let runs = try XCTUnwrap(drawn.meta?.runs)
        XCTAssertEqual(runs.compactMap(\.text), ["W"])
    }
}
