//
//  BorderWidthSnapTests.swift
//  Wave 58 lane L28 (A2.14) - a border is a whole number of pixels (css-backgrounds-3
//  §3.3). Fails without `snapWidth`. Kotlin twin: BorderWidthSnapTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class BorderWidthSnapTests: XCTestCase {

    /// 49.75px paints 49px: the padding box, and the red page behind it, is 2px high.
    @MainActor
    func testFortyNineAndThreeQuartersIsFortyNine() throws {
        let box = try XCTUnwrap(ComposedRaster.roots(Self.DOC).last?.children?.first)
        let sides = try XCTUnwrap(BorderSideExtractor.extract(from: box.properties))
        XCTAssertEqual(sides.top.width, 49)
        XCTAssertEqual(sides.bottom.width, 49)
    }

    func testHairlineKeepsOnePixel() {
        let snapped = [0.2, 1.9, 2.5, 3, 0].map { (w: CGFloat) -> CGFloat? in
            BorderSideExtractor.snapWidth(BorderSideConfig(width: w, color: nil, style: .solid)).width
        }
        XCTAssertEqual(snapped, [1, 1, 2, 3, 0])
    }

    /// css-backgrounds/background-clip-padding-box-001, verbatim from wave57-final.
    static let DOC = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-backgrounds__background-clip-padding-box-001__0-136","name":"wpt__css-backgrounds__background-clip-padding-box-001__0","properties":[],"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-backgrounds__background-clip-padding-box-001__1-137","name":"wpt__css-backgrounds__background-clip-padding-box-001__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"background-clip-padding-box-001__1__0-138","name":"background-clip-padding-box-001__1__0","properties":[{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BorderTopWidth","data":{"px":49.75}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomWidth","data":{"px":49.75}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BackgroundClip","data":["PADDING_BOX"]}],"slot":{"parent":"wpt__css-backgrounds__background-clip-padding-box-001__1-137"}}]}
"""#
}
