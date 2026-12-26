//
//  UAButtonBoxTests.swift
//  Wave 58 (lane L29, U5) — which box a button draws.
//  Twin: UAButtonBoxTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class UAButtonBoxTests: XCTestCase {
    func testAButtonTheAuthorPaintedIsAnOrdinaryBoxWithItsChildren() throws {
        let button = try XCTUnwrap(ComposedRaster.roots(Self.purple).first)
        let box = try XCTUnwrap(UAButtonBox.resolve(button))
        XCTAssertNil(box.meta?.sourceTag)
        XCTAssertEqual(box.properties.map(\.type), button.properties.map(\.type))
        XCTAssertEqual(box.children?.count, 1)
        XCTAssertNil(UAButtonBox.resolve(box), "once")
    }

    func testTheBrowsersOwnButtonStyleIsLeftToTheReplica() throws {
        let button = try XCTUnwrap(ComposedRaster.roots(Self.baked).first)
        let box = try XCTUnwrap(UAButtonBox.resolve(button))
        XCTAssertEqual(box.meta?.sourceTag, "button")
        let left = box.properties.map(\.type).filter { type in
            let border = type.hasPrefix("Border") && !type.hasSuffix("Radius")
            return border || type == "BackgroundColor" || type.hasPrefix("Padding")
        }
        XCTAssertEqual(left, [])
        XCTAssertNil(UAButtonBox.resolve(box), "once")
    }

    func testAnUnboxedButtonIsOnlyItsText() throws {
        let text = ContentsUnboxing.resolve(try ComposedRaster.roots(Self.unboxed)[2])
        XCTAssertEqual(text.text, "PASS")
        XCTAssertNil(text.meta?.sourceTag)
    }

    /// The box is 400 wide after its 50px margin; the green child is 100 square
    /// at (0, 150) of it.
    @MainActor
    func testThePurpleBoxAndItsChildArePainted() throws {
        let raster = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(Self.purple).first), height: 600)
        XCTAssertEqual(raster.rgb(60, 60), [128, 0, 128])
        XCTAssertEqual(raster.rgb(60, 210), ComposedRaster.green)
        XCTAssertEqual(raster.rgb(160, 210), [128, 0, 128])
    }

    /// css-position/containing-block-change-button, verbatim converter wire.
    private static let purple = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__containing-block-change-button__0-015","name":"wpt__css-position__containing-block-change-button__0","properties":[{"type":"Width","data":{"type":"length","px":400}},{"type":"Height","data":{"type":"length","px":400}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":{"r":128,"g":0,"b":128}}},{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"MarginTop","data":{"px":50}},{"type":"MarginRight","data":{"px":50}},{"type":"MarginBottom","data":{"px":50}},{"type":"MarginLeft","data":{"px":50}},{"type":"PaddingTop","data":{"px":10}},{"type":"PaddingRight","data":{"px":10}},{"type":"PaddingBottom","data":{"px":10}},{"type":"PaddingLeft","data":{"px":10}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"meta":{"sourceTag":"button"}},{"id":"containing-block-change-button__0__0-016","name":"containing-block-change-button__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Top","data":{"px":150}},{"type":"Left","data":{"px":0}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-position__containing-block-change-button__0-015"}}]}
"""#
    /// The button of css-gaps/flex/flex-gap-decorations-023, verbatim but for its slot.
    private static let baked = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-gaps__flex__flex-gap-decorations-023__2-182","name":"wpt__css-gaps__flex__flex-gap-decorations-023__2","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":108.641}},{"type":"Height","data":{"type":"length","px":21}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":6}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":6}},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"OUTSET"},{"type":"BorderRightStyle","data":"OUTSET"},{"type":"BorderBottomStyle","data":"OUTSET"},{"type":"BorderLeftStyle","data":"OUTSET"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.9372549019607843,"b":0.9372549019607843},"original":{"r":239,"g":239,"b":239}}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"Set decorations","meta":{"sourceTag":"button"}}]}
"""#
    /// css-display/display-contents-button, verbatim converter wire.
    private static let unboxed = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-display__display-contents-button__0-028","name":"wpt__css-display__display-contents-button__0","properties":[{"type":"FontKerning","data":"NONE"},{"type":"FontFeatureSettings","data":{"type":"features","features":[{"tag":"kern","value":0}]}}],"meta":{"role":"body-root"}},{"id":"wpt__css-display__display-contents-button__1-029","name":"wpt__css-display__display-contents-button__1","properties":[],"text":"You should see the word PASS below.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-display__display-contents-button__2-030","name":"wpt__css-display__display-contents-button__2","properties":[{"type":"All","data":"INITIAL"},{"type":"FontKerning","data":"NONE"},{"type":"FontFeatureSettings","data":{"type":"features","features":[{"tag":"kern","value":0}]}},{"type":"BorderTopWidth","data":{"px":10}},{"type":"BorderRightWidth","data":{"px":10}},{"type":"BorderBottomWidth","data":{"px":10}},{"type":"BorderLeftWidth","data":{"px":10}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Display","data":"CONTENTS"}],"text":"PASS","meta":{"sourceTag":"button"}}]}
"""#
}
