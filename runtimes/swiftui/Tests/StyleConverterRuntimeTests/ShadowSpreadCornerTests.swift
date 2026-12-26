//
//  ShadowSpreadCornerTests.swift
//  Wave 58 lane L28 (A15.4) - the corners of a shadow with spread (css-backgrounds-3
//  §6.1.1). Fails with `r + spread` in RoundedBox.grown. Kotlin twin: ShadowSpreadCornerTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class ShadowSpreadCornerTests: XCTestCase {

    /// A square box: the 7px ring around it has square corners. It is moved 15px in by its
    /// margins and its shadow by (-2, -3).
    @MainActor
    func testASquareBoxCastsASquareShadow() throws {
        let img = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(Self.DOC).first), height: 100)
        let ink = { (x: Int, y: Int) -> Bool in img.rgb(x, y) != ComposedRaster.white }
        let rows = (0..<100).filter { ink(50, $0) }, columns = (0..<200).filter { ink($0, 40) }
        let top = try XCTUnwrap(rows.first), left = try XCTUnwrap(columns.first)
        XCTAssertTrue(ink(left + 1, top + 1), "the corner at (\(left), \(top)) is cut round")
        XCTAssertEqual(img.rgb(left + 1, top + 1), img.rgb(50, top + 1))
    }

    /// Read from shadows drawn by Chrome 155 on a 100px box.
    func testGrownRadius() {
        func grown(_ r: CGFloat, _ by: CGFloat) -> CGFloat {
            let corner = CGSize(width: r, height: r), box = CGSize(width: 100, height: 100)
            return RoundedBox.grown(r, by: by, coverage: RoundedBox.coverage(corner, box))
        }
        XCTAssertEqual(grown(0, 7), 0)
        XCTAssertEqual(grown(20, 7), 27)
        XCTAssertEqual(grown(50, 60), 110)
        // 5 + 20 * (1 - 0.75^3 * (1 - 0.1^3)) = 16.57: between the 5 of a sharp-ish corner and 25.
        XCTAssertEqual(grown(5, 20), 16.57, accuracy: 0.01)
    }

    func testNegativeSpreadShrinksTheRadius() {
        let box = CGRect(x: 0, y: 0, width: 100, height: 100)
        var radius = BorderRadiusConfig()
        radius.topLeft = BorderRadiusCorner(uniform: 30)
        let shadow = RoundedBox.borderBox(box, radius: radius)
            .inset(EdgeBands(top: 10, right: 10, bottom: 10, left: 10))
        XCTAssertEqual(shadow.topLeft, CGSize(width: 20, height: 20))
        XCTAssertEqual(shadow.topRight, .zero)
    }

    /// css-view-transitions/fractional-box-with-shadow-new, verbatim from wave57-final.
    static let DOC = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-view-transitions__fractional-box-with-shadow-new__0-288","name":"wpt__css-view-transitions__fractional-box-with-shadow-new__0","properties":[{"type":"BoxShadow","data":[{"x":{"px":-2},"y":{"px":-3},"blur":{"px":0},"spread":{"px":7},"c":{"srgb":{"r":0,"g":0.39215686274509803,"b":0},"original":"darkgreen"}}]},{"type":"Width","data":{"type":"length","px":100.125}},{"type":"Height","data":{"type":"length","px":50.875}},{"type":"ViewTransitionName","data":{"type":"named","name":"one"}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":15}},{"type":"MarginRight","data":{"px":15}},{"type":"MarginBottom","data":{"px":15}},{"type":"MarginLeft","data":{"px":15}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"meta":{"role":"ws-after"}},{"id":"wpt__css-view-transitions__fractional-box-with-shadow-new__1-289","name":"wpt__css-view-transitions__fractional-box-with-shadow-new__1","properties":[{"type":"BoxShadow","data":[{"x":{"px":-2},"y":{"px":-3},"blur":{"px":0},"spread":{"px":7},"c":{"srgb":{"r":0,"g":0.39215686274509803,"b":0},"original":"darkgreen"}}]},{"type":"Width","data":{"type":"length","px":100.125}},{"type":"Height","data":{"type":"length","px":50.875}},{"type":"Position","data":"RELATIVE"},{"type":"Left","data":{"px":0.4}},{"type":"ViewTransitionName","data":{"type":"named","name":"two"}},{"type":"Top","data":{"px":0}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":15}},{"type":"MarginRight","data":{"px":15}},{"type":"MarginBottom","data":{"px":15}},{"type":"MarginLeft","data":{"px":15}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}]},{"id":"wpt__css-view-transitions__fractional-box-with-shadow-new__2-290","name":"wpt__css-view-transitions__fractional-box-with-shadow-new__2","properties":[{"type":"Display","data":"NONE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.7137254901960784,"b":0.7568627450980392},"original":{"r":255,"g":182,"b":193}}}],"meta":{"role":"body-root"}}]}
"""#
}
