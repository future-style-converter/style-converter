//
//  DecorationRangesTests.swift
//  Wave 57, lane L3 — lines that cover part of a paragraph.
//
//  The documents are the converter's output for the named WPT tests
//  (schema/conformance/fixtures/v2/decoration-ranges.json); the arithmetic
//  tests use a 10 px advance so that every x can be read off the offsets.
//  Twin: DecorationRangesTest.kt.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class DecorationRangesTests: XCTestCase {

    private typealias Line = DecorationColorOps.DecorationLine

    /// A wrong band count must fail the test, not trap on the next index.
    override func setUp() { continueAfterFailure = false }

    // MARK: - Documents

    private func goldenData() throws -> Data {
        // …/runtimes/swiftui/Tests/StyleConverterRuntimeTests/<file> → the repo root.
        var root = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 { root.deleteLastPathComponent() }
        let url = root.appendingPathComponent("schema/conformance/fixtures/v2/decoration-ranges.json")
        return try Data(contentsOf: url)
    }

    private func golden() throws -> IRDocument {
        try JSONDecoder().decode(IRDocument.self, from: goldenData())
    }

    private func find(_ name: String) throws -> IRComponent {
        func walk(_ c: IRComponent) -> IRComponent? {
            if c.name == name { return c }
            for kid in c.children ?? [] { if let hit = walk(kid) { return hit } }
            return nil
        }
        for root in try golden().components { if let hit = walk(root) { return hit } }
        throw XCTSkip("\(name) is not in the golden")
    }

    /// The component's own JSON without its slot, so that it is a root.
    private func hostJSON(_ name: String) throws -> String {
        let doc = try XCTUnwrap(JSONSerialization.jsonObject(with: goldenData()) as? [String: Any])
        let all = try XCTUnwrap(doc["components"] as? [[String: Any]])
        var host = try XCTUnwrap(all.first { $0["name"] as? String == name })
        host["slot"] = nil
        return try XCTUnwrap(String(data: JSONSerialization.data(withJSONObject: host), encoding: .utf8))
    }

    // MARK: - Arithmetic

    /// Bands over `drawn`, 22 px font with its baseline at 15.
    private func place(_ lines: [Line], _ drawn: String, rtl: Bool = false,
                       lowered: [DecorationInkSkip.Word] = [], ascent: CGFloat = 15,
                       members: [DecorationMembers.Member] = []) -> [DecorationRanges.Band] {
        let visual = DecorationRanges.visualLines(drawn)
        let paragraph = DecorationRanges.Paragraph(fontSizePx: 22, ascentPx: ascent, chPx: 10, style: .solid,
                                                   thicknessPx: nil, underlineOffsetPx: nil, members: members)
        return lines.flatMap { line in
            DecorationRanges.bands(request: line, lines: visual, paragraph: paragraph, rtl: rtl, lowered: lowered,
                                   mapOffset: { $0 }, spanX: { i, from, to in
                (CGFloat(from - visual[i].start) * 10, CGFloat(to - visual[i].start) * 10)
            })
        }
    }

    func testInset009EachUnderlineHasItsOwnWordInsetAndOffset() throws {
        let host = try find("text-decoration-inset-009__1__0")
        let text = try XCTUnwrap(host.text)
        let lines = try XCTUnwrap(DecorationWire.decorationLines(from: host.meta?.decorations, text: text))
        let bands = place(lines, text)
        XCTAssertEqual(bands.count, 2)
        // `ultra-quick brown` = 4..21, trimmed by 0.25em (5.5 px) on each side.
        XCTAssertEqual(bands[0].left, 45.5, accuracy: 0.01)
        XCTAssertEqual(bands[0].width, 159, accuracy: 0.01)
        // Automatic offset: 2/22 of the size below the baseline.
        XCTAssertEqual(bands[0].top, 17)
        // `quick` = 10..15, 0.5em (11 px) wider on each side, 10 px down.
        XCTAssertEqual(bands[1].left, 89, accuracy: 0.01)
        XCTAssertEqual(bands[1].width, 72, accuracy: 0.01)
        XCTAssertEqual(bands[1].top, 25)
    }

    func testStyleMultipleDrawsOneStylePerLine() throws {
        let run = try find("text-decoration-style-multiple__0__2")
        let lines = try XCTUnwrap(DecorationWire.decorationLines(from: run.meta?.decorations, text: "AAAA"))
        XCTAssertEqual(place(lines, "AAAA").map(\.style), [.solid, .dashed, .wavy])
    }

    /// inset-005's heading as the renderer folds it.
    private func inset005() throws -> InlineRunFlow.Folded {
        let host = try find("text-decoration-inset-005__1__0")
        // The renderer passes the inherited list; `color: black` comes from
        // the test's <div>, the host's parent.
        let div = try find("wpt__css-text-decor__text-decoration-inset-005__2")
        let kids = host.children ?? []
        return try XCTUnwrap(InlineRunFlow.fold(
            runs: host.meta?.runs, children: kids, totalChildCount: kids.count,
            containerProperties: host.properties + div.properties.filter { $0.type == "Color" },
            containerLang: nil))
    }

    func testInset005TheLineLeavesTheLoweredWordFreeNotTheRaisedOne() throws {
        let folded = try inset005()
        let words = DecorationInkSkip.words(spans: folded.spans, original: folded.text,
                                            drawn: folded.text, fontSizePx: 22)
        // A text drawn without its members: nothing is lowered in it.
        XCTAssertEqual(DecorationInkSkip.words(spans: folded.spans, original: folded.text,
                                               drawn: "zzz", fontSizePx: 22), [])
        // `row` = 17..20, 22/5 + 1 px under the baseline.
        XCTAssertEqual(words.map(\.range), [17..<20])
        XCTAssertEqual(words[0].inkBottomPx, 5.4, accuracy: 0.01)
        // The line of the next test, 34.5..215.5, without `row` (170..200).
        let bands = place(folded.lines, folded.text, lowered: words)
        XCTAssertEqual(bands.map(\.left), [34.5, 200])
        XCTAssertEqual(bands.map(\.width), [135.5, 15.5])
        // The author can ask for the whole line (the wire of inset-007).
        let none = try JSONDecoder().decode(IRProperty.self, from: Data(
            #"{"type":"TextDecorationSkipInk","data":"NONE"}"#.utf8))
        XCTAssertFalse(DecorationInkSkip.isOn([none]))
        XCTAssertTrue(DecorationInkSkip.isOn([]))
        // A line drawn through the letters, or under the whole word, has no gap.
        let through = folded.lines.map { Line(kind: .lineThrough, color: nil, extent: $0.extent) }
        XCTAssertEqual(place(through, folded.text, lowered: words).count, 1)
        XCTAssertEqual(DecorationInkSkip.crossed(words, topPx: 5.4, thickness: 2), [])
    }

    func testInset005OneLineRunsUnderTheRaisedAndTheLoweredWord() throws {
        let folded = try inset005()
        XCTAssertEqual(folded.text, "the ultra-quick brown fox")
        XCTAssertEqual(folded.lines.map(\.kind), [.underline])
        let bands = place(folded.lines, folded.text)
        XCTAssertEqual(bands.count, 1)
        // `ultra-quick brown` = 4..21, 0.25em wider on both sides, one level.
        XCTAssertEqual(bands[0].left, 34.5, accuracy: 0.01)
        XCTAssertEqual(bands[0].width, 181, accuracy: 0.01)
        XCTAssertEqual(bands[0].top, 17)
    }

    func testAnOverlineAndALineThroughFollowTheRaisedAndTheLoweredWord() throws {
        // inset-005's heading with the two lines Chrome 155 moves along
        // (text-decoration-color has them on a sub and a sup).
        let folded = try inset005()
        let members = DecorationMembers.of(original: folded.text, drawn: folded.text, spans: folded.spans, fontSizePx: 22)
        func bands(_ kind: DecorationColorOps.LineKind) -> [DecorationRanges.Band] {
            place(folded.lines.map { Line(kind: kind, color: nil, extent: $0.extent) }, folded.text,
                  ascent: 21.31, members: members)
        }
        func tops(_ all: [DecorationRanges.Band]) -> Set<Int> { Set(all.map { Int(($0.top * 10).rounded()) }) }
        let strike = bands(.lineThrough)
        // The outer ends keep the inset, the parts touch.
        XCTAssertEqual(strike[0].left, 34.5, accuracy: 0.01)
        XCTAssertEqual(strike[strike.count - 1].left + strike[strike.count - 1].width, 215.5, accuracy: 0.01)
        for (a, b) in zip(strike, strike.dropFirst()) { XCTAssertEqual(a.left + a.width, b.left, accuracy: 0.01) }
        // Tenths of a pixel under the line box's top. The baseline is 21; an
        // 18.33 px word (ascent 18) is raised by 8.33 or lowered by 5.4.
        XCTAssertEqual(tops(strike), [129, 79, 219])
        XCTAssertEqual(tops(bands(.overline)), [-20, -70, 70])
        // The underline stays level.
        XCTAssertEqual(bands(.underline).count, 1)
    }

    private func line(_ start: Int, _ end: Int, inset: CGFloat = 0, clone: Bool = false) -> Line {
        let l = DecorationLength(px: inset)
        return Line(kind: .underline, color: nil,
                    extent: DecorationExtent(start: start, end: end, insetStart: l, insetEnd: l, clone: clone))
    }

    func testAWrappedBoxIsTrimmedAtItsOwnTwoEndsOrAtEachPartWhenCloned() {
        // Broken after each word; a space left at a line end is not underlined.
        let drawn = "aaaa \nbbbb\ncccc"
        let slice = place([line(0, 15, inset: 5)], drawn)
        XCTAssertEqual(slice.map(\.left), [5, 0, 0])
        XCTAssertEqual(slice.map(\.width), [35, 40, 35])
        let clone = place([line(0, 15, inset: 5, clone: true)], drawn)
        XCTAssertEqual(clone.map(\.left), [5, 5, 5])
        XCTAssertEqual(clone.map(\.width), [30, 30, 30])
    }

    func testAnInsetWiderThanTheWordLeavesNoLine() {
        XCTAssertEqual(place([line(0, 4, inset: 20)], "aaaa"), [])
    }

    func testRightToLeftTextStartsAtTheRight() {
        let x = DecorationExtent(start: 0, end: 4, insetStart: DecorationLength(px: 10),
                                 insetEnd: DecorationLength(px: -10))
        let band = place([Line(kind: .underline, color: nil, extent: x)], "aaaa", rtl: true)
        XCTAssertEqual(band.map(\.left), [-10])
        XCTAssertEqual(band.map(\.width), [40])
    }

    func testLengthsParseByUnitAndRefuseWhatTheyCannotRead() {
        XCTAssertEqual(DecorationLength.parse("-0.25em"), DecorationLength(em: -0.25))
        XCTAssertEqual(DecorationLength.parse("2ch"), DecorationLength(ch: 2))
        XCTAssertEqual(DecorationLength.parse("from-font"), .auto)
        XCTAssertEqual(DecorationLength.parse("0"), .zero)
        XCTAssertNil(DecorationLength.parse("5"))
        XCTAssertNil(DecorationLength.parse("calc(1px + 2px)"))
    }

    func testWireOffsetsCountUtf16UnitsAndTheLabelCountsCharacters() {
        // The flag is one Character and four UTF-16 units.
        XCTAssertEqual(DecorationWire.characterOffset(5, in: "\u{1F1EB}\u{1F1F7}ab"), 2)
        XCTAssertEqual(DecorationWire.characterOffset(99, in: "ab"), 2)
    }

    func testOffsetsFollowTheTextThroughAddedBreaksAndTransforms() throws {
        // The breaker put a line end where a space was.
        let map = try XCTUnwrap(DecorationRanges.offsetMap(original: "aa bb", drawn: "aa\nbb"))
        XCTAssertEqual([0, 3, 5].map(map), [0, 3, 5])
        // A transform that changes letters keeps positions only at equal length.
        XCTAssertEqual(DecorationRanges.offsetMap(original: "aa bb", drawn: "AA BB")?(3), 3)
        XCTAssertNil(DecorationRanges.offsetMap(original: "aß", drawn: "ASS"))
    }

    func testABoxWhoseLettersChangedUnderlinesTheWholeText() throws {
        // inset-009's two boxes over a text of another length: from one end of
        // the text to the other, each still with its own inset.
        let host = try find("text-decoration-inset-009__1__0")
        let lines = try XCTUnwrap(DecorationWire.decorationLines(from: host.meta?.decorations, text: host.text ?? ""))
        let bands = place(DecorationRanges.wholeText(lines), "ASS b")
        XCTAssertEqual(bands.map(\.left), [5.5, -11])
        XCTAssertEqual(bands.map(\.width), [39, 72])
        // The overlay needs a laid-out paragraph, so that it asks is pinned on its source.
        var root = URL(fileURLWithPath: #filePath)
        for _ in 0..<3 { root.deleteLastPathComponent() }
        let file = "Sources/StyleConverterRuntime/Renderer/ComponentRenderer.swift"
        let source = try String(contentsOf: root.appendingPathComponent(file), encoding: .utf8)
        XCTAssertTrue(source.contains("map == nil ? DecorationRanges.wholeText(decorationRequests)"))
    }

    // MARK: - Rendered

    /// inset-009's `<div>`, drawn with the harness's Inter: the green line lies
    /// under `quick` alone and sticks out by half an em on both sides.
    @MainActor
    func testInset009RendersTheGreenLineUnderItsWord() throws {
        VerticalDocRaster.inter(true)
        defer { VerticalDocRaster.inter(false) }
        let font = try XCTUnwrap(UIFont(name: "Inter-Bold", size: 32) ?? UIFont(name: "Inter", size: 32))
        let measure = GreedyLineBreaker.measurer(font: font, letterSpacingPx: nil, wordSpacingPx: nil)
        let json = try hostJSON("text-decoration-inset-009__1__0")
        let green = try VerticalDocRaster.box(json) { r, g, b in VerticalDocRaster.isGreen(r, g, b) }
        XCTAssertEqual(green.width, measure("quick") + 32, accuracy: 3)
        XCTAssertEqual(green.height, 3, accuracy: 1)
    }
}
