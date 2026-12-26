import XCTest
@testable import StyleConverterRuntime

/// Wave 58 (L9 U3) — a sized inline-block `::before` / `::after` on its element's
/// text line. Buckets as in the per-test IR of css-cascade/scope-pseudo-element.
/// Twin: PseudoInlineBoxTest.kt, same rows.
final class PseudoInlineBoxTests: XCTestCase {

    /// The mounted host: `props` and `rest` as wire JSON.
    private func host(_ props: String, _ rest: String) throws -> IRComponent {
        let host = #"{"id":"host","name":"host","properties":[\#(props)],\#(rest)}"#
        let json = #"{"id":"root","name":"root","properties":[],"children":[\#(host)]}"#
        let root = try JSONDecoder().decode(IRComponent.self, from: Data(json.utf8))
        return try XCTUnwrap(PositionedPseudo.mounted(root).children?.first)
    }

    private func data(_ c: IRComponent, _ type: String) -> IRValue? {
        c.properties.last { $0.type == type }?.data
    }

    // css-cascade/scope-pseudo-element, the first and the second box.
    private func boxed(_ role: String, _ letter: String, _ text: String, width: String = #""width":"20px","#) -> String {
        ##""text":"\##(text)","pseudos":{"\##(role)":{"properties":{"content":"\"\##(letter)\"",\##(width)"height":"20px","display":"inline-block","background-color":"tomato"},"_text":"\##(letter)"}}"##
    }

    func testASizedInlineBlockStandsOnTheLineOfItsHostsWord() throws {
        let before = try host("", boxed("before", "B", " Foo"))
        XCTAssertEqual(data(before, "Display")?.stringValue, "FLEX")
        XCTAssertEqual(data(before, "AlignItems")?.stringValue, "FLEX_START")
        XCTAssertEqual(before.children?.map(\.text), ["B", "\u{A0}Foo"])
        // `tomato`: a named colour outside the sixteen basic ones.
        XCTAssertNotNil(before.children.flatMap { data($0[0], "BackgroundColor") })
        let after = try host("", boxed("after", "A", "Foo "))
        XCTAssertEqual(after.children?.map(\.text), ["Foo\u{A0}", "A"])
        XCTAssertNil(after.text)
    }

    /// Wave 58 (L47): the word becomes a box of its own and stays bold.
    func testABoldWordStaysBoldBesideTheBox() throws {
        let meta = #","meta":{"textStyles":[{"start":0,"end":3,"fontWeight":"bolder"}]}"#
        let after = try host("", boxed("after", "A", "Foo ") + meta)
        XCTAssertEqual(after.children?.first?.meta?.textStyles, [IRTextStyle(start: 0, end: 3, bolder: true)])
    }

    func testALineTheRowCannotReproduceKeepsItsText() throws {
        // Two words break inside the text; a flex item cannot follow.
        XCTAssertNil(try host("", boxed("before", "B", "Foo bar")).children)
        XCTAssertNil(try host(#"{"type":"TextAlign","data":"CENTER"}"#, boxed("before", "B", "Foo")).children)
        XCTAssertNil(try host("", boxed("before", "B", "Foo", width: "")).children)
        // An empty box stands on its bottom edge, not on its top.
        XCTAssertNil(try host("", boxed("before", "", "Foo")).children)
    }
}
