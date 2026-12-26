//
//  GridStretchWidthTests.swift
//  Wave 59 (lane L8, U5): an empty grid item is as wide as its px columns.
//

import XCTest
@testable import StyleConverterRuntime

final class GridStretchWidthTests: XCTestCase {

    /// The third grid of css-grid/abspos/descendant-static-position-002 as converted.
    private let thirdGrid = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"wpt__css-grid__abspos__descendant-static-position-002__3-038","name":"wpt__css-grid__abspos__descendant-static-position-002__3","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Display","data":"GRID"},{"type":"GridTemplateRows","data":[{"px":40}]},{"type":"GridTemplateColumns","data":[{"px":43}]},{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":3}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"Width","data":{"type":"length","px":20}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":4}},{"type":"PaddingBottom","data":{"px":6}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Direction","data":"RTL"},{"type":"MarginLeft","data":{"px":40}}],"meta":{"role":"ws-after"}},
    {"id":"abspos__descendant-static-position-002__2__0-039","name":"abspos__descendant-static-position-002__2__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BackgroundClip","data":["CONTENT_BOX"]},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"wpt__css-grid__abspos__descendant-static-position-002__3-038"}},
    {"id":"abspos__descendant-static-position-002__2__0__0-040","name":"abspos__descendant-static-position-002__2__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"GridColumnStart","data":{"type":"number","number":1}},{"type":"GridColumnEnd","data":{"type":"number","number":2}}],"slot":{"parent":"abspos__descendant-static-position-002__2__0-039"}},
    {"id":"abspos__descendant-static-position-002__2__0__0__0-041","name":"abspos__descendant-static-position-002__2__0__0__0","properties":[{"type":"Float","data":"RIGHT"},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"abspos__descendant-static-position-002__2__0__0-040"},"meta":{"role":"ws-after"}},
    {"id":"abspos__descendant-static-position-002__2__0__0__1-042","name":"abspos__descendant-static-position-002__2__0__0__1","properties":[{"type":"Float","data":"RIGHT"},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"grey"}}],"slot":{"parent":"abspos__descendant-static-position-002__2__0__0-040"}}
    ]}
    """#

    /// Right to left: a 43 px column in a 20 px grid sticks out by 23 at the left, and the
    /// 2 px left border of the item is its outermost ink. The item was 3 px wide and at the right.
    @MainActor
    func testTheLeftBorderOfAnEmptyItemStandsAtTheLeftOfItsColumn() throws {
        let img = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(thirdGrid).last), height: 80)
        let ink = (0..<200).filter { img.rgb($0, 25) != ComposedRaster.white }
        let first = try XCTUnwrap(ink.first)
        XCTAssertEqual([img.rgb(first, 25), img.rgb(first + 1, 25)], [[0, 0, 0], [0, 0, 0]])
        // One px of padding, clipped off the red background, then the grey float.
        XCTAssertEqual(img.rgb(first + 2, 25), ComposedRaster.white)
        XCTAssertEqual(img.rgb(first + 3, 25), [128, 128, 128])
    }
}
