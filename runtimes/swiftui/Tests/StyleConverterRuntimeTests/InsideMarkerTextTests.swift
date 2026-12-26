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
