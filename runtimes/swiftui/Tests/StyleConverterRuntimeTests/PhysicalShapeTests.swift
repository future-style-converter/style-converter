//
//  PhysicalShapeTests.swift
//  StyleConverterRuntimeTests — wave 58 (lane L44).
//
//  Right-to-left text mirrors no CSS shape: `border-top-left-radius` rounds the
//  top left corner (css-backgrounds-3 §4.1) and `clip-path` counts from the left
//  (css-shapes-1 §3.1). The boxes are the converter's output, the places are
//  where Chrome 155 paints them.
//  Fails with `.fixed` replaced by `.mirrors` in PhysicalShape.swift.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class PhysicalShapeTests: XCTestCase {

    /// `border-radius: 30px 0 0 0` on a 120x40 box in a 300px `direction: rtl` block.
    private let topLeft = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-position__l44-radius__0-037","name":"wpt__css-position__l44-radius__0","properties":[{"type":"Direction","data":"RTL"},{"type":"Width","data":{"type":"length","px":300.0}},{"type":"MarginBottom","data":{"px":6.0}}],"meta":{"role":"ws-after"}},
        {"id":"l44-radius__0__0-038","name":"l44-radius__0__0","properties":[{"type":"Width","data":{"type":"length","px":120.0}},{"type":"Height","data":{"type":"length","px":40.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.0,"g":0.6666666666666666,"b":0.0},"original":"#0a0"}},{"type":"BorderTopLeftRadius","data":{"px":30.0}},{"type":"BorderTopRightRadius","data":{"px":0.0}},{"type":"BorderBottomRightRadius","data":{"px":0.0}},{"type":"BorderBottomLeftRadius","data":{"px":0.0}}],"slot":{"parent":"wpt__css-position__l44-radius__0-037"}}
        ]}
        """#
    /// The same corner by its flow-relative name, `border-start-start-radius`.
    private let startStart = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-position__l44-radius__4-045","name":"wpt__css-position__l44-radius__4","properties":[{"type":"Direction","data":"RTL"},{"type":"Width","data":{"type":"length","px":300.0}},{"type":"MarginBottom","data":{"px":6.0}}],"meta":{"role":"ws-after"}},
        {"id":"l44-radius__4__0-046","name":"l44-radius__4__0","properties":[{"type":"Width","data":{"type":"length","px":120.0}},{"type":"Height","data":{"type":"length","px":40.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.0,"g":0.6666666666666666,"b":0.0},"original":"#0a0"}},{"type":"BorderStartStartRadius","data":{"px":30.0}}],"slot":{"parent":"wpt__css-position__l44-radius__4-045"}}
        ]}
        """#
    /// A `direction: rtl; overflow: hidden` box with that radius and a 20px left
    /// border, and an absolute blue child at its left top.
    private let clipped = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-position__l44-radius__10-057","name":"wpt__css-position__l44-radius__10","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Direction","data":"RTL"},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":100.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.0,"g":0.6666666666666666,"b":0.0},"original":"#0a0"}},{"type":"BorderTopLeftRadius","data":{"px":30.0}},{"type":"BorderTopRightRadius","data":{"px":0.0}},{"type":"BorderBottomRightRadius","data":{"px":0.0}},{"type":"BorderBottomLeftRadius","data":{"px":0.0}},{"type":"BorderLeftWidth","data":{"px":20.0}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"srgb":{"r":1.0,"g":0.0,"b":1.0},"original":"#f0f"}}]},
        {"id":"l44-radius__10__0-058","name":"l44-radius__10__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0.0}},{"type":"Top","data":{"px":0.0}},{"type":"Width","data":{"type":"length","px":60.0}},{"type":"Height","data":{"type":"length","px":40.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.0,"g":0.0,"b":1.0},"original":"#00f"}}],"slot":{"parent":"wpt__css-position__l44-radius__10-057"}}
        ]}
        """#
    /// `clip-path: circle(20px at 20px 20px)` on the box of `topLeft`.
    private let circle = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-position__l44-clip__2-063","name":"wpt__css-position__l44-clip__2","properties":[{"type":"Direction","data":"RTL"},{"type":"Width","data":{"type":"length","px":300.0}},{"type":"MarginBottom","data":{"px":6.0}},{"type":"Height","data":{"type":"length","px":40.0}}],"meta":{"role":"ws-after"}},
        {"id":"l44-clip__2__0-064","name":"l44-clip__2__0","properties":[{"type":"Width","data":{"type":"length","px":120.0}},{"type":"Height","data":{"type":"length","px":40.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.0,"g":0.6666666666666666,"b":0.0},"original":"#0a0"}},{"type":"ClipPath","data":{"type":"circle","r":{"px":20.0},"pos":{"x":{"px":20.0},"y":{"px":20.0}}}}],"slot":{"parent":"wpt__css-position__l44-clip__2-063"}}
        ]}
        """#

    private let fill = [0, 170, 0], border = [255, 0, 255]

    @MainActor private func page(_ doc: String) throws -> ComposedRaster {
        try ComposedRaster(try ComposedRaster.roots(doc)[0], height: 80)
    }

    @MainActor func testAPhysicalCornerStaysOnTheLeft() throws {
        let page = try page(topLeft)
        // The box covers 180...299; its top left corner is cut.
        XCTAssertEqual(page.rgb(182, 2), ComposedRaster.white)
        XCTAssertEqual(page.rgb(297, 2), fill)
        XCTAssertEqual(page.span(fill, row: 38), 180...299)
    }

    @MainActor func testAFlowRelativeCornerChangesSides() throws {
        let page = try page(startStart)
        XCTAssertEqual(page.rgb(182, 2), fill)
        XCTAssertEqual(page.rgb(297, 2), ComposedRaster.white)
    }

    @MainActor func testTheAbsoluteChildEndsAtTheLeftCurve() throws {
        let page = try page(clipped)
        // Border 0...19, padding box 20...119; the corner is outside the box and
        // the child's own corner outside the padding curve.
        XCTAssertEqual(page.rgb(3, 3), ComposedRaster.white)
        XCTAssertEqual(page.rgb(21, 2), border)
        XCTAssertEqual(page.rgb(50, 10), ComposedRaster.blue)
        XCTAssertEqual(page.rgb(117, 2), fill)
    }

    @MainActor func testAClipPathCountsFromTheLeft() throws {
        let page = try page(circle)
        let span = try XCTUnwrap(page.span(fill, row: 20))
        XCTAssertLessThanOrEqual(abs(span.lowerBound - 180), 1)
        XCTAssertLessThanOrEqual(abs(span.upperBound - 219), 1)
    }

    /// The start-start box with `box-shadow: inset <x>px 4px rgb(255 128 0)`.
    @MainActor private func shadowed(_ x: Int) throws -> ComposedRaster {
        let start = #"{"type":"BorderStartStartRadius","data":{"px":30.0}}"#
        XCTAssertTrue(startStart.contains(start))
        let shadow = #",{"type":"BoxShadow","data":[{"x":{"px":\#(x)},"y":{"px":4},"c":{"srgb":{"r":1,"g":0.5,"b":0},"original":"rgb(255 128 0)"},"inset":true}]}"#
        return try page(startStart.replacingOccurrences(of: start, with: start + shadow))
    }

    /// The offset of an inset shadow is physical, the corner of its hole is the one
    /// of the box: at the right in this text.
    @MainActor func testAnInsetShadowTurnsItsCornerAndNotItsOffset() throws {
        let left = try shadowed(8)
        XCTAssertNotEqual(left.rgb(183, 20), fill)    // the 8px at the left
        XCTAssertNotEqual(left.rgb(200, 1), fill)     // the 4px at the top
        XCTAssertEqual(left.rgb(192, 8), fill)        // no curve in the left corner
        // Moved to the left, the hole ends at 291 and its own curve leaves (285, 14) out.
        let right = try shadowed(-8)
        XCTAssertNotEqual(right.rgb(285, 14), fill)
        XCTAssertNotEqual(right.rgb(285, 14), ComposedRaster.white)
        XCTAssertEqual(right.rgb(183, 20), fill)
    }
}
