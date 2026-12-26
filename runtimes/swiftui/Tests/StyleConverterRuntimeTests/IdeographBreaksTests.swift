//
//  IdeographBreaksTests.swift
//  Wave 58 lane L27: line breaks in text without spaces (UAX #14), spaces and
//  punctuation that hang at a line end (css-text-3 §4.1.3, §8.3).
//

import XCTest
@testable import StyleConverterRuntime

final class IdeographBreaksTests: XCTestCase {

    /// Every character is 60 wide, like the 60px text of the WPT pages.
    private let wide: (String) -> CGFloat = { CGFloat($0.count) * 60 }

    private func text(_ name: String, _ at: Int) throws -> String {
        try XCTUnwrap(try CalcSizeAndTextIR.roots(name)[at].text)
    }

    func testClosingMarksStayWithTheLineBefore() throws {
        // hanging-punctuation-inline-001's blue box.
        let blue = try text("hanging-punctuation-inline-001", 0)
        XCTAssertEqual(blue, "字字字字」")
        XCTAssertEqual(IdeographBreaks.offsets(in: blue), [1, 2, 3])
        XCTAssertEqual(GreedyLineBreaker.lines(text: blue, maxWidth: 240, measure: wide), ["字字字", "字」"])
    }

    func testOpeningMarksStayWithTheLineAfter() {
        XCTAssertEqual(IdeographBreaks.offsets(in: "字「字」字"), [1, 4])
    }

    func testOtherTextGetsNoBreaks() {
        for word in ["example.", "don't", "a\u{A0}b", "日本\u{A0}".suffix(1) + "x", ""] {
            XCTAssertEqual(IdeographBreaks.offsets(in: String(word)), [], String(word))
        }
        // A combining mark stays with its kana.
        XCTAssertEqual(IdeographBreaks.offsets(in: "か\u{3099}き"), [2])
    }

    /// css-text-3 §5.2 `word-break: keep-all`: only punctuation gives a break.
    /// Same rows as the Compose twin.
    func testKeepAllLeavesOnlyTheBreaksBesidePunctuation() throws {
        let rows: [(String, [Int])] = [("字字字字", []), ("한국어", []), ("ab字", []), ("人々字", []),
                                       ("字、字字「字」字", [2, 4, 7])]
        for (text, breaks) in rows {
            XCTAssertEqual(IdeographBreaks.offsets(in: text, keepAll: true), breaks, text)
        }
        let kana = "まだよくています。しかし特"
        let lines = GreedyLineBreaker.lines(text: kana, maxWidth: 240, measure: wide, keepAll: true)
        XCTAssertEqual(lines, ["まだよくています。", "しかし特"])
        // The long line has no break left, so TextKit may not cut it either.
        XCTAssertFalse(GreedyLineBreaker.hasUnbreakableOverflowingLine(["字字字字字"], maxWidth: 240, measure: wide))
        XCTAssertTrue(GreedyLineBreaker.hasUnbreakableOverflowingLine(["字字字字字"], maxWidth: 240, keepAll: true,
                                                                      measure: wide))
        XCTAssertFalse(SoftHyphenPolicy.admitsPreBreak("字字字字", dictionary: false, horizontal: true, keepAll: true))
        XCTAssertTrue(SoftHyphenPolicy.admitsPreBreak("字、字字", dictionary: false, horizontal: true, keepAll: true))
        XCTAssertFalse(DecorationOps.hasSoftWrapOpportunity("字字字字", keepAll: true))
        XCTAssertTrue(DecorationOps.hasSoftWrapOpportunity("字字 字字", keepAll: true))
    }

    /// The declaration reaches the label's config, in both spellings of the wire.
    func testKeepAllIsRead() {
        for word in ["KEEP_ALL", "keep-all"] {
            XCTAssertTrue(StyleBuilder.build(from: [IRProperty(type: "WordBreak", data: .string(word))]).text.keepAll, word)
        }
        XCTAssertFalse(StyleBuilder.build(from: [IRProperty(type: "WordBreak", data: .string("NORMAL"))]).text.keepAll)
    }

