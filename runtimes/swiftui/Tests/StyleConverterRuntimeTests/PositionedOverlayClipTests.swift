//
//  PositionedOverlayClipTests.swift
//  StyleConverterRuntimeTests — wave 58 (lane L26).
//
//  css-overflow-3 §3.1.2: a rounded box with overflow hidden clips its absolute
//  children at the curve. The boxes are filter-effects/backdrop-filter-nested-
//  border-radius-clip; the backdrop filter of the absolute child is replaced by
//  a blue background, because a backdrop needs the capture's own passes.
//  Fails without PositionedOverlayClip in ComponentRenderer.swift.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class PositionedOverlayClipTests: XCTestCase {

    private let nested = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__filter-effects__backdrop-filter-nested-border-radius-clip__0-181","name":"wpt__filter-effects__backdrop-filter-nested-border-radius-clip__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":100}},{"type":"PaddingTop","data":{"px":10}},{"type":"PaddingRight","data":{"px":10}},{"type":"PaddingBottom","data":{"px":10}},{"type":"PaddingLeft","data":{"px":10}},{"type":"BorderTopLeftRadius","data":{"px":10}},{"type":"BorderTopRightRadius","data":{"px":10}},{"type":"BorderBottomRightRadius","data":{"px":10}},{"type":"BorderBottomLeftRadius","data":{"px":10}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BackgroundColor","data":{"srgb":{"r":0.4,"g":0.8,"b":1},"original":"#66ccff"}}]},
        {"id":"backdrop-filter-nested-border-radius-clip__0__0-182","name":"backdrop-filter-nested-border-radius-clip__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"percentage","value":100}},{"type":"BorderTopLeftRadius","data":{"px":25}},{"type":"BorderTopRightRadius","data":{"px":25}},{"type":"BorderBottomRightRadius","data":{"px":25}},{"type":"BorderBottomLeftRadius","data":{"px":25}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-nested-border-radius-clip__0-181"}},
        {"id":"backdrop-filter-nested-border-radius-clip__0__0__0-183","name":"backdrop-filter-nested-border-radius-clip__0__0__0","properties":[{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"percentage","value":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.4980392156862745,"b":1},"original":{"r":255,"g":127,"b":255}}}],"slot":{"parent":"backdrop-filter-nested-border-radius-clip__0__0-182"},"meta":{"role":"ws-after"}},
        {"id":"backdrop-filter-nested-border-radius-clip__0__0__1-184","name":"backdrop-filter-nested-border-radius-clip__0__0__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}},{"type":"Right","data":{"px":0}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"percentage","value":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"backdrop-filter-nested-border-radius-clip__0__0-182"}}
        ]}
        """#

    @MainActor func testTheAbsoluteChildEndsAtTheCurve() throws {
        let page = try ComposedRaster(try ComposedRaster.roots(nested)[0], height: 160)
        // The inner box stands at (10, 10) and is 200x100 with a radius of 25.
        XCTAssertEqual(page.rgb(12, 12), [102, 204, 255])
        XCTAssertEqual(page.rgb(207, 107), [102, 204, 255])
        XCTAssertEqual(page.rgb(110, 12), ComposedRaster.blue)
        XCTAssertEqual(page.span(ComposedRaster.blue, row: 60), 10...209)
    }

    private func applies(_ props: String) throws -> Bool {
        let list = try JSONDecoder().decode([IRProperty].self, from: Data(props.utf8))
        return PositionedOverlayClip.applies(StyleBuilder.build(from: list))
    }

    func testOnlyTheContainingBlockThatClipsBothAxes() throws {
        let round = #"{"type":"BorderTopLeftRadius","data":{"px":9}}"#
        let positioned = #"{"type":"Position","data":"RELATIVE"}"#
        let x = #"{"type":"OverflowX","data":"HIDDEN"}"#, y = #"{"type":"OverflowY","data":"HIDDEN"}"#
        XCTAssertTrue(try applies("[\(round),\(positioned),\(x),\(y)]"))
        // A static box is not the containing block (CSS 2.1 §10.1).
        XCTAssertFalse(try applies("[\(round),\(x),\(y)]"))
        // One axis clipped, the other visible through `clip`: no curve.
        let clipX = #"{"type":"OverflowX","data":"CLIP"}"#
        XCTAssertFalse(try applies("[\(round),\(positioned),\(clipX)]"))
        XCTAssertFalse(try applies("[\(positioned),\(x),\(y)]"))
    }

    func testTheCurveOfThePaddingEdgeIsTheRadiusLessTheBorder() {
        var r = BorderRadiusConfig()
        r.topLeft = BorderRadiusCorner(x: 30, y: 30)
        let bands = EdgeInsets(top: 10, leading: 10, bottom: 0, trailing: 0)
        let edge = RoundedPaddingEdge(radius: r, bands: bands).path(in: CGRect(x: 0, y: 0, width: 100, height: 100))
        // A curve of 20 around (30, 30): its 45-degree point is (15.9, 15.9).
        XCTAssertFalse(edge.contains(CGPoint(x: 15, y: 15)))
        XCTAssertTrue(edge.contains(CGPoint(x: 17, y: 17)))
        XCTAssertFalse(edge.contains(CGPoint(x: 9, y: 50)))
        XCTAssertTrue(edge.contains(CGPoint(x: 99, y: 99)))
    }
}
