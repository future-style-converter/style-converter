//
//  BlockFillMarginsTests.swift
//  Wave 57 lane L11 (U4) — an auto-width block leaves room for its own left and
//  right margins (CSS 2.1 §10.3.3).
//

import XCTest
@testable import StyleConverterRuntime

final class BlockFillMarginsTests: XCTestCase {

    /// selectors/has-style-sharing-001, the first bar, verbatim (wave57-open):
    /// 1em margins and padding around a pink 1em square, no width.
    private let bar = #"""
        {"id":"wpt__selectors__has-style-sharing-001__0-181","name":"wpt__selectors__has-style-sharing-001__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"PaddingTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"PaddingRight","data":{"original":{"v":1,"u":"EM"}}},{"type":"PaddingBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"PaddingLeft","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"original":{"v":1,"u":"EM"}}}],"meta":{"role":"ws-after"}},
        {"id":"has-style-sharing-001__0__0-182","name":"has-style-sharing-001__0__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","original":{"v":1,"u":"EM"}}},{"type":"Height","data":{"type":"length","original":{"v":1,"u":"EM"}}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.7529411764705882,"b":0.796078431372549},"original":"pink"}}],"slot":{"parent":"wpt__selectors__has-style-sharing-001__0-181"},"meta":{"sourceTag":"span"}}
    """#

    @MainActor
    func testTheBarEndsOneMarginBeforeItsContainer() throws {
        // Reference: green from x 32 to 357 on a page that starts at 16, i.e. 326 px wide at 16.
        XCTAssertEqual(try VerticalDocRaster.box(bar, side: 420, VerticalDocRaster.isGreen),
                       CGRect(x: 16, y: 16, width: 326, height: 52))
    }

    func testEveryKindOfMargin() {
        let context = SpacingContext()                                   // 16 px font
        func width(_ left: LengthValue, _ right: LengthValue) -> CGFloat {
            BlockFillMargins.borderBoxWidth(containingWidth: 200,
                                            margin: MarginConfig(right: right, left: left), context: context)
        }
        XCTAssertEqual(width(.exact(px: 10), .exact(px: 30)), 160)
        XCTAssertEqual(width(.relative(value: 1, unit: .em, pxFallback: nil), .exact(px: 0)), 184)
        XCTAssertEqual(width(.relative(value: 10, unit: .percent, pxFallback: nil), .exact(px: 0)), 180)
        XCTAssertEqual(width(.auto, .auto), 200)                         // §10.3.3: auto margins are 0 here
        XCTAssertEqual(width(.exact(px: -100), .exact(px: 0)), 300)      // absolute-tables-010's wrapper
        XCTAssertEqual(width(.exact(px: 150), .exact(px: 150)), 0)       // never negative
        XCTAssertEqual(BlockFillMargins.borderBoxWidth(containingWidth: 200, margin: nil, context: context), 200)
    }
}
