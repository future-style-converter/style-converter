//
//  InsideMarkerTextTests.swift
//  Wave 58 (lane L15, U11) — an `inside` counter marker is the first word of its item's
//  text (css-lists-3 §3.5). Twin of InsideMarkerTextTest.kt. Real wire: the first row of
//  css-counter-styles/armenian/css3-counter-styles-007 (wave57-final), names shortened.
//
//  What must fail it: `join` returning nil.
//

import XCTest
@testable import StyleConverterRuntime

final class InsideMarkerTextTests: XCTestCase {

    private static let doc = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"box","name":"box","properties":[{"type":"FontSize","data":{"px":25}}]},{"id":"ol-83","name":"ol","properties":[{"type":"PaddingLeft","data":{"original":{"v":8,"u":"EM"}}},{"type":"ListStylePosition","data":"INSIDE"}],"slot":{"parent":"box"},"meta":{"sourceTag":"ol","attrs":{"start":"10"},"lang":"en"}},{"id":"li-84","name":"li","properties":[{"type":"ListStyleType","data":"armenian"}],"slot":{"parent":"ol-83"},"text":"Ժ","meta":{"sourceTag":"li","markerText":"Ժ.","lang":"en"}}]}
    """#

    /// The row's joined text after each `from` of the document became `to`.
    private func joined(_ position: ListMarkerPosition? = .inside, listType: String? = nil,
                        listTag: String = "ol", _ changes: [(String, String)] = []) throws -> IRComponent? {
        var json = Self.doc
        for (from, to) in changes {
            XCTAssertTrue(json.contains(from), from)
            json = json.replacingOccurrences(of: from, with: to)
        }
        let root = try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components[0]
        let item = try XCTUnwrap(root.children?.first?.children?.first)
        let list = listType.map { [IRProperty(type: "ListStyleType", data: .string($0))] } ?? []
        let config = try XCTUnwrap(ListMarkerResolver.resolve(
            parentTag: listTag, parentProperties: list, childProperties: item.properties))
        return InsideMarkerText.join(position: position, type: config.type, item: item, listProperties: list)
    }

    private let marker = #""markerText":"Ժ.""#
    private let text = #""text":"Ժ""#
    private let ownType = #"{"type":"ListStyleType","data":"armenian"}"#

    func testTheMarkerIsWrittenInFrontOfTheTextAndSpent() throws {
        let item = try XCTUnwrap(try joined())
        // The bake cut the space of the suffix off.
        XCTAssertEqual(item.text, "Ժ. Ժ")
        XCTAssertNil(item.meta?.sourceTag)
        XCTAssertNil(item.meta?.markerText)
    }

    /// Wave 58 (L37) — cjk-earthly-branch/css3-counter-styles-202, row 100: `、` has no space
    /// after it, and the text wraps under the marker (IdeographBreaks breaks the run).
    /// Fails with the `、` clause back in `join`, and with `separator` always a space.
    func testAnIdeographicCommaMarkerJoinsWithoutASpace() throws {
        let row = [(marker, #""markerText":"一〇〇、""#), (text, #""text":"一〇〇""#)]
        XCTAssertEqual(try joined(row)?.text, "一〇〇、一〇〇")
        XCTAssertEqual(InsideMarkerText.separator(after: "一〇〇、"), "")
        XCTAssertEqual(InsideMarkerText.separator(after: "Ժ."), " ")
    }

    /// Wave 63: `one<br>two`, phrases, and a box that stands on the line, of an item that sticks.
    func testABreakOrABoxOnTheLineIsAPhraseToo() throws {
        func item(_ child: IRComponent, _ runs: [IRRun]) -> IRComponent {
            IRComponent(id: "li", name: "li", properties: [], selectors: nil, media: nil, children: [child], slot: nil, text: nil, pseudos: nil,
                        meta: IRMeta(sourceTag: "li", markerText: "2.", runs: runs))
        }
        func child(_ tag: String, _ display: String? = nil) -> IRComponent {
            let own = display.map { [IRProperty(type: "Display", data: .string($0))] } ?? []
            return IRComponent(id: "c", name: "c", properties: own, selectors: nil, media: nil, children: nil, slot: nil, text: nil, pseudos: nil, meta: IRMeta(sourceTag: tag))
        }
        func runs(_ item: IRComponent, sticks: Bool = true) -> [IRRun]? {
            InsideMarkerText.join(position: .inside, type: .decimal, item: item, listProperties: [], sticks: sticks)?.meta?.runs
        }
        let lines = item(child("br"), [IRRun(text: "two"), IRRun(child: "c"), IRRun(text: "lines")])
        XCTAssertEqual(runs(lines), [IRRun(text: "2. two"), IRRun(child: "c"), IRRun(text: "lines")])
        let boxed = item(child("span", "INLINE_BLOCK"), [IRRun(child: "c"), IRRun(text: " after")])
        XCTAssertEqual(runs(boxed), [IRRun(text: "2. "), IRRun(child: "c"), IRRun(text: " after")])
        XCTAssertNil(runs(boxed, sticks: false), "at rest the row draws it")
        XCTAssertNil(runs(item(child("p"), [IRRun(text: "two"), IRRun(child: "c")])), "a block is no phrase")
    }

    func testEveryOtherItemKeepsItsMarkerRow() throws {
        XCTAssertNil(try joined(.outside))
        XCTAssertNil(try joined([(marker, #""role":"ws-after""#)]))
        // arabic-indic/102: in one string the two numbers would change places.
        XCTAssertNil(try joined([(marker, #""markerText":"١.""#), (text, #""text":"١""#)]))
        // The same in persian, whose digits are not of a right-to-left class.
        XCTAssertNil(try joined([(marker, #""markerText":"۱.""#), (text, #""text":"۱""#)]))
        // `1.` of a decimal list has equal-width digits; the fallback of another style is text.
        let one = [(marker, #""markerText":"1.""#), (text, #""text":"one""#), (ownType, "")]
        XCTAssertNil(try joined(one))
        XCTAssertNil(try joined(listType: "decimal", one))
        XCTAssertEqual(try joined(listType: "armenian", one)?.text, "1. one")
    }

    /// Wave 63: a disc before phrases and a `<br>`, in an item that sticks: the first line starts behind it, the second at
    /// the edge. A button is no text, and at rest the row draws the disc.
    func testADiscBeforePhrases() throws {
        func item(_ child: IRComponent) -> IRComponent {
            IRComponent(id: "li", name: "li", properties: [], selectors: nil, media: nil, children: [child], slot: nil, text: nil, pseudos: nil,
                        meta: IRMeta(sourceTag: "li", markerText: "•", runs: [IRRun(text: "one"), IRRun(child: child.id), IRRun(text: "two")]))
        }
        func indent(_ item: IRComponent, sticks: Bool) -> CGFloat? {
            let plan = InsideSymbolMarker.plan(position: .inside, type: .disc, marker: "•", item: item, listProperties: [], fontSize: 16, sticks: sticks)
            XCTAssertNil(plan?.item.meta?.markerText)
            return ValueExtractors.extractPx(plan?.item.properties.last { $0.type == "TextIndent" }?.data)
        }
        let line = IRComponent(id: "b", name: "b", properties: [], selectors: nil, media: nil, children: nil, slot: nil, text: nil, pseudos: nil,
                               meta: IRMeta(sourceTag: "br"))
        let button = IRComponent(id: "b", name: "b", properties: [], selectors: nil, media: nil, children: nil, slot: nil, text: "x", pseudos: nil,
                                 meta: IRMeta(sourceTag: "button"))
        XCTAssertEqual(try XCTUnwrap(indent(item(line), sticks: true)), 22, accuracy: 4)
        XCTAssertNil(indent(item(line), sticks: false))
        XCTAssertNil(indent(item(button), sticks: true))
    }

    /// Wave 63: `<b>Mid</b> text<div>` in a centred list: marker and words are one text there, which can be centred.
    func testALineCutOutOfACentredItemIsOneText() {
        func aligned(_ word: String?, made: Bool = true) -> Bool {
            let line = IRComponent(id: "l", name: "l", properties: [], selectors: nil, media: nil, children: nil, slot: nil, text: "x", pseudos: nil, meta: IRMeta(sourceTag: "li"))
            return ListMarkerRow.isAlignedLine(made ? line.made : line, word.map { [IRProperty(type: "TextAlign", data: .string($0))] } ?? [])
        }
        XCTAssertTrue(aligned("CENTER"))
        XCTAssertTrue(aligned("RIGHT"))
        XCTAssertFalse(aligned("LEFT"))
        XCTAssertFalse(aligned(nil))
        XCTAssertFalse(aligned("CENTER", made: false))
    }

    func testAPaintedSymbolAndAStringMarkerKeepTheirRow() throws {
        func inUl(_ baked: String, _ type: String?) throws -> IRComponent? {
            try joined(listType: type, listTag: "ul",
                       [(marker, "\"markerText\":\"" + baked + "\""), (text, #""text":"inline""#), (ownType, "")])
        }
        // What InsideMarkerFirstLine writes for css-lists/change-list-style-position-001.
        XCTAssertNil(try inUl("\u{2022}", nil))
        XCTAssertNil(try inUl("\u{25A0}", "square"))
        // `list-style-type: "x"`: no space follows it.
        XCTAssertNil(try inUl("x", "\"x\""))
        // A counter's text in a `<ul>` is still text.
        XCTAssertEqual(try inUl("a.", "lower-alpha")?.text, "a. inline")
    }

    private func joined(_ changes: [(String, String)]) throws -> IRComponent? {
        try joined(.inside, listType: nil, changes)
    }
}
