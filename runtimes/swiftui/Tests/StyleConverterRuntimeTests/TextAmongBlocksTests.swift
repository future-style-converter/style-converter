//
//  TextAmongBlocksTests.swift
//  Wave 57, lane L9 (U7) - a container with its own text and block children.
//  Real wire (wave57-open per-test IR): css-lists/counter-list-item, its third
//  root with the first item of each list, otherwise verbatim. Twin: compose
//  TextAmongBlocksTest.kt, same inputs, same numbers.
//

import XCTest
@testable import StyleConverterRuntime

final class TextAmongBlocksTests: XCTestCase {

    /// "Unordered lists", `<ul>`, a space, `<ul>`, in a 200px float.
    private let lists = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-lists__counter-list-item__3-157","name":"wpt__css-lists__counter-list-item__3","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":200}}],"text":"Unordered lists","meta":{"runs":[{"text":"Unordered lists "},{"child":"counter-list-item__3__0"},{"text":" "},{"child":"counter-list-item__3__1"}]}},{"id":"counter-list-item__3__0-158","name":"counter-list-item__3__0","properties":[],"slot":{"parent":"wpt__css-lists__counter-list-item__3-157"},"meta":{"sourceTag":"ul","role":"ws-after"}},{"id":"counter-list-item__3__0__0-159","name":"counter-list-item__3__0__0","properties":[],"slot":{"parent":"counter-list-item__3__0-158"},"text":"a","pseudos":{"before":{"properties":{"content":"\"1\" \" \""},"_text":"1 ","_lossy":true,"_lossyReasons":["generated-content-baked"]},"after":{"properties":{"content":"\" \" \"1\""},"_text":" 1","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"counter-list-item__3__1-162","name":"counter-list-item__3__1","properties":[],"slot":{"parent":"wpt__css-lists__counter-list-item__3-157"},"meta":{"sourceTag":"ul"}},{"id":"counter-list-item__3__1__0-163","name":"counter-list-item__3__1__0","properties":[],"slot":{"parent":"counter-list-item__3__1-162"},"text":"a","pseudos":{"before":{"properties":{"content":"\"1\" \" \""},"_text":"1 ","_lossy":true,"_lossyReasons":["generated-content-baked"]},"after":{"properties":{"content":"\" \" \"1\""},"_text":" 1","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}}]}
        """#

    /// css-text-decor/text-decoration-propagation-04, verbatim.
    private let words = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text-decor__text-decoration-propagation-04__0-219","name":"wpt__css-text-decor__text-decoration-propagation-04__0","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["UNDERLINE"]}],"text":"lorem dolor consectetur","meta":{"runs":[{"text":"lorem "},{"child":"text-decoration-propagation-04__0__0"},{"text":" dolor "},{"child":"text-decoration-propagation-04__0__1"},{"text":" consectetur"}]}},{"id":"text-decoration-propagation-04__0__0-220","name":"text-decoration-propagation-04__0__0","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["OVERLINE"]}],"slot":{"parent":"wpt__css-text-decor__text-decoration-propagation-04__0-219"},"text":"ipsum","meta":{"role":"ws-after"}},{"id":"text-decoration-propagation-04__0__1-221","name":"text-decoration-propagation-04__0__1","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["OVERLINE"]}],"slot":{"parent":"wpt__css-text-decor__text-decoration-propagation-04__0-219"},"text":"sit amet","meta":{"runs":[{"text":"sit "},{"child":"text-decoration-propagation-04__0__1__0"},{"text":" amet"}]}},{"id":"text-decoration-propagation-04__0__1__0-222","name":"text-decoration-propagation-04__0__1__0","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["LINE_THROUGH"]}],"slot":{"parent":"text-decoration-propagation-04__0__1-221"}},{"id":"wpt__css-text-decor__text-decoration-propagation-04__1-223","name":"wpt__css-text-decor__text-decoration-propagation-04__1","properties":[],"text":"adipiscing"}]}
        """#

    private func root(_ json: String) throws -> IRComponent {
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8))
        return try XCTUnwrap(doc.components.first)
    }

    /// What the renderer walks: the ordered runs without the block gaps.
    private func runs(_ c: IRComponent) throws -> InlineRunPlan.Plan {
        let children = c.children ?? []
        let plan = try XCTUnwrap(InlineRunPlan.resolve(c.meta?.runs, children: children))
        return TextAmongBlocks.withoutBlockGaps(plan, children: children, properties: c.properties)
    }

    /// The plan the renderer asks for.
    private func plan(_ c: IRComponent, wpt: Bool = true) -> MarginCollapse.Plan? {
        MarginCollapse.containerPlan(component: c, style: StyleBuilder.build(from: c.properties),
                                     uaBlockMargins: wpt)
    }

    func testTheSpaceBetweenTwoListsMakesNoLine() throws {
        let kept = try runs(root(lists))
        XCTAssertEqual(kept.before, [0: ["Unordered lists "]])
        XCTAssertEqual(kept.trailing, [])
        // Kept spaces make a line, and a no-break space is a character.
        let pre = lists.replacingOccurrences(
            of: #"{"type":"Float""#, with: #"{"type":"WhiteSpace","data":"PRE"},{"type":"Float""#)
        XCTAssertEqual(try runs(root(pre)).before.count, 2)
        let nbsp = lists.replacingOccurrences(of: #"{"text":" "}"#, with: #"{"text":"\u00a0"}"#)
        XCTAssertEqual(try runs(root(nbsp)).before.count, 2)
    }

    func testListsBelowALineOfTextHaveTheirBrowserMargins() throws {
        let p = try XCTUnwrap(plan(root(lists)))
        // 16 under the text, one 16 between the lists, 16 inside the float.
        XCTAssertEqual(p.overrides, [.init(top: 16, bottom: 0), .init(top: 16, bottom: 16)])
        XCTAssertEqual(p.hoistTop, 0)
        XCTAssertEqual(p.hoistBottom, 0)
        // Outside WPT capture a container with text has no plan, as before.
        XCTAssertNil(plan(try root(lists), wpt: false))
    }

    func testTextBetweenTwoListsKeepsTheirMarginsApart() throws {
        let mid = try root(lists.replacingOccurrences(of: #"{"text":" "}"#, with: #"{"text":" and "}"#))
        XCTAssertEqual(TextAmongBlocks.breaks(mid), [0, 1])
        let p = try XCTUnwrap(plan(mid))
        XCTAssertEqual(p.overrides, [.init(top: 16, bottom: 16), .init(top: 16, bottom: 16)])
    }

    func testASentenceWithBlocksInItIsUnchanged() throws {
        // Text on both ends and between: nothing collapses, nothing is dropped.
        let c = try root(words)
        XCTAssertEqual(TextAmongBlocks.breaks(c), [0, 1, 2])
        let kept = try runs(c)
        XCTAssertEqual(kept.before.count, 2)
        XCTAssertEqual(kept.trailing.count, 1)
        // Its em margins are known since wave 60, and every one of them stays.
        XCTAssertEqual(plan(c)?.overrides, [.init(top: 16, bottom: 16), .init(top: 16, bottom: 16)])
    }

    /// css-lists/counter-reset-reversed-nested: `ol > [li, li > "Two" + ol, li]`,
    /// `li { display: block }`.
    private let nested = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-lists__counter-reset-reversed-nested__0-227","name":"wpt__css-lists__counter-reset-reversed-nested__0","properties":[{"type":"CounterReset","data":[{"name":"reversed(foo)"}]}],"meta":{"sourceTag":"ol"}},{"id":"counter-reset-reversed-nested__0__0-228","name":"counter-reset-reversed-nested__0__0","properties":[{"type":"Display","data":"BLOCK"}],"slot":{"parent":"wpt__css-lists__counter-reset-reversed-nested__0-227"},"text":"Three","pseudos":{"before":{"properties":{"counter-increment":"foo -1","content":"\"3\" \". \""},"_text":"3. ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"counter-reset-reversed-nested__0__1-229","name":"counter-reset-reversed-nested__0__1","properties":[{"type":"Display","data":"BLOCK"}],"slot":{"parent":"wpt__css-lists__counter-reset-reversed-nested__0-227"},"text":"Two","pseudos":{"before":{"properties":{"counter-increment":"foo -1","content":"\"2\" \". \""},"_text":"2. ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after","runs":[{"text":"Two "},{"child":"counter-reset-reversed-nested__0__1__0"}]}},{"id":"counter-reset-reversed-nested__0__1__0-230","name":"counter-reset-reversed-nested__0__1__0","properties":[{"type":"CounterReset","data":[{"name":"reversed(foo)"}]}],"slot":{"parent":"counter-reset-reversed-nested__0__1-229"},"meta":{"sourceTag":"ol"}},{"id":"counter-reset-reversed-nested__0__1__0__0-231","name":"counter-reset-reversed-nested__0__1__0__0","properties":[{"type":"Display","data":"BLOCK"}],"slot":{"parent":"counter-reset-reversed-nested__0__1__0-230"},"text":"Eleven","pseudos":{"before":{"properties":{"counter-increment":"foo -1","content":"\"11\" \". \""},"_text":"11. ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"counter-reset-reversed-nested__0__1__0__1-232","name":"counter-reset-reversed-nested__0__1__0__1","properties":[{"type":"Display","data":"BLOCK"},{"type":"CounterSet","data":[{"name":"foo","value":10}]}],"slot":{"parent":"counter-reset-reversed-nested__0__1__0-230"},"text":"Nine","pseudos":{"before":{"properties":{"counter-increment":"foo -1","content":"\"9\" \". \""},"_text":"9. ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"counter-reset-reversed-nested__0__1__0__2-233","name":"counter-reset-reversed-nested__0__1__0__2","properties":[{"type":"Display","data":"BLOCK"}],"slot":{"parent":"counter-reset-reversed-nested__0__1__0-230"},"text":"Eight","pseudos":{"before":{"properties":{"counter-increment":"foo -1","content":"\"8\" \". \""},"_text":"8. ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li"}},{"id":"counter-reset-reversed-nested__0__2-234","name":"counter-reset-reversed-nested__0__2","properties":[{"type":"Display","data":"BLOCK"}],"slot":{"parent":"wpt__css-lists__counter-reset-reversed-nested__0-227"},"text":"One","pseudos":{"before":{"properties":{"counter-increment":"foo -1","content":"\"1\" \". \""},"_text":"1. ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li"}}]}
        """#

    func testAMarginEscapesFromAContainerWithTextOnlyOnTheSideWithoutText() throws {
        /// Does the item with the inner list stop the plan, at either edge?
        func bails(_ json: String) throws -> Bool {
            let list = try root(json)
            let item = try XCTUnwrap(list.children?[1])
            let within = UABlockEdgeContext().inside(list)
            return [true, false].contains {
                NestedHoistChain.needsBail(item, edgeIsTop: $0, wpt: true, within: within)
            }
        }
        // The inner list has a margin of `side`; its item's text stands before or after it.
        func doc(_ side: String, textFirst: Bool) -> String {
            let inner = #"{"type":"CounterReset","data":[{"name":"reversed(foo)"}]}],"slot":"#
            let margin = #"{"type":""# + side + #"","data":{"px":10}},"#
            let runs = #"{"text":"Two "},{"child":"counter-reset-reversed-nested__0__1__0"}"#
            let swapped = #"{"child":"counter-reset-reversed-nested__0__1__0"},{"text":"Two "}"#
            XCTAssertTrue(nested.contains(inner) && nested.contains(runs))
            return nested.replacingOccurrences(of: inner, with: margin + inner)
                .replacingOccurrences(of: runs, with: textFirst ? runs : swapped)
        }
        // As written, no margin at all: a list in a list has none.
        XCTAssertFalse(try bails(nested))
        // Past the text the margin leaves the item, which the pairwise fold cannot express.
        XCTAssertTrue(try bails(doc("MarginBottom", textFirst: true)))
        // Not at the top: the item's `::before` ("2. ") is a line above the inner list (PseudoChild, wave 60).
        XCTAssertFalse(try bails(doc("MarginTop", textFirst: false)))
        // Against the text it stays inside: a line box is in the way (CSS 2.1 8.3.1).
        XCTAssertFalse(try bails(doc("MarginTop", textFirst: true)))
        XCTAssertFalse(try bails(doc("MarginBottom", textFirst: false)))
    }

    func testAnInlineChildLeavesTheContainerWithoutAPlan() throws {
        // A `<span>` shares the line with the text: not the picture modelled here.
        let inline = lists.replacingOccurrences(of: #""sourceTag":"ul""#, with: #""sourceTag":"span""#)
        XCTAssertNil(TextAmongBlocks.breaks(try root(inline)))
    }
}
