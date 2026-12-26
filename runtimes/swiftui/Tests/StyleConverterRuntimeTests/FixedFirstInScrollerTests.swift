//
//  FixedFirstInScrollerTests.swift
//  Wave 58 (lane L1): a scroller does not cut a fixed box that stands at its corner.
//  Twin: Compose FixedFirstInScrollerTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class FixedFirstInScrollerTests: XCTestCase {

    private let nested = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"wpt__css-position__position-fixed-scroll-nested-fixed__0-185","name":"wpt__css-position__position-fixed-scroll-nested-fixed__0","properties":[{"type":"Position","data":"FIXED"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"OverflowX","data":"AUTO"},{"type":"OverflowY","data":"AUTO"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"meta":{"role":"ws-after"}},
    {"id":"position-fixed-scroll-nested-fixed__0__0-186","name":"position-fixed-scroll-nested-fixed__0__0","properties":[{"type":"Position","data":"FIXED"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-position__position-fixed-scroll-nested-fixed__0-185"},"meta":{"role":"ws-after"}},
    {"id":"position-fixed-scroll-nested-fixed__0__1-187","name":"position-fixed-scroll-nested-fixed__0__1","properties":[{"type":"Height","data":{"type":"length","px":500}}],"slot":{"parent":"wpt__css-position__position-fixed-scroll-nested-fixed__0-185"}},
    {"id":"wpt__css-position__position-fixed-scroll-nested-fixed__1-188","name":"wpt__css-position__position-fixed-scroll-nested-fixed__1","properties":[{"type":"Height","data":{"type":"length","px":5000}}]}
    ]}
    """#

    func testTheFixedBoxBecomesTheRootAfterTheScroller() throws {
        let before = try ComposedRaster.roots(nested)
        let kids = try XCTUnwrap(before[0].children)
        let after = PagePlacement.rewrite(before)
        XCTAssertEqual(after.map(\.id), [before[0].id, kids[0].id, before[1].id])
        // The scroller keeps its other child, and the box is still at its static position.
        XCTAssertEqual(after[0].children?.map(\.id), [kids[1].id])
        XCTAssertFalse(FixedHoist.hasAnyInset(after[1]))
    }

    func testATransformedScrollerContainsTheBoxAndCutsIt() throws {
        let transform = #"{"type":"Transform","data":{"type":"functions","list":[]}},"#
        let scroller = #"{"type":"OverflowX","data":"AUTO"}"#
        let doc = nested.replacingOccurrences(of: scroller, with: transform + scroller)
        XCTAssertEqual(FixedFirstInScroller.rewrite(try ComposedRaster.roots(doc)).count, 2)
    }
}
