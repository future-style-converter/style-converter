//
//  InlineSizeContainmentTests.swift
//  Wave 57 lane L10 (U3) — pins for the `contain: inline-size` arm of
//  SizeContainment on verbatim wave57-open documents, and the boxes drawn.
//  Kotlin twin: InlineSizeContainmentTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class InlineSizeContainmentTests: XCTestCase {

    private func contained(_ doc: String) throws -> [IRComponent] {
        func walk(_ c: IRComponent) -> [IRComponent] { [c] + (c.children ?? []).flatMap(walk) }
        return try ComposedRaster.roots(doc).flatMap(walk).filter { c in c.properties.contains { $0.type == "Contain" } }
    }

    func testTheContainedAxis() throws {
        XCTAssertEqual(SizeContainment.axes(of: try contained(Self.FLEX)[0]), .init(width: true, height: false))
        XCTAssertEqual(SizeContainment.axes(of: try contained(Self.GRID)[0]), .init(width: true, height: false))
        let pair = try contained(Self.INTRINSIC)
        XCTAssertEqual(SizeContainment.axes(of: pair[0]), .init(width: true, height: false, widthPx: 100))
        XCTAssertEqual(SizeContainment.axes(of: pair[1]), .init(width: false, height: true, heightPx: 50))
        XCTAssertNil(SizeContainment.axes(of: try contained(Self.FLEXITEM)[0]))
    }

    /// The reference: a green 100x100 square; a 100-px red gap stood between its two borders.
    @MainActor
    func testTheTwoBordersMeet() throws {
        for doc in [Self.FLEX, Self.GRID] {
            let img = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(doc).last))
            XCTAssertEqual(img.span(ComposedRaster.green, row: 50), 0...99)
            XCTAssertEqual(img.span(ComposedRaster.green, column: 20), 0...99)
            XCTAssertNil(img.span(ComposedRaster.red, row: 50))
        }
    }

    /// The reference: 100x50 over 100x50; they were 75x50 over 100x70.
    @MainActor
    func testTheIntrinsicSizeStandsInForTheContent() throws {
        let roots = try ComposedRaster.roots(Self.INTRINSIC)
        for root in roots.suffix(2) {
            let img = try ComposedRaster(root)
            XCTAssertEqual(img.span(ComposedRaster.green, row: 25), 0...99)
            XCTAssertEqual(img.span(ComposedRaster.green, column: 50), 0...49)
        }
    }

    /// Right before and after: the 0-wide flow-root still paints its 200-px orange line, left of the third float.
    @MainActor
    func testTheContainedFlowRootKeepsItsLineBesideTheFloats() throws {
        let img = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(Self.FLOATS_001).last))
        XCTAssertEqual(img.span([255, 165, 0], row: 210), 0...199)
        XCTAssertEqual(img.span([255, 165, 0], column: 50), 200...219)
    }

    /// css-contain/contain-inline-size-flex.
    static let FLEX = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-inline-size-flex__0-120","name":"wpt__css-contain__contain-inline-size-flex__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-contain__contain-inline-size-flex__1-121","name":"wpt__css-contain__contain-inline-size-flex__1","properties":[{"type":"Display","data":"FLEX"},{"type":"Contain","data":["INLINE_SIZE"]},{"type":"Width","data":"fit-content"},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":50}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"contain-inline-size-flex__1__0-122","name":"contain-inline-size-flex__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-flex__1-121"}}]}
