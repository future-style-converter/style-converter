//
//  NegativeBlockMarginRasterTests.swift
//  Wave 58 — a negative top or bottom margin takes room away from the box
//  (MarginApplier). A page of wave57-final, verbatim, drawn through
//  ComponentRenderer; the expected box is Chrome's. The table cells of the
//  family are in TableCaptionWrapperRasterTests, the page's own roots in
//  ComposedRootStackTests. Kotlin twin: NegativeBlockMarginTest.
//

import XCTest
@testable import StyleConverterRuntime

final class NegativeBlockMarginRasterTests: XCTestCase {

    /// css-cascade/unset-val-001: a red square, its green underlay, a transparent box.
    private let unsetVal001 = #"""
        {"id":"wpt__css-cascade__unset-val-001__1-188","name":"wpt__css-cascade__unset-val-001__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},
        {"id":"unset-val-001__1__0-189","name":"unset-val-001__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"MarginBottom","data":{"px":-100}}],"slot":{"parent":"wpt__css-cascade__unset-val-001__1-188"},"meta":{"role":"ws-after"}},
        {"id":"unset-val-001__1__1-190","name":"unset-val-001__1__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Color","data":{"original":"unset"}},{"type":"BackgroundColor","data":{"original":"unset"}},{"type":"FontSize","data":{"px":40,"original":{"type":"length","px":40}}},{"type":"TextAlign","data":"CENTER"}],"slot":{"parent":"wpt__css-cascade__unset-val-001__1-188"},"text":"XX"}
    """#

    private func isRed(_ r: UInt8, _ g: UInt8, _ b: UInt8) -> Bool { r > 180 && g < 80 && b < 80 }

    @MainActor
    func testANegativeBottomMarginSlidesTheFollowerOverTheBox() throws {
        // `margin-bottom: -100px` used to push the underlay itself 100 px down.
        XCTAssertEqual(try VerticalDocRaster.box(unsetVal001, isRed), .zero)
        XCTAssertEqual(try VerticalDocRaster.box(unsetVal001, VerticalDocRaster.isGreen),
                       CGRect(x: 0, y: 0, width: 100, height: 100))
    }

    @MainActor
    func testTheFollowersMoveUpWithTheBox() throws {
        // The same page with the pull at the top of the second box, and a third
        // one below: it starts where the pulled box ends, 100 px down.
        let third = unsetVal001
            .replacingOccurrences(of: #"{"type":"MarginBottom","data":{"px":-100}}"#,
                                  with: #"{"type":"MarginTop","data":{"px":0}}"#)
            .replacingOccurrences(of: #"{"type":"Color","data":{"original":"unset"}}"#,
                                  with: #"{"type":"MarginTop","data":{"px":-100}}"#)
            + ##",{"id":"z","name":"z","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"wpt__css-cascade__unset-val-001__1-188"}}"##
        XCTAssertEqual(try VerticalDocRaster.box(third, VerticalDocRaster.isBlue),
                       CGRect(x: 0, y: 100, width: 100, height: 20))
    }
}
