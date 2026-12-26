//
//  UADeclaredControlLeadTests.swift
//  Wave 58 (lane L29, U2) — the line space of a control with a baked size.
//  Twin: UADeclaredControlLeadTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class UADeclaredControlLeadTests: XCTestCase {
    func testABakedProgressBarStands3pxDownIts20pxLine() throws {
        let bar = try XCTUnwrap(ComposedRaster.roots(Self.progress).first)
        XCTAssertEqual(UADeclaredControlLead.of(bar), UAWidgetBlockLine.Lead(topPx: 3, bottomPx: 1))
    }

    func testABlockifiedPositionedOrResizedControlHasNoLine() throws {
        let bar = try XCTUnwrap(ComposedRaster.roots(Self.progress).first)
        for (type, value) in [("Display", "BLOCK"), ("Position", "ABSOLUTE"), ("Height", "40px")] {
            let changed = bar.properties.map {
                $0.type == type ? IRProperty(type: type, data: .string(value)) : $0
            }
            XCTAssertNil(UADeclaredControlLead.of(bar.withProperties(changed)), type)
        }
    }

    /// The value part (blue) is drawn 4px inside the box, which starts at 3.
    @MainActor
    func testTheBarIsPaintedThere() throws {
        let raster = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(Self.progress).first), height: 60)
        XCTAssertEqual(raster.rgb(40, 6), ComposedRaster.white)
        XCTAssertNotEqual(raster.rgb(40, 11), ComposedRaster.white)
        XCTAssertEqual(raster.rgb(40, 17), ComposedRaster.white)
    }

    /// css-ui/appearance-progress-bar-002, verbatim converter wire.
    private static let progress = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-ui__appearance-progress-bar-002__0-172","name":"wpt__css-ui__appearance-progress-bar-002__0","properties":[{"type":"Appearance","data":{"type":"auto"}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":160}},{"type":"Height","data":{"type":"length","px":16}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"meta":{"sourceTag":"progress","attrs":{"value":0.5}}},{"id":"appearance-progress-bar-002__0__0-173","name":"appearance-progress-bar-002__0__0","properties":[{"type":"Appearance","data":{"type":"none"}}],"slot":{"parent":"wpt__css-ui__appearance-progress-bar-002__0-172"},"meta":{"sourceTag":"progress","attrs":{"value":0.5}}}]}
"""#
}