    /// Six ideographs in a box three wide: two lines, and one with keep-all.
    /// The text is transparent, the box green.
    @MainActor
    func testKeepAllKeepsTheBoxOneLineHigh() throws {
        for (word, bottom) in [("NORMAL", 39), ("KEEP_ALL", 19)] {
            let doc = Self.greenBox.replacingOccurrences(of: "WORD", with: word)
            let img = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(doc).first))
            let green = try XCTUnwrap(img.span([0, 128, 0], column: 1), word)
            XCTAssertEqual(green, 0...bottom, word)
        }
    }

    private static let greenBox = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"n0","name":"n0","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.50196,"b":0}}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0}}},{"type":"WordBreak","data":"WORD"}],"text":"字字字字字字"}]}
"""#

    /// hanging-punctuation-block-bound-001 at its 240px: without the property
    /// the stop needs room of its own, with it the line is `ています。`.
    func testAllowEndHangsTheStop() throws {
        let kana = try text("hanging-punctuation-block-bound-001", 0)
        XCTAssertEqual(GreedyLineBreaker.lines(text: kana, maxWidth: 240, measure: wide),
                       ["まだよく", "ていま", "す。しか", "し特"])
        XCTAssertEqual(GreedyLineBreaker.lines(text: kana, maxWidth: 240, measure: wide,
                                               hanging: HangingPunctuation(end: true)),
                       ["まだよく", "ています。", "しかし特"])
        // Those lines are drawn as they are, also the one that sticks out.
        let end = HangingPunctuation(end: true)
        XCTAssertTrue(HangingPunctuation.hangs(["ています。"], end, width: 240, measure: wide))
        XCTAssertFalse(HangingPunctuation.hangs(["ています。"], end, width: 300, measure: wide))
        XCTAssertFalse(HangingPunctuation.hangs(["marks"], end, width: 240, measure: wide))
    }

    /// hanging-punctuation-inline-001's orange box: the bracket is in a span
    /// that alone declares `last`.
    func testLastHangsTheClosingBracket() throws {
        let host = try CalcSizeAndTextIR.roots("hanging-punctuation-inline-001")[1]
        let hanging = HangingPunctuation.extract(host: host.properties, lastMember: host.children?.last)
        XCTAssertEqual(hanging, HangingPunctuation(last: true))
        XCTAssertEqual(GreedyLineBreaker.lines(text: "字字字字」", maxWidth: 240, measure: wide, hanging: hanging),
                       ["字字字字」"])
        XCTAssertTrue(HangingPunctuation.hangs(["字字字字」"], hanging, width: 240, measure: wide))
    }

    func testFirstHangsAnIdeographicSpace() throws {
        let host = try CalcSizeAndTextIR.roots("hanging-punctuation-first-002")[0]
        let hanging = try XCTUnwrap(HangingPunctuation.extract(from: host.properties))
        XCTAssertEqual(hanging.leading(try XCTUnwrap(host.text)), "\u{3000}")
        XCTAssertEqual(hanging.leading("字"), "")
    }

    func testNoneIsNoHanging() {
        XCTAssertNil(HangingPunctuation.extract(from: [
            IRProperty(type: "HangingPunctuation", data: .array([.string("NONE")])),
        ]))
    }

    /// text-decoration-skip-spaces-001: only the ogham mark, the one space with
    /// ink, has to fit beside the letters; what follows it hangs.
    func testTrailingSpacesHang() throws {
        let roots = try CalcSizeAndTextIR.roots("text-decoration-skip-spaces-001")
        let spaces = try XCTUnwrap(roots.compactMap(\.text).first { $0.contains("ABCDEF") })
        let lines = GreedyLineBreaker.lines(text: spaces, maxWidth: 60 * 16, measure: wide)
        XCTAssertEqual(lines.last, "ABCDEF \u{A0}\u{1680}")
        XCTAssertEqual(lines.count, 2)
        XCTAssertEqual(HangingSpaces.fitting("A \u{1680}\u{2000}"), "A ")
        XCTAssertEqual(HangingSpaces.drawn("A \u{1680}\u{2000}"), "A \u{1680}")
        XCTAssertEqual(HangingSpaces.fitting("A \u{A0}"), "A \u{A0}")
    }

    func testTheLabelAsksForItsOwnBreaks() {
        XCTAssertTrue(SoftHyphenPolicy.admitsPreBreak("字字字字」", dictionary: false, horizontal: true))
        // A vertical run wraps at its height, which the pre-break does not know.
        XCTAssertFalse(SoftHyphenPolicy.admitsPreBreak("字字字字」", dictionary: false, horizontal: false))
    }
}
