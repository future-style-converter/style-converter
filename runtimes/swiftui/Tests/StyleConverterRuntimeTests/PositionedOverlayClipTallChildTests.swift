//
//  PositionedOverlayClipTallChildTests.swift
//  StyleConverterRuntimeTests — wave 58 (lane L37).
//
//  css-overflow-3 §3.1.2: the curve a rounded box clips its absolute children at
//  is the curve of ITS padding edge, whatever the children measure. The boxes are
//  css-backgrounds/background-attachment-local/attachment-local-clipping-image-6
//  as the scroll bake delivers them (a 300px circle with a 255px and a 500px
//  absolute child); the image of the first child is replaced by a blue background.
//  Fails with `PositionedOverlayClip.frameMinimum` set to nil (the frame then
//  grows with the 500px child and the curve is drawn on that size).
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class PositionedOverlayClipTallChildTests: XCTestCase {

    private let circle = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-image-6__0-076","name":"wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-image-6__0","properties":[{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"PaddingTop","data":{"px":40}},{"type":"PaddingRight","data":{"px":40}},{"type":"PaddingBottom","data":{"px":40}},{"type":"PaddingLeft","data":{"px":40}},{"type":"BorderTopWidth","data":{"px":10}},{"type":"BorderRightWidth","data":{"px":10}},{"type":"BorderBottomWidth","data":{"px":10}},{"type":"BorderLeftWidth","data":{"px":10}},{"type":"BorderTopStyle","data":"DOUBLE"},{"type":"BorderRightStyle","data":"DOUBLE"},{"type":"BorderBottomStyle","data":"DOUBLE"},{"type":"BorderLeftStyle","data":"DOUBLE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderTopLeftRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderTopRightRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderBottomRightRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderBottomLeftRadius","data":{"original":{"v":50,"u":"PERCENT"}}}]},
        {"id":"background-attachment-local__attachment-local-clipping-image-6__0__0-077","name":"background-attachment-local__attachment-local-clipping-image-6__0__0","properties":[{"type":"Height","data":{"type":"length","px":255}},{"type":"Display","data":"BLOCK"},{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":40}},{"type":"Top","data":{"px":25}},{"type":"Width","data":{"type":"length","px":200}},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-image-6__0-076"},"meta":{"role":"ws-after"}},
        {"id":"background-attachment-local__attachment-local-clipping-image-6__0__1-078","name":"background-attachment-local__attachment-local-clipping-image-6__0__1","properties":[{"type":"Height","data":{"type":"length","px":500}},{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Top","data":{"px":25}},{"type":"Left","data":{"px":40}},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-image-6__0-076"}},
        {"id":"background-attachment-local__attachment-local-clipping-image-6__0__1__0-079","name":"background-attachment-local__attachment-local-clipping-image-6__0__1__0","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"background-attachment-local__attachment-local-clipping-image-6__0__1-078"},"text":"Test","meta":{"sourceTag":"p"}}
        ]}
        """#

    @MainActor func testAChildTallerThanTheBoxIsCutAtTheBoxCurve() throws {
        let page = try ComposedRaster(try ComposedRaster.roots(circle)[0], height: 600)
        // The padding edge is a circle of radius 140 around (150, 150). On row 280
        // it is 104px wide (x 98 to 202); the blue child is 200px wide (x 50 to 250).
        XCTAssertEqual(page.rgb(150, 280), ComposedRaster.blue)
        let cut = try XCTUnwrap(page.span(ComposedRaster.blue, row: 280))
        XCTAssertGreaterThan(cut.lowerBound, 94)
        XCTAssertLessThan(cut.upperBound, 206)
        // Outside the circle and its border ring nothing is painted.
        XCTAssertEqual(page.rgb(60, 285), ComposedRaster.white)
        // Below the box the 500px child is not seen.
        XCTAssertNil(page.span(ComposedRaster.blue, row: 320))
    }

    func testTheClipFrameTakesTheProposedSize() {
        XCTAssertEqual(PositionedOverlayClip.frameMinimum, 0)
    }
}
