//
//  GridTextItemTests.swift
//  Wave 64 — the text of a flex box that moves it along its line is an item. Twin: GridTextItemTest.kt.
//

import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

final class GridTextItemTests: XCTestCase {

    private func box(_ look: [(String, String)]) throws -> IRComponent {
        let all = look.contains { $0.0 == "Display" } ? look : [("Display", "FLEX")] + look
        let properties = all.map { #"{"type":"\#($0.0)","data":"\#($0.1)"}"# }.joined(separator: ",")
        let json = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"a","name":"a","text":"Send","meta":{"sourceTag":"div"},"properties":["# + properties + "]}]}"
        return try XCTUnwrap(try StylePageDocument.parse(Data(json.utf8)).ir.components.first)
    }

    func testATextThatIsMovedAlongItsLineBecomesAnItem() throws {
        for word in ["CENTER", "FLEX_END", "END", "RIGHT", "SPACE_AROUND", "SPACE_EVENLY"] {
            let moved = try box([("JustifyContent", word)])
            XCTAssertEqual(moved.children?.map(\.text), ["Send"], word)
            XCTAssertNil(moved.text, word)
        }
        XCTAssertEqual(try box([("FlexDirection", "ROW_REVERSE")]).children?.count, 1)
        XCTAssertEqual(try box([("FlexDirection", "COLUMN"), ("JustifyContent", "CENTER")]).children?.count, 1)
        XCTAssertEqual(try box([("FlexDirection", "COLUMN"), ("AlignItems", "CENTER")]).children?.count, 1)
        XCTAssertEqual(try box([("FlexDirection", "COLUMN_REVERSE"), ("Height", "AUTO")]).children?.count, 1)
        XCTAssertEqual(try box([("Display", "INLINE_FLEX"), ("FlexDirection", "COLUMN"), ("JustifyContent", "CENTER"), ("Height", "AUTO")]).children?.count, 1)
    }

    /// css-display-3 §2.7: a tab written as `inline-flex` is a block in the row it stands in.
    func testAnInlineFlexItemOfARowIsAFlexBox() throws {
        func tab(in parent: String, _ more: String = "") throws -> IRComponent? {
            let json = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"r","name":"r","meta":{"sourceTag":"div"},"properties":[{"type":"Display","data":"\#(parent)"}]},"#
                + #"{"id":"a","name":"a","text":"Home","meta":{"sourceTag":"a"},"slot":{"parent":"r"},"properties":[{"type":"Display","data":"INLINE_FLEX"},{"type":"JustifyContent","data":"CENTER"}\#(more)]}]}"#
            return try StylePageDocument.parse(Data(json.utf8)).ir.components.first?.children?.first
        }
        for parent in ["FLEX", "GRID"] { XCTAssertEqual(try tab(in: parent)?.children?.map(\.text), ["Home"], parent) }
        XCTAssertEqual(try tab(in: "BLOCK")?.text, "Home")
        XCTAssertEqual(try tab(in: "FLEX", #",{"type":"Position","data":"ABSOLUTE"}"#)?.text, "Home")
    }

    /// css-sizing-3 §5.2.1: shares of a width that comes from them. In a row the item is as wide as its content.
    func testAnInlineFlexItemWithSharesStaysMeasuredByItsContentInARow() throws {
        func display(_ flow: String) throws -> String? {
            let json = #"{"id":"r","name":"r","properties":[{"type":"Display","data":"FLEX"},{"type":"FlexDirection","data":"\#(flow)"}],"children":["#
                + #"{"id":"a","name":"a","slot":{"parent":"r"},"properties":[{"type":"Display","data":"INLINE_FLEX"}],"children":["#
                + #"{"id":"b","name":"b","text":"Alpha","slot":{"parent":"a"},"properties":[{"type":"Width","data":{"type":"percentage","value":50}}]}]}]}"#
            return GridTextItem.applied(try JSONDecoder().decode(IRComponent.self, from: Data(json.utf8))).children?.first.flatMap(MarginCollapse.rawDisplayKeyword)
        }
        XCTAssertEqual(try display("ROW"), "INLINE_FLEX")
        XCTAssertEqual(try display("COLUMN"), "FLEX")
    }

    func testEveryOtherTextStaysTheLabelOfItsBox() throws {
        let looks: [[(String, String)]] = [
            [], [("JustifyContent", "FLEX_START")], [("JustifyContent", "SPACE_BETWEEN")], [("AlignItems", "CENTER")],
            [("FlexDirection", "ROW_REVERSE"), ("JustifyContent", "FLEX_END")], [("FlexDirection", "ROW_REVERSE"), ("JustifyContent", "START")],
            [("FlexDirection", "COLUMN_REVERSE"), ("JustifyContent", "FLEX_END")],
            [("Display", "BLOCK"), ("JustifyContent", "CENTER")],
            [("WritingMode", "VERTICAL_RL"), ("JustifyContent", "CENTER")],
            [("Display", "INLINE_FLEX"), ("JustifyContent", "CENTER")]
        ]
        for look in looks { XCTAssertEqual(try box(look).text, "Send", "\(look)") }
    }
}