"""#

    /// css-contain/contain-inline-size-grid.
    static let GRID = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-inline-size-grid__0-140","name":"wpt__css-contain__contain-inline-size-grid__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-contain__contain-inline-size-grid__1-141","name":"wpt__css-contain__contain-inline-size-grid__1","properties":[{"type":"Display","data":"GRID"},{"type":"Contain","data":["INLINE_SIZE"]},{"type":"Width","data":"fit-content"},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":50}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"contain-inline-size-grid__1__0-142","name":"contain-inline-size-grid__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-grid__1-141"}}]}
"""#

    /// css-contain/contain-inline-size-intrinsic.
    static let INTRINSIC = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-inline-size-intrinsic__0-143","name":"wpt__css-contain__contain-inline-size-intrinsic__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-contain__contain-inline-size-intrinsic__1-144","name":"wpt__css-contain__contain-inline-size-intrinsic__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Contain","data":["INLINE_SIZE"]},{"type":"Height","data":{"type":"length","px":50}},{"type":"Width","data":"fit-content"},{"type":"ContainIntrinsicInlineSize","data":{"type":"length","px":100}}],"meta":{"role":"ws-after"}},{"id":"contain-inline-size-intrinsic__1__0-145","name":"contain-inline-size-intrinsic__1__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","px":75}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-intrinsic__1-144"},"meta":{"role":"ws-after"}},{"id":"contain-inline-size-intrinsic__1__1-146","name":"contain-inline-size-intrinsic__1__1","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","px":75}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-intrinsic__1-144"}},{"id":"wpt__css-contain__contain-inline-size-intrinsic__2-147","name":"wpt__css-contain__contain-inline-size-intrinsic__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Contain","data":["INLINE_SIZE"]},{"type":"Height","data":"fit-content"},{"type":"Width","data":{"type":"length","px":100}},{"type":"ContainIntrinsicInlineSize","data":{"type":"length","px":50}},{"type":"WritingMode","data":"VERTICAL_RL"}]},{"id":"contain-inline-size-intrinsic__2__0-148","name":"contain-inline-size-intrinsic__2__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Height","data":{"type":"length","px":35}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-intrinsic__2-147"},"meta":{"role":"ws-after"}},{"id":"contain-inline-size-intrinsic__2__1-149","name":"contain-inline-size-intrinsic__2__1","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Height","data":{"type":"length","px":35}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-intrinsic__2-147"}}]}
"""#

    /// css-contain/contain-inline-size-bfc-floats-001 (right today).
    static let FLOATS_001 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-inline-size-bfc-floats-001__0-100","name":"wpt__css-contain__contain-inline-size-bfc-floats-001__0","properties":[],"text":"You should see a wide orange rectangle to the left of the third float, overlapping the float.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-contain__contain-inline-size-bfc-floats-001__1-101","name":"wpt__css-contain__contain-inline-size-bfc-floats-001__1","properties":[{"type":"Width","data":{"type":"length","px":400}}]},{"id":"contain-inline-size-bfc-floats-001__1__0-102","name":"contain-inline-size-bfc-floats-001__1__0","properties":[{"type":"Float","data":"RIGHT"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-bfc-floats-001__1-101"},"meta":{"role":"ws-after"}},{"id":"contain-inline-size-bfc-floats-001__1__1-103","name":"contain-inline-size-bfc-floats-001__1__1","properties":[{"type":"Float","data":"LEFT"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"Width","data":{"type":"length","px":250}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-bfc-floats-001__1-101"},"meta":{"role":"ws-after"}},{"id":"contain-inline-size-bfc-floats-001__1__2-104","name":"contain-inline-size-bfc-floats-001__1__2","properties":[{"type":"Float","data":"RIGHT"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"Width","data":{"type":"length","px":300}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-bfc-floats-001__1-101"},"meta":{"role":"ws-after"}},{"id":"contain-inline-size-bfc-floats-001__1__3-105","name":"contain-inline-size-bfc-floats-001__1__3","properties":[{"type":"Contain","data":["INLINE_SIZE"]},{"type":"Display","data":"FLOW_ROOT"},{"type":"Width","data":"fit-content"},{"type":"LineHeight","data":{"original":{"type":"length","original":{"v":1,"u":"EM"}}}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-bfc-floats-001__1-101"}},{"id":"contain-inline-size-bfc-floats-001__1__3__0-106","name":"contain-inline-size-bfc-floats-001__1__3__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-inline-size-bfc-floats-001__1__3-105"},"meta":{"sourceTag":"span","role":"ws-after"}},{"id":"contain-inline-size-bfc-floats-001__1__3__1-107","name":"contain-inline-size-bfc-floats-001__1__3__1","properties":[{"type":"Height","data":{"type":"length","px":150}}],"slot":{"parent":"contain-inline-size-bfc-floats-001__1__3-105"}}]}
"""#

    /// css-contain/contain-inline-size-flexitem (right today).
    static let FLEXITEM = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-inline-size-flexitem__0-123","name":"wpt__css-contain__contain-inline-size-flexitem__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-contain__contain-inline-size-flexitem__1-124","name":"wpt__css-contain__contain-inline-size-flexitem__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"contain-inline-size-flexitem__1__0-125","name":"contain-inline-size-flexitem__1__0","properties":[{"type":"Display","data":"FLEX"}],"slot":{"parent":"wpt__css-contain__contain-inline-size-flexitem__1-124"}},{"id":"contain-inline-size-flexitem__1__0__0-126","name":"contain-inline-size-flexitem__1__0__0","properties":[{"type":"Contain","data":["INLINE_SIZE"]},{"type":"FlexBasis","data":{"value":{"px":100},"normalizedPixels":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"contain-inline-size-flexitem__1__0-125"}},{"id":"contain-inline-size-flexitem__1__0__0__0-127","name":"contain-inline-size-flexitem__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":300}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"contain-inline-size-flexitem__1__0__0-126"}}]}
"""#
}
