import XCTest
@testable import StyleConverterRuntime

/// Wave 58 L2 U5 — generated text beside other content stands inside its element
/// (CSS 2.1 §12.1, css-display-3 §2.5). Twin: ContentsPseudoTextTest.kt.
///
/// SEEN FAILING with `mounted` returning its argument: all of them.
final class ContentsPseudoTextTests: XCTestCase {

    /// What the renderer lays out in the `n`th fieldset of the page below.
    private func fieldset(_ n: Int) throws -> IRComponent {
        let document = try JSONDecoder().decode(IRDocument.self, from: Data(Self.fieldsets.utf8))
        let flow = FixedHoist.split(roots: document.components).flow
        return ContentsUnboxing.resolve(try XCTUnwrap(flow.first { $0.name == "fs__\(n)" }))
    }

    func testAnAfterTextStandsBelowTheBlockChildOfAContentsElement() throws {
        let kids = try XCTUnwrap(fieldset(2).children)
        // Neither the element nor its bucket is left to be drawn.
        XCTAssertEqual(kids.map(\.id), ["fs__2__0__0-127", "fs__2__0-126::after"])
        XCTAssertEqual(kids.last?.text, "::after")
    }

    func testTwoAfterTextsShareOneLineAndTheLegendHasNoBox() throws {
        let box = try fieldset(9)
        XCTAssertEqual(box.children?.map(\.text), ["legend::after"])
        XCTAssertNil(box.pseudos)
        XCTAssertEqual(box.children?.first?.properties.count, 0)
    }

    /// The legend with a box keeps its bucket for the renderer's text fold.
    func testALegendWithABoxIsLeftToTheTextFold() throws {
        let kids = try XCTUnwrap(fieldset(10).children)
        XCTAssertEqual(kids.map { PseudoTextFold.resolve($0).text }, ["static legend", "legend"])
        XCTAssertNotNil(kids.first?.pseudos)
        XCTAssertNil(kids.last?.pseudos)
    }

    func testEveryOtherHostKeepsItsBucket() throws {
        func host(_ properties: String, _ bucket: String, more: String = "") throws -> IRComponent {
            let json = #"{"id":"h","name":"h","properties":[\#(properties)],"text":"One"\#(more),"pseudos":{\#(bucket)}}"#
            return ContentsPseudoText.mounted(try JSONDecoder().decode(IRComponent.self, from: Data(json.utf8)))
        }
        let before = ##""before":{"properties":{"content":"\"1 \""},"_text":"1 "}"##
        let contents = #"{"type":"Display","data":"CONTENTS"}"#
        // counter-list-item-slot-order: text only, no box to leave.
        XCTAssertNotNil(try host("", before).pseudos)
        // display-contents-dynamic-before-after-first-letter-001: a colour of its own.
        let styled = before.replacingOccurrences(of: #""content""#, with: #""color":"green","content""#)
        XCTAssertEqual(try host(contents, styled).text, "One")
        XCTAssertEqual(try host(contents + #",{"type":"Position","data":"RELATIVE"}"#, before).text, "One")
        XCTAssertEqual(try host(contents, before, more: #","meta":{"runs":[{"text":"One"}]}"#).text, "One")
        XCTAssertEqual(try host(contents, before).text, "1 One")
    }

    /// wave57-final css-display/display-contents-fieldset-002, fieldsets 3, 10 and 11; only the
    /// properties read here, names shortened.
    private static let fieldsets = ##"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"fs__2-125","name":"fs__2","properties":[{"type":"BorderTopStyle","data":"GROOVE"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"fs__2__0-126","name":"fs__2__0","properties":[{"type":"Display","data":"CONTENTS"}],"slot":{"parent":"fs__2-125"},"pseudos":{"after":{"properties":{"content":"\"::after\""},"_text":"::after"}}},{"id":"fs__2__0__0-127","name":"fs__2__0__0","properties":[{"type":"Display","data":"BLOCK"}],"slot":{"parent":"fs__2__0-126"},"meta":{"sourceTag":"span"}},{"id":"fs__9-147","name":"fs__9","properties":[{"type":"BorderTopStyle","data":"GROOVE"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"},"pseudos":{"after":{"properties":{"content":"\"::after\""},"_text":"::after"}}},{"id":"fs__9__0-148","name":"fs__9__0","properties":[{"type":"Display","data":"CONTENTS"},{"type":"BorderTopStyle","data":"SOLID"}],"slot":{"parent":"fs__9-147"},"meta":{"sourceTag":"legend"},"pseudos":{"after":{"properties":{"content":"\"legend\""},"_text":"legend"}}},{"id":"fs__10-149","name":"fs__10","properties":[{"type":"BorderTopStyle","data":"GROOVE"},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"fieldset","role":"ws-after"}},{"id":"fs__10__0-150","name":"fs__10__0","properties":[{"type":"Display","data":"BLOCK"},{"type":"BorderTopStyle","data":"SOLID"}],"slot":{"parent":"fs__10-149"},"meta":{"sourceTag":"legend"},"pseudos":{"after":{"properties":{"content":"\"legend\""},"_text":"legend"},"before":{"properties":{"content":"\"static \""},"_text":"static "}}},{"id":"fs__10__1-151","name":"fs__10__1","properties":[{"type":"Display","data":"CONTENTS"},{"type":"BorderTopStyle","data":"SOLID"}],"slot":{"parent":"fs__10-149"},"meta":{"sourceTag":"legend"},"pseudos":{"after":{"properties":{"content":"\"legend\""},"_text":"legend"}}}]}"##
}
