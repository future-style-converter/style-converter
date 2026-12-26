//
//  OutlineRoundedInnerEdgeTests.swift
//  StyleConverterRuntimeTests — wave 58 (lane L26).
//
//  css-ui-4 §4: the outline of a rounded box follows its curve. In css-masking/
//  clip-path/clip-path-marginBox-1c a 50-px green disc carries a 200-px green
//  outline: no white may show between the two.
//  Fails with the radius grown by offset + half the width.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class OutlineRoundedInnerEdgeTests: XCTestCase {

    private let disc = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-masking__clip-path__clip-path-marginbox-1c__0-084","name":"wpt__css-masking__clip-path__clip-path-marginBox-1c__0","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"ClipPath","data":{"geometry-box":"margin-box"}},{"type":"BorderTopLeftRadius","data":{"px":50}},{"type":"BorderTopRightRadius","data":{"px":50}},{"type":"BorderBottomRightRadius","data":{"px":50}},{"type":"BorderBottomLeftRadius","data":{"px":50}},{"type":"OutlineWidth","data":{"type":"length","px":200}},{"type":"OutlineStyle","data":"SOLID"},{"type":"OutlineColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"MarginTop","data":{"px":25}},{"type":"MarginRight","data":{"px":25}},{"type":"MarginBottom","data":{"px":25}},{"type":"MarginLeft","data":{"px":25}},{"type":"Float","data":"LEFT"}]}
        ]}
        """#

    @MainActor func testTheInnerEdgeFollowsTheDisc() throws {
        // The disc fills x and y 25...74; its corner at (27, 27) is outside the curve.
        let page = try ComposedRaster(try ComposedRaster.roots(disc)[0], height: 120)
        XCTAssertEqual(page.rgb(50, 50), ComposedRaster.green)
        XCTAssertEqual(page.rgb(27, 27), ComposedRaster.green)
        XCTAssertEqual(page.rgb(72, 72), ComposedRaster.green)
    }

    func testARadiusGrowsByTheWholeDistanceAndASquareCornerStaysSquare() {
        // Chrome 155: radius 10, outline 10 px wide -> outer radius 20.
        var base = BorderRadiusConfig()
        base.topLeft = BorderRadiusCorner(x: 10, y: 10)
        let grown = OutlineApplier.grownRadius(base, by: 10)
        XCTAssertEqual(grown.topLeft.x, 20)
        XCTAssertEqual(grown.bottomRight.x, 0)
    }
}
