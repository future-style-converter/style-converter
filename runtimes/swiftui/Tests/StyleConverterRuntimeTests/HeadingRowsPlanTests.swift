//
//  HeadingRowsPlanTests.swift
//  Wave 57, lane L9 (U3) - the browser margins of h1 to h6 are the UA sheet's
//  em factor times the heading's own font size, fractions kept. Twin: compose
//  HeadingRowsPlanTest.kt. Real wire: css-lists/counter-reset-increment-
//  overflow-underflow (wave57-open), first root, two of its three h3, ids
//  shortened, nothing else changed.
//

import XCTest
@testable import StyleConverterRuntime

final class HeadingRowsPlanTests: XCTestCase {

    private let h3Rows = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"r-175","name":"r","properties":[{"type":"CounterReset","data":[{"name":"over-counter","value":2000000000}]}],"meta":{"role":"ws-after"}},{"id":"a-176","name":"a","properties":[],"slot":{"parent":"r-175"},"pseudos":{"before":{"properties":{"counter-increment":"over-counter 50000000","content":"\"2050000000\""},"_text":"2050000000","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"h3","role":"ws-after"}},{"id":"b-177","name":"b","properties":[],"slot":{"parent":"r-175"},"pseudos":{"before":{"properties":{"counter-increment":"over-counter 50000000","content":"\"2100000000\""},"_text":"2100000000","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"h3"}}]}
        """#

    /// Chrome's rows are 23.4 + 18.72 = 42.12px apart; the old 16px gave 39.4.
    func testH3RowsAreOne1872PxMarginApart() throws {
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(h3Rows.utf8))
        let root = try XCTUnwrap(doc.components.first)
        let style = StyleBuilder.build(from: root.properties)
        let plan = try XCTUnwrap(MarginCollapse.containerPlan(
            component: root, style: style, uaBlockMargins: true))
        // The first top margin leaves through the open edge of the wrapper.
        XCTAssertEqual(plan.hoistTop, 18.72, accuracy: 1e-3)
        // Between two headings the two equal margins collapse into one.
        XCTAssertEqual(plan.overrides[1].top, 18.72, accuracy: 1e-3)
        XCTAssertEqual(plan.overrides[0].bottom, 0)
        // And the last one leaves at the bottom.
        XCTAssertEqual(plan.hoistBottom, 18.72, accuracy: 1e-3)
    }
}
