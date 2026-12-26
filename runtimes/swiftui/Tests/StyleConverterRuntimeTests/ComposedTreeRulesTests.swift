//
//  ComposedTreeRulesTests.swift
//  Wave 58 (lane L30, U2) — the three rules of ComposedTreeRules on the pages
//  that need them: css-display/display-contents-oof-001, -flex-001 and -tr-001
//  of the wave57-final run, verbatim.
//
//  MUST FAIL without the fix: with `applied` returning its input every test
//  but the last fails. Same cases as Compose ComposedTreeRulesTest.
//

import XCTest
@testable import StyleConverterRuntime

final class ComposedTreeRulesTests: XCTestCase {

    private func root(_ json: String) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components[1]
    }

    private func display(_ c: IRComponent) -> String? {
        ValueExtractors.extractKeyword(c.properties.last(where: { $0.type == "Display" })?.data)
    }

    func testAContentsElementHasNoBoxToPosition() throws {
        XCTAssertEqual(try root(Self.oof).properties.map(\.type), ["Display", "BackgroundColor"])
    }

    func testAnInlineFlexItemWithChildrenIsABlock() throws {
        let wrapper = try XCTUnwrap(root(Self.flex).children?[1])
        XCTAssertEqual(display(wrapper), "CONTENTS")
        XCTAssertEqual(display(try XCTUnwrap(wrapper.children?.first)), "BLOCK")
    }

    /// Wave 58 (L47) — SEEN FAILING without the `variables` clause of `opened`.
    func testAnInlineBoxWithCustomPropertiesStaysAroundItsInlineBlocks() {
        func box(_ id: String, _ display: String?, _ kids: [IRComponent]?, _ variables: [String: String]? = nil) -> IRComponent {
            let own = display.map { [IRProperty(type: "Display", data: .string($0))] } ?? []
            return IRComponent(id: id, name: id, properties: own, selectors: nil, media: nil, children: kids, slot: nil,
                               text: nil, pseudos: nil, meta: nil, variables: variables)
        }
        let chips = ["a", "b"].map { box($0, "INLINE_BLOCK", nil) }
        func ids(_ variables: [String: String]?) -> [String]? {
            ComposedTreeRules.applied(box("p", nil, [box("span", "INLINE", chips, variables)])).children?.map(\.id)
        }
        XCTAssertEqual(ids(["--accent": "#c00"]), ["span"])
        XCTAssertEqual(ids(nil), ["a", "b"])
    }

    func testCellsOfContentsRowsShareOneRow() throws {
        let children = try XCTUnwrap(root(Self.rows).children)
        XCTAssertEqual(children.count, 1)
        XCTAssertEqual(display(children[0]), "TABLE_ROW")
        XCTAssertEqual((children[0].children ?? []).map(\.text), ["PA", "SS"])
    }

    func testTheInlineBlocksOfBareInlineBoxesStandOnOneLine() throws {
        let span = try XCTUnwrap(root(Self.allInherit).children)[1]
        XCTAssertEqual((span.children ?? []).map(display), ["INLINE_BLOCK", "INLINE_BLOCK"])
    }

    func testOtherTreesStayAsTheyAre() {
        func box(_ id: String, _ display: String?, _ kids: [IRComponent] = [], tag: String? = nil) -> IRComponent {
            let p = display.map { [IRProperty(type: "Display", data: .string($0))] } ?? []
            return IRComponent(id: id, name: id, properties: p, selectors: nil, media: nil,
                               children: kids.isEmpty ? nil : kids, slot: nil, text: nil, pseudos: nil,
                               meta: tag.map { IRMeta(sourceTag: $0, role: nil) })
        }
        func shape(_ c: IRComponent) -> String {
            c.id + (display(c) ?? "") + "(" + (c.children ?? []).map(shape).joined(separator: ",") + ")"
        }
        // An inline leaf item, an inline child of a block, a table with real rows, a single cell.
        let cells = [box("x", nil, tag: "td"), box("y", nil, tag: "td")]
        let percent: IRValue = .object(["type": .string("percentage"), "value": .double(100)])
        let tall = box("y", nil, tag: "td").withProperties([IRProperty(type: "Height", data: percent)])
        let trees = [box("a", "FLEX", [box("b", "INLINE")]),
                     box("a", "BLOCK", [box("b", "INLINE", [box("c", nil)])]),
                     box("t", nil, [box("r", nil, cells, tag: "tr")], tag: "table"),
                     box("t", nil, [box("x", nil, tag: "td")], tag: "table"),
                     // percentage-sizing-of-table-cell-children-006: a cell with a percentage height.
                     box("t", nil, [box("x", nil, tag: "td"), tall], tag: "table")]
        for tree in trees { XCTAssertEqual(shape(ComposedTreeRules.applied(tree)), shape(tree)) }
    }

    /// wave57-final per-test IR, verbatim.
    private static let oof = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-display__display-contents-oof-001__0-211","name":"wpt__css-display__display-contents-oof-001__0","properties":[],"text":"You should see the word PASS and no red below.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-display__display-contents-oof-001__1-212","name":"wpt__css-display__display-contents-oof-001__1","properties":[{"type":"Display","data":"CONTENTS"},{"type":"Position","data":"ABSOLUTE"},{"type":"Right","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"text":"PASS"}]}
    """#
    /// css-cascade/all-prop-002 with the display that `all: inherit` gives.
    private static let allInherit = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-cascade__all-prop-002__0-001","name":"wpt__css-cascade__all-prop-002__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-cascade__all-prop-002__1-002","name":"wpt__css-cascade__all-prop-002__1","properties":[{"type":"Position","data":"RELATIVE"}]},{"id":"all-prop-002__1__0-003","name":"all-prop-002__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-cascade__all-prop-002__1-002"},"meta":{"role":"ws-after"}},{"id":"all-prop-002__1__1-004","name":"all-prop-002__1__1","properties":[],"slot":{"parent":"wpt__css-cascade__all-prop-002__1-002"},"meta":{"sourceTag":"span"}},{"id":"all-prop-002__1__1__0-005","name":"all-prop-002__1__1__0","properties":[{"type":"All","data":"INHERIT"},{"type":"Display","data":"INLINE"}],"slot":{"parent":"all-prop-002__1__1-004"}},{"id":"all-prop-002__1__1__0__0-006","name":"all-prop-002__1__1__0__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"all-prop-002__1__1__0-005"}},{"id":"all-prop-002__1__1__1-007","name":"all-prop-002__1__1__1","properties":[{"type":"All","data":"INHERIT"},{"type":"Display","data":"INLINE"}],"slot":{"parent":"all-prop-002__1__1-004"}},{"id":"all-prop-002__1__1__1__0-008","name":"all-prop-002__1__1__1__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"all-prop-002__1__1__1-007"}}]}
    """#
    private static let flex = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-display__display-contents-flex-001__0-192","name":"wpt__css-display__display-contents-flex-001__0","properties":[],"text":"Test passes if you see the word \"PASS\", with a \"0\" under the first \"S\", and no red","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-display__display-contents-flex-001__1-193","name":"wpt__css-display__display-contents-flex-001__1","properties":[{"type":"Display","data":"FLEX"}],"text":"P","meta":{"runs":[{"text":"P "},{"child":"display-contents-flex-001__1__0"},{"text":" "},{"child":"display-contents-flex-001__1__1"},{"text":" "},{"child":"display-contents-flex-001__1__2"}]}},{"id":"display-contents-flex-001__1__0-194","name":"display-contents-flex-001__1__0","properties":[{"type":"Display","data":"CONTENTS"},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css-display__display-contents-flex-001__1-193"},"meta":{"role":"ws-after"}},{"id":"display-contents-flex-001__1__0__0-195","name":"display-contents-flex-001__1__0__0","properties":[],"slot":{"parent":"display-contents-flex-001__1__0-194"},"text":"A"},{"id":"display-contents-flex-001__1__1-196","name":"display-contents-flex-001__1__1","properties":[{"type":"Display","data":"CONTENTS"},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css-display__display-contents-flex-001__1-193"},"meta":{"role":"ws-after"}},{"id":"display-contents-flex-001__1__1__0-197","name":"display-contents-flex-001__1__1__0","properties":[{"type":"Display","data":"INLINE"}],"slot":{"parent":"display-contents-flex-001__1__1-196"},"text":"S","meta":{"runs":[{"text":"S"},{"child":"display-contents-flex-001__1__1__0__0"}]}},{"id":"display-contents-flex-001__1__1__0__0-198","name":"display-contents-flex-001__1__1__0__0","properties":[],"slot":{"parent":"display-contents-flex-001__1__1__0-197"},"text":"0"},{"id":"display-contents-flex-001__1__2-199","name":"display-contents-flex-001__1__2","properties":[{"type":"Display","data":"CONTENTS"},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css-display__display-contents-flex-001__1-193"},"text":"S"}]}
    """#
    private static let rows = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-display__display-contents-tr-001__0-245","name":"wpt__css-display__display-contents-tr-001__0","properties":[],"text":"You should see the word PASS below.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-display__display-contents-tr-001__1-246","name":"wpt__css-display__display-contents-tr-001__1","properties":[{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},{"id":"display-contents-tr-001__1__0-247","name":"display-contents-tr-001__1__0","properties":[{"type":"Display","data":"CONTENTS"}],"slot":{"parent":"wpt__css-display__display-contents-tr-001__1-246"},"meta":{"sourceTag":"tr","role":"ws-after"}},{"id":"display-contents-tr-001__1__0__0-248","name":"display-contents-tr-001__1__0__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"display-contents-tr-001__1__0-247"},"text":"PA","meta":{"sourceTag":"td"}},{"id":"display-contents-tr-001__1__1-249","name":"display-contents-tr-001__1__1","properties":[{"type":"Display","data":"CONTENTS"}],"slot":{"parent":"wpt__css-display__display-contents-tr-001__1-246"},"meta":{"sourceTag":"tr"}},{"id":"display-contents-tr-001__1__1__0-250","name":"display-contents-tr-001__1__1__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"display-contents-tr-001__1__1-249"},"text":"SS","meta":{"sourceTag":"td"}}]}
    """#
}
