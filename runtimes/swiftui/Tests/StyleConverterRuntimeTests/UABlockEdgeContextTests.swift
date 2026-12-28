//
//  UABlockEdgeContextTests.swift
//  Wave 57, lane L9 - the collapse plan's view of a box's ancestors
//  (UABlockEdgeContext). Every document is wave57-open per-test IR, verbatim.
//  Twin: compose UaBlockEdgeContextTest.kt, same inputs, same numbers.
//

import XCTest
@testable import StyleConverterRuntime

final class UABlockEdgeContextTests: XCTestCase {

    /// The document's page roots, decoded as the capture host does.
    private func roots(_ json: String) throws -> [IRComponent] {
        try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components
    }

    /// The plan the renderer asks for in WPT capture.
    private func plan(_ c: IRComponent,
                      above: UABlockEdgeContext = UABlockEdgeContext()) -> MarginCollapse.Plan? {
        MarginCollapse.containerPlan(component: c, style: StyleBuilder.build(from: c.properties),
                                     uaBlockMargins: true, above: above)
    }

    // MARK: - U2: the em of a UA margin is the element's own font size

    /// css2/cascade/inherit-computed-002: `<p>` of 2em text in a bordered div.
    private let computed002 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css2__cascade__inherit-computed-002__0-114","name":"wpt__CSS2__cascade__inherit-computed-002__0","properties":[{"type":"BorderTopWidth","data":{"px":16,"original":{"original":{"v":1,"u":"EM"}}}},{"type":"BorderRightWidth","data":{"px":16,"original":{"original":{"v":1,"u":"EM"}}}},{"type":"BorderBottomWidth","data":{"px":16,"original":{"original":{"v":1,"u":"EM"}}}},{"type":"BorderLeftWidth","data":{"px":16,"original":{"original":{"v":1,"u":"EM"}}}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"PaddingTop","data":{"original":{"v":0.5,"u":"EM"}}},{"type":"PaddingRight","data":{"original":{"v":0.5,"u":"EM"}}},{"type":"PaddingBottom","data":{"original":{"v":0.5,"u":"EM"}}},{"type":"PaddingLeft","data":{"original":{"v":0.5,"u":"EM"}}}]},{"id":"cascade__inherit-computed-002__0__0-115","name":"cascade__inherit-computed-002__0__0","properties":[{"type":"FontSize","data":{"original":{"type":"length","original":{"v":2,"u":"EM"}}}},{"type":"BorderTopWidth","data":{"px":16,"original":"inherit"}},{"type":"BorderRightWidth","data":{"px":16,"original":"inherit"}},{"type":"BorderBottomWidth","data":{"px":16,"original":"inherit"}},{"type":"BorderLeftWidth","data":{"px":16,"original":"inherit"}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"}],"slot":{"parent":"wpt__css2__cascade__inherit-computed-002__0-114"},"text":"All borders are the same thickness.","meta":{"sourceTag":"p"}}]}
        """#

    func testATwoEmParagraphHas32PxBrowserMargins() throws {
        let p = try XCTUnwrap(plan(XCTUnwrap(roots(computed002).first)))
        // Border and padding close both edges, so both margins stay inside.
        XCTAssertEqual(p.overrides.first?.top, 32)
        XCTAssertEqual(p.overrides.first?.bottom, 32)
        XCTAssertEqual(p.hoistTop, 0)
    }

    func testTheSizeAParagraphInheritsCountsAsWell() throws {
        // The same element under an ancestor of 20px text: 2em is then 40px.
        let p = try XCTUnwrap(plan(XCTUnwrap(roots(computed002).first),
                                   above: UABlockEdgeContext(fontSizePx: 20)))
        XCTAssertEqual(p.overrides.first?.top, 40)
        XCTAssertEqual(p.overrides.first?.bottom, 40)
    }

    // MARK: - U5: nested lists, and lines made of a marker or generated text

    /// access-from-shadow-dom: `div > ol > li x 3`, items with a marker only.
    private let markersOnly = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-counter-styles__counter-style-at-rule__access-from-shadow-dom__0-520","name":"wpt__css-counter-styles__counter-style-at-rule__access-from-shadow-dom__0","properties":[]},{"id":"counter-style-at-rule__access-from-shadow-dom__0__0-521","name":"counter-style-at-rule__access-from-shadow-dom__0__0","properties":[{"type":"ListStyleType","data":"foo"},{"type":"ListStylePosition","data":"INSIDE"}],"slot":{"parent":"wpt__css-counter-styles__counter-style-at-rule__access-from-shadow-dom__0-520"},"meta":{"sourceTag":"ol"}},{"id":"counter-style-at-rule__access-from-shadow-dom__0__0__0-522","name":"counter-style-at-rule__access-from-shadow-dom__0__0__0","properties":[],"slot":{"parent":"counter-style-at-rule__access-from-shadow-dom__0__0-521"},"meta":{"sourceTag":"li","role":"ws-after","markerText":"A."}},{"id":"counter-style-at-rule__access-from-shadow-dom__0__0__1-523","name":"counter-style-at-rule__access-from-shadow-dom__0__0__1","properties":[],"slot":{"parent":"counter-style-at-rule__access-from-shadow-dom__0__0-521"},"meta":{"sourceTag":"li","role":"ws-after","markerText":"B."}},{"id":"counter-style-at-rule__access-from-shadow-dom__0__0__2-524","name":"counter-style-at-rule__access-from-shadow-dom__0__0__2","properties":[],"slot":{"parent":"counter-style-at-rule__access-from-shadow-dom__0__0-521"},"meta":{"sourceTag":"li","markerText":"C."}}]}
        """#

    /// css-lists/counter-list-item-slot-order: `div > ol > [li, li, ol > li]`.
    private let listInList = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-lists__counter-list-item-slot-order__0-118","name":"wpt__css-lists__counter-list-item-slot-order__0","properties":[]},{"id":"counter-list-item-slot-order__0__0-119","name":"counter-list-item-slot-order__0__0","properties":[],"slot":{"parent":"wpt__css-lists__counter-list-item-slot-order__0-118"},"meta":{"sourceTag":"ol"}},{"id":"counter-list-item-slot-order__0__0__0-120","name":"counter-list-item-slot-order__0__0__0","properties":[],"slot":{"parent":"counter-list-item-slot-order__0__0-119"},"text":"One","pseudos":{"before":{"properties":{"content":"\"1\" \" \""},"_text":"1 ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"counter-list-item-slot-order__0__0__1-121","name":"counter-list-item-slot-order__0__0__1","properties":[],"slot":{"parent":"counter-list-item-slot-order__0__0-119"},"text":"Two","pseudos":{"before":{"properties":{"content":"\"2\" \" \""},"_text":"2 ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"counter-list-item-slot-order__0__0__2-122","name":"counter-list-item-slot-order__0__0__2","properties":[],"slot":{"parent":"counter-list-item-slot-order__0__0-119"},"meta":{"sourceTag":"ol"}},{"id":"counter-list-item-slot-order__0__0__2__0-123","name":"counter-list-item-slot-order__0__0__2__0","properties":[],"slot":{"parent":"counter-list-item-slot-order__0__0__2-122"},"text":"Two Point One","pseudos":{"before":{"properties":{"content":"\"2.1\" \" \""},"_text":"2.1 ","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li"}}]}
        """#

    /// css-lists/counter-list-item-3: `ol > [li, li, div > ol > li, li]`.
    private let listInDivInList = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-lists__counter-list-item-3__0-111","name":"wpt__css-lists__counter-list-item-3__0","properties":[],"meta":{"sourceTag":"ol"}},{"id":"counter-list-item-3__0__0-112","name":"counter-list-item-3__0__0","properties":[],"slot":{"parent":"wpt__css-lists__counter-list-item-3__0-111"},"pseudos":{"before":{"properties":{"content":"\"1\""},"_text":"1","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"counter-list-item-3__0__1-113","name":"counter-list-item-3__0__1","properties":[],"slot":{"parent":"wpt__css-lists__counter-list-item-3__0-111"},"pseudos":{"before":{"properties":{"content":"\"2\""},"_text":"2","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"counter-list-item-3__0__2-114","name":"counter-list-item-3__0__2","properties":[],"slot":{"parent":"wpt__css-lists__counter-list-item-3__0-111"},"meta":{"role":"ws-after"}},{"id":"counter-list-item-3__0__2__0-115","name":"counter-list-item-3__0__2__0","properties":[],"slot":{"parent":"counter-list-item-3__0__2-114"},"meta":{"sourceTag":"ol"}},{"id":"counter-list-item-3__0__2__0__0-116","name":"counter-list-item-3__0__2__0__0","properties":[],"slot":{"parent":"counter-list-item-3__0__2__0-115"},"pseudos":{"before":{"properties":{"content":"\"2.1\""},"_text":"2.1","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li"}},{"id":"counter-list-item-3__0__3-117","name":"counter-list-item-3__0__3","properties":[],"slot":{"parent":"wpt__css-lists__counter-list-item-3__0-111"},"pseudos":{"before":{"properties":{"content":"\"3\""},"_text":"3","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"li"}}]}
        """#

    func testAListWhoseItemsHoldOnlyTheirMarkerKeepsItsMargins() throws {
        // Before: "nested-hoist chain", no plan, the list 16px too high.
        let p = try XCTUnwrap(plan(XCTUnwrap(roots(markersOnly).first)))
        XCTAssertEqual(p.hoistTop, 16)
        XCTAssertEqual(p.hoistBottom, 16)
    }

    func testAListInsideAListHasNoBrowserMargins() throws {
        // The outer list lets its 16px out; the inner one adds nothing to it.
        let p = try XCTUnwrap(plan(XCTUnwrap(roots(listInList).first)))
        XCTAssertEqual(p.hoistTop, 16)
        XCTAssertEqual(p.hoistBottom, 16)
        // ... at any depth: here the div between the lists asks for a plan.
        let outer = try XCTUnwrap(roots(listInDivInList).first)
        let div = try XCTUnwrap(outer.children?.first { $0.meta?.sourceTag != "li" })
        XCTAssertNil(plan(div, above: UABlockEdgeContext().inside(outer)))
        // The same div on a page of its own does get the list's 16px.
        XCTAssertEqual(plan(div)?.hoistTop, 16)
    }

    /// css-lists/counter-reset-reversed-siblings-003: `div > [div > div, div]`,
    /// all text in ::before.
    private let generatedOnly = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-lists__counter-reset-reversed-siblings-003__0-264","name":"wpt__css-lists__counter-reset-reversed-siblings-003__0","properties":[{"type":"CounterReset","data":[{"name":"foo","value":10}]}]},{"id":"counter-reset-reversed-siblings-003__0__0-265","name":"counter-reset-reversed-siblings-003__0__0","properties":[{"type":"CounterReset","data":[{"name":"reversed(foo)"}]}],"slot":{"parent":"wpt__css-lists__counter-reset-reversed-siblings-003__0-264"},"meta":{"role":"ws-after"}},{"id":"counter-reset-reversed-siblings-003__0__0__0-266","name":"counter-reset-reversed-siblings-003__0__0__0","properties":[{"type":"CounterIncrement","data":[{"name":"foo","value":-1}]}],"slot":{"parent":"counter-reset-reversed-siblings-003__0__0-265"},"pseudos":{"before":{"properties":{"content":"\"4\""},"_text":"4","_lossy":true,"_lossyReasons":["generated-content-baked"]}}},{"id":"counter-reset-reversed-siblings-003__0__1-267","name":"counter-reset-reversed-siblings-003__0__1","properties":[{"type":"CounterIncrement","data":[{"name":"foo","value":-2}]}],"slot":{"parent":"wpt__css-lists__counter-reset-reversed-siblings-003__0-264"},"pseudos":{"before":{"properties":{"content":"\"2\""},"_text":"2","_lossy":true,"_lossyReasons":["generated-content-baked"]}}}]}
        """#

    func testTextOfABeforeOrAnAfterIsALine() throws {
        /// Does the first box of the page stop the collapse plan?
        func bails(_ json: String) throws -> Bool {
            let page = try XCTUnwrap(roots(json).first)
            let first = try XCTUnwrap(page.children?.first)
            return NestedHoistChain.needsBail(first, edgeIsTop: true, wpt: true,
                                              within: UABlockEdgeContext().inside(page))
        }
        // Not a list, so no marker: the generated text alone fills the first box.
        // Nothing can escape from it, so there is no margin to be afraid of.
        XCTAssertFalse(try bails(generatedOnly))
        // The same page with a `<p>` below it: its margins are kept.
        let id = #""id":"counter-reset-reversed-siblings-003__0__1-267","#
        let p = generatedOnly.replacingOccurrences(of: id, with: id + #""meta":{"sourceTag":"p"},"#)
        let after = p.replacingOccurrences(of: #""before":"#, with: #""after":"#)
        for json in [p, after] {
            let made = try XCTUnwrap(plan(XCTUnwrap(roots(json).first)))
            XCTAssertEqual(made.overrides, [.init(top: 0, bottom: 0), .init(top: 16, bottom: 0)])
            XCTAssertEqual(made.hoistBottom, 16)
        }
        // A generated box out of the flow is no line: the first box may be empty.
        let content = #""content":"\"4\"""#
        for css in [#""position":"absolute""#, #""float":"left""#, #""display":"none""#] {
            let out = p.replacingOccurrences(of: content, with: content + "," + css)
            XCTAssertTrue(try bails(out), css)
            // Wave 60: not proved empty, so the paragraph's margin stays below it.
            let made = try XCTUnwrap(plan(XCTUnwrap(roots(out).first)), css)
            XCTAssertEqual(made.overrides, [.init(top: 0, bottom: 0), .init(top: 16, bottom: 0)], css)
            XCTAssertEqual(made.hoistTop, 0, css)
        }
    }

    func testAListWithoutMarkersStillCollapsesThrough() throws {
        // No marker, no generated text: nothing separates the list's margins,
        // which the pairwise fold cannot express. Since wave 60 both leave the container,
        // one at each edge: 32px as before, where the browser has 16.
        let bare = markersOnly
            .replacingOccurrences(of: #","markerText":"[A-C]\.""#, with: "", options: .regularExpression)
            .replacingOccurrences(of: "\"foo\"", with: "\"NONE\"")
        let made = try XCTUnwrap(plan(XCTUnwrap(roots(bare).first)))
        XCTAssertEqual(made.overrides, [.init(top: 0, bottom: 0)])
        XCTAssertEqual([made.hoistTop, made.hoistBottom], [16, 16])
    }
}
