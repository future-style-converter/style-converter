//
//  PaintContainmentClipTests.swift
//  Wave 58 lane L28 (A15.6) - `contain: paint` cuts the content at the overflow clip edge.
//  Fails when `margin` returns nil. Kotlin twin: PaintContainmentClipTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class PaintContainmentClipTests: XCTestCase {

    /// A 100px box with a 40px clip margin; its blurred child stands at (100, 100).
    @MainActor
    func testTheBlurStopsAtTheClipMargin() throws {
        let img = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(Self.DOC).last), height: 240)
        XCTAssertNotEqual(img.rgb(120, 120), ComposedRaster.white, "inside the margin")
        for (x, y) in [(142, 110), (110, 142), (160, 120)] {
            XCTAssertEqual(img.rgb(x, y), ComposedRaster.white, "(\(x), \(y))")
        }
        // Its own box is not cut.
        XCTAssertEqual(img.rgb(1, 1), [128, 128, 128])
    }

    func testMargin() {
        func margin(_ contain: IRValue, _ clip: IRValue? = nil) -> CGFloat? {
            var props = [IRProperty(type: "Contain", data: contain)]
            if let clip { props.append(IRProperty(type: "OverflowClipMargin", data: clip)) }
            return PaintContainmentClip.margin(props)
        }
        XCTAssertEqual(margin(.array([.string("PAINT")]), .object(["px": .double(40)])), 40)
        XCTAssertEqual(margin(.array([.string("CONTENT")])), 0)
        XCTAssertEqual(margin(.array([.string("STRICT")])), 0)
        XCTAssertNil(margin(.array([.string("SIZE"), .string("LAYOUT")])))
        XCTAssertNil(PaintContainmentClip.margin([]))
    }

    /// css-view-transitions/inline-child-with-filter, verbatim from wave57-final.
    static let DOC = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-view-transitions__inline-child-with-filter__0-317","name":"wpt__css-view-transitions__inline-child-with-filter__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"meta":{"role":"body-root"}},{"id":"wpt__css-view-transitions__inline-child-with-filter__1-318","name":"wpt__css-view-transitions__inline-child-with-filter__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":{"r":128,"g":128,"b":128}}},{"type":"OverflowClipMargin","data":{"type":"length","px":40}},{"type":"Contain","data":["PAINT"]},{"type":"ViewTransitionName","data":{"type":"named","name":"target"}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}]},{"id":"inline-child-with-filter__0__0-319","name":"inline-child-with-filter__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Left","data":{"px":100}},{"type":"Top","data":{"px":100}},{"type":"Color","data":{"srgb":{"r":0.5647058823529412,"g":0.9333333333333333,"b":0.5647058823529412},"original":{"r":144,"g":238,"b":144}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.39215686274509803,"b":0},"original":{"r":0,"g":100,"b":0}}},{"type":"Filter","data":[{"fn":"blur","r":{"px":30}}]},{"type":"Right","data":{"px":-100}},{"type":"Bottom","data":{"px":-100}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0.5647058823529412,"g":0.9333333333333333,"b":0.5647058823529412},"original":{"r":144,"g":238,"b":144}}},{"type":"BorderRightColor","data":{"srgb":{"r":0.5647058823529412,"g":0.9333333333333333,"b":0.5647058823529412},"original":{"r":144,"g":238,"b":144}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.5647058823529412,"g":0.9333333333333333,"b":0.5647058823529412},"original":{"r":144,"g":238,"b":144}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.5647058823529412,"g":0.9333333333333333,"b":0.5647058823529412},"original":{"r":144,"g":238,"b":144}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-view-transitions__inline-child-with-filter__1-318"},"text":"INLINEBOX","meta":{"sourceTag":"span"}}]}
"""#
}
