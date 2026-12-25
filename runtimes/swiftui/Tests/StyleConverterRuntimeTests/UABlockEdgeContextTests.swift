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
}
