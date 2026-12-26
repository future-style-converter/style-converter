//
//  TextRangesTests.swift
//  Wave 58 (lane L47) — bold words and ranged lines stay on their words where
//  the runtime changes the text or gives it to another box. Each test names the
//  letters the ranges cover afterwards. Twin: TextRangesTest.kt.
//
//  SEEN FAILING without the fix: every test but the last one of ranges alone.
//

import XCTest
@testable import StyleConverterRuntime

final class TextRangesTests: XCTestCase {

    private func display(_ value: String) -> IRProperty { IRProperty(type: "Display", data: .string(value)) }

    private let ranges = IRMeta(decorations: [IRDecoration(line: "underline", start: 5, end: 9)],
                                textStyles: [IRTextStyle(start: 5, end: 9, bolder: true)])

    private func box(_ id: String, _ props: [IRProperty] = [], text: String? = nil, children: [IRComponent]? = nil,
                     pseudos: IRValue? = nil, meta: IRMeta? = nil) -> IRComponent {
        IRComponent(id: id, name: id, properties: props, selectors: nil, media: nil, children: children,
                    slot: nil, text: text, pseudos: pseudos, meta: meta)
    }

    /// `Read <strong><u>this</u></strong> now` in a box with `props`.
    private func read(_ props: [IRProperty] = [], tag: String? = nil, pseudos: IRValue? = nil) -> IRComponent {
        box("a", props, text: "Read this now", pseudos: pseudos, meta: ranges.with { $0.sourceTag = tag })
    }

    private func letters(_ c: IRComponent?, _ start: Int?, _ end: Int?) -> String? {
        guard let units = c?.text?.utf16, let start, let end, start <= end, end <= units.count else { return nil }
        let from = units.index(units.startIndex, offsetBy: start)
        return String(units[from..<units.index(units.startIndex, offsetBy: end)])
    }

    private func bold(_ c: IRComponent?) -> [String?] { (c?.meta?.textStyles ?? []).map { letters(c, $0.start, $0.end) } }

    private func assertThisIsStyled(_ text: String, _ c: IRComponent?, line: UInt = #line) {
        XCTAssertEqual(c?.text, text, line: line)
        XCTAssertEqual(bold(c), ["this"], line: line)
        XCTAssertEqual((c?.meta?.decorations ?? []).map { letters(c, $0.start, $0.end) }, ["this"], line: line)
    }

    private func bucket(_ role: String, _ text: String) -> [String: IRValue] {
        [role: .object(["properties": .object(["content": .string("\"\(text)\"")]), "_text": .string(text)])]
    }

    func testAnInsideMarkerInFrontOfTheText() throws {
        // <ol style="list-style: lower-roman inside"><li>Read <strong>this</strong> now</li></ol>
        let type = IRProperty(type: "ListStyleType", data: .string("lower-roman"))
        let meta = ranges.with { ($0.sourceTag, $0.markerText, $0.decorations, $0.lang) = ("li", "i.", nil, "en") }
        let item = box("li", [type], text: "Read this now", meta: meta)
        let config = try XCTUnwrap(ListMarkerResolver.resolve(parentTag: "ol", parentProperties: [], childProperties: [type]))
        let joined = InsideMarkerText.join(position: .inside, type: config.type, item: item, listProperties: [])
        XCTAssertEqual(joined?.text, "i. Read this now")
        XCTAssertEqual(bold(joined), ["this"])
        XCTAssertNil(joined?.meta?.markerText)
        XCTAssertNil(joined?.meta?.sourceTag)
        XCTAssertEqual(joined?.meta?.lang, "en")
    }

    func testGeneratedTextInFrontOfTheText() throws {
        let boxless = ContentsPseudoText.mounted(read([display("CONTENTS")], pseudos: .object(bucket("before", "Note: "))))
        assertThisIsStyled("Note: Read this now", boxless)
        // And on into the box that carries the text of an element without one.
        assertThisIsStyled("Note: Read this now", ContentsUnboxing.resolve(box("p", children: [boxless])).children?.first)
        // The renderer's own fold.
        assertThisIsStyled("Note: Read this now", PseudoTextFold.resolve(read(pseudos: .object(bucket("before", "Note: ")))))
        var host = read(pseudos: .object(bucket("before", "Note: ")))
        host = host.withContent(text: host.text, children: [box("b")], runs: [IRRun(text: "Read this now"), IRRun(child: "b")])
        assertThisIsStyled("Note: Read this now", PseudoTextFold.resolve(host))
    }

