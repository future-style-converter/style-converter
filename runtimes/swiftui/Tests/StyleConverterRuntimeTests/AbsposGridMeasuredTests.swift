//
//  AbsposGridMeasuredTests.swift
//  Wave 58 (lane L30, 58.26) — the 8x16 px image marks of css-grid/abspos/
//  grid-abspos-staticpos-align-self-img-001 and -justify-self-img-001 of the
//  wave57-final run: one container and its mark each, verbatim. In the
//  reference (and on Compose) the marks stand at the centre and the end.
//
//  MUST FAIL without the fix: staticOffset alone leaves them at the start.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class AbsposGridMeasuredTests: XCTestCase {

    private func plan(_ json: String) throws -> AbsposGridMeasured? {
        let grid = try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components[0]
        var style = StyleBuilder.build(from: grid.properties)
        style.size.boxSizing = SizeApplierMath.effectiveBoxSizing(declared: style.size.boxSizing, wptCaptureMode: true)
        return AbsposGridMeasured.plan(parentStyle: style, containerProperties: grid.properties,
                                       childProperties: try XCTUnwrap(grid.children?.first).properties)
    }

    /// The middle track is 30 px high: 14 px stay free beside the 16-px mark.
    func testTheMarkMovesByItsMeasuredSize() throws {
        XCTAssertEqual(try plan(Self.alignCenter)?.y?.extra(child: 16), 7)
        XCTAssertEqual(try plan(Self.alignEnd)?.y?.extra(child: 16), 14)
        XCTAssertNil(try plan(Self.alignEnd)?.x)
        XCTAssertNotNil(try plan(Self.justifyCenter)?.x)
        XCTAssertNil(try plan(Self.justifyCenter)?.y)
        // At the start edge there is nothing to wait for.
        XCTAssertNil(try plan(Self.alignStart))
    }

    /// The layout moves the child and keeps its size.
    @MainActor
    func testTheLayoutPlacesTheChild() throws {
        let plan = try plan(Self.alignEnd)
        let view = ZStack(alignment: .topLeading) {
            Color.white
            Color.black.frame(width: 8, height: 16).modifier(AbsposGridMeasuredAlign(plan: plan))
        }.frame(width: 40, height: 40)
        let img = try CaptureCanvasMirror.raster(view)
        func dark(_ x: Int, _ y: Int) -> Bool { img.px[(y * img.w + x) * 4] < 100 }
        XCTAssertFalse(dark(4, 13))
        XCTAssertTrue(dark(4, 15))
        XCTAssertTrue(dark(4, 29))
        XCTAssertFalse(dark(4, 31))
    }

    /// wave57-final per-test IR, verbatim components.
    private static let alignCenter = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"abspos__grid-abspos-staticpos-align-self-img-001__0__6-262","name":"abspos__grid-abspos-staticpos-align-self-img-001__0__6","properties":[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"MarginBottom","data":{"px":5}},{"type":"MarginRight","data":{"px":5}},{"type":"Float","data":"LEFT"},{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":40}},{"type":"Width","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":30},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}],"meta":{"role":"ws-after"}},{"id":"abspos__grid-abspos-staticpos-align-self-img-001__0__6__0-263","name":"abspos__grid-abspos-staticpos-align-self-img-001__0__6__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"AlignSelf","data":"CENTER"}],"slot":{"parent":"abspos__grid-abspos-staticpos-align-self-img-001__0__6-262"},"meta":{"sourceTag":"img","attrs":{"src":"css/css-grid/abspos/support/colors-8x16.png"}}}]}
    """#
    private static let alignEnd = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"abspos__grid-abspos-staticpos-align-self-img-001__0__8-266","name":"abspos__grid-abspos-staticpos-align-self-img-001__0__8","properties":[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"MarginBottom","data":{"px":5}},{"type":"MarginRight","data":{"px":5}},{"type":"Float","data":"LEFT"},{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":40}},{"type":"Width","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":30},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}],"meta":{"role":"ws-after"}},{"id":"abspos__grid-abspos-staticpos-align-self-img-001__0__8__0-267","name":"abspos__grid-abspos-staticpos-align-self-img-001__0__8__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"AlignSelf","data":"END"}],"slot":{"parent":"abspos__grid-abspos-staticpos-align-self-img-001__0__8-266"},"meta":{"sourceTag":"img","attrs":{"src":"css/css-grid/abspos/support/colors-8x16.png"}}}]}
    """#
    private static let justifyCenter = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"abspos__grid-abspos-staticpos-justify-self-img-001__0__6-1090","name":"abspos__grid-abspos-staticpos-justify-self-img-001__0__6","properties":[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"MarginBottom","data":{"px":5}},{"type":"MarginRight","data":{"px":5}},{"type":"Float","data":"LEFT"},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":40}},{"type":"Height","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":3},{"px":14},{"px":3}]},{"type":"GridTemplateColumns","data":[{"px":2},{"px":30},{"px":2}]}],"meta":{"role":"ws-after"}},{"id":"abspos__grid-abspos-staticpos-justify-self-img-001__0__6__0-1091","name":"abspos__grid-abspos-staticpos-justify-self-img-001__0__6__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"JustifySelf","data":{"type":"center"}}],"slot":{"parent":"abspos__grid-abspos-staticpos-justify-self-img-001__0__6-1090"},"meta":{"sourceTag":"img","attrs":{"src":"css/css-grid/abspos/support/colors-8x16.png"}}}]}
    """#
    private static let alignStart = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"abspos__grid-abspos-staticpos-align-self-img-001__0__7-264","name":"abspos__grid-abspos-staticpos-align-self-img-001__0__7","properties":[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"MarginBottom","data":{"px":5}},{"type":"MarginRight","data":{"px":5}},{"type":"Float","data":"LEFT"},{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":40}},{"type":"Width","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":30},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}],"meta":{"role":"ws-after"}},{"id":"abspos__grid-abspos-staticpos-align-self-img-001__0__7__0-265","name":"abspos__grid-abspos-staticpos-align-self-img-001__0__7__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"AlignSelf","data":"START"}],"slot":{"parent":"abspos__grid-abspos-staticpos-align-self-img-001__0__7-264"},"meta":{"sourceTag":"img","attrs":{"src":"css/css-grid/abspos/support/colors-8x16.png"}}}]}
    """#
}
