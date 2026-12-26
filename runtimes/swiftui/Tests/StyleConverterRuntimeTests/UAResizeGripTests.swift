//
//  UAResizeGripTests.swift
//  Wave 58 (lane L29, U7) — the grip of a resizable box.
//  Twin: UAResizeGripTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class UAResizeGripTests: XCTestCase {
    func testOnlyAResizableScrollContainerHasAGrip() throws {
        let box = try XCTUnwrap(ComposedRaster.roots(Self.paragraph).first)
        XCTAssertTrue(UAResizeGrip.isShown(box.properties))
        XCTAssertFalse(UAResizeGrip.isShown(try XCTUnwrap(box.children?.first).properties))
        let visible = box.properties.filter { !$0.type.hasPrefix("Overflow") }
        XCTAssertFalse(UAResizeGrip.isShown(visible))
        XCTAssertFalse(UAResizeGrip.isShown(box.properties.filter { $0.type != "Resize" }))
    }

    /// The box is 100 by 20 after its 16px margin, so it ends at (100, 36) here;
    /// the reference's grip starts 9 left of and 3 above that corner.
    @MainActor
    func testTheGripIsPaintedInTheCorner() throws {
        let raster = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(Self.paragraph).first), height: 80)
        for step in 0...6 { XCTAssertEqual(raster.rgb(91 + step, 33 - step), [102, 102, 102], "\(step)") }
        for step in 0...2 { XCTAssertEqual(raster.rgb(95 + step, 33 - step), [102, 102, 102], "\(step)") }
        XCTAssertEqual(raster.rgb(93, 33), ComposedRaster.white)
    }

    /// The first two boxes of css-anchor-position/anchor-fixed-pos-descendant, verbatim.
    private static let paragraph = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-anchor-position__anchor-fixed-pos-descendant__0-526","name":"wpt__css-anchor-position__anchor-fixed-pos-descendant__0","properties":[{"type":"Display","data":"BLOCK"},{"type":"OutlineWidth","data":{"type":"length","px":1}},{"type":"OutlineStyle","data":"SOLID"},{"type":"Height","data":{"type":"length","px":20}},{"type":"AnchorName","data":{"type":"single","name":"--foo"}},{"type":"Generic","data":{"propertyName":"anchor-scope","rawValue":"--foo","_unmapped":true}},{"type":"Resize","data":"HORIZONTAL"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":16}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":16}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"}],"meta":{"sourceTag":"p"}},{"id":"anchor-fixed-pos-descendant__0__0-527","name":"anchor-fixed-pos-descendant__0__0","properties":[{"type":"Position","data":"FIXED"},{"type":"PointerEvents","data":{"type":"none"}},{"type":"Left","data":{"px":0}},{"type":"AnchorName","data":{"type":"single","name":"--anchor"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Top","data":{"px":16}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-anchor-position__anchor-fixed-pos-descendant__0-526"},"meta":{"sourceTag":"span"}}]}
"""#
}