    func testAnIsolateInFrontOfTheText() throws {
        // A left-to-right element whose text starts right-to-left, with a generated part.
        let text = "אב this"
        let meta = IRMeta(textStyles: [IRTextStyle(start: 3, end: 7, bolder: true)])
        let host = box("a", text: text, pseudos: .object(bucket("before", "- ")), meta: meta)
        let painted = PseudoTextBidi.painted(host, properties: [])
        XCTAssertEqual(painted, "\u{2066}\(text)\u{2069}")
        let drawn = box("a", text: painted, meta: PseudoTextBidi.meta(host, painted: painted))
        XCTAssertEqual(bold(drawn), ["this"])
        XCTAssertEqual(PseudoTextBidi.meta(host, painted: text), meta)
    }

    func testABoxOfItsOwnForTheText() {
        // Text directly in a table gets a row and a cell.
        let table = TableContentsFixup.resolve(read([display("TABLE")]))
        assertThisIsStyled("Read this now", table?.children?.first?.children?.first)
        // Cells without a box join their texts.
        let first = box("x", [display("CONTENTS")], text: "Do ", meta: IRMeta(sourceTag: "td"))
        let row = box("r", children: [first, read([display("CONTENTS")], tag: "td")], meta: IRMeta(sourceTag: "tr"))
        let joined = TableContentsFixup.resolve(box("t", children: [row], meta: IRMeta(sourceTag: "table")))
        assertThisIsStyled("Do Read this now", joined?.children?.first?.children?.first)
    }

    func testAButtonWithoutABoxKeepsItsBoldWord() {
        let meta = IRMeta(sourceTag: "button", lang: "en", textStyles: [IRTextStyle(start: 5, end: 8, bolder: true)])
        let shown = ContentsUnboxing.resolve(box("b", [display("CONTENTS")], text: "Save now", meta: meta))
        XCTAssertNil(shown.meta?.sourceTag)
        XCTAssertEqual(shown.meta?.lang, "en")
        XCTAssertEqual(bold(shown), ["now"])
    }

    func testAClampCutsTheRangeWithTheTextAndLeavesTheMarkerPlain() throws {
        // line-clamp: 1; white-space: pre — "two\nthr" is bold.
        let clamp = IRProperty(type: "LineClamp", data: .object(["type": .string("lines"), "count": .int(1)]))
        let pre = IRProperty(type: "WhiteSpace", data: .string("PRE"))
        let styles = [IRTextStyle(start: 4, end: 11, bolder: true), IRTextStyle(start: 11, end: 13, italic: true)]
        let host = box("a", [clamp, pre], text: "one two\nthree", meta: IRMeta(textStyles: styles))
        let cut = try XCTUnwrap(ClampCut.resolve(host, inherited: [], containingWidth: 358))
        XCTAssertEqual(cut.text, "one two…")
        XCTAssertEqual(bold(cut), ["two"])
    }

    func testARangePastTheTextIsLogged() {
        PropertyTracker._resetForTests()
        XCTAssertNil(PhraseStyles.spans([IRTextStyle(start: 6, end: 12, bolder: true)], text: "Hello world", weight: nil))
        XCTAssertFalse(PropertyTracker.logOnce(key: "text-styles:range-past-text", message: "dup"))
    }

    func testTheRangesAlone() {
        XCTAssertEqual(TextRanges.moved(ranges, behind: nil), ranges)
        XCTAssertEqual(TextRanges.moved(ranges, behind: "\u{1F600}")?.textStyles?.first?.start, 7)
        // A line under the whole text stays one; ranges behind the end go, and "no lines" is not "absent".
        let whole = IRDecoration(line: "overline")
        let both = ranges.with { $0.decorations = [whole] + ($0.decorations ?? []) }
        XCTAssertEqual(TextRanges.cut(both, to: 4)?.decorations, [whole])
        XCTAssertEqual(TextRanges.cut(ranges, to: 5), IRMeta(decorations: []))
        // Only ranged lines go to another box.
        XCTAssertNil(TextRanges.taken(from: box("b", text: "this", meta: IRMeta(decorations: [whole]))))
    }
}
