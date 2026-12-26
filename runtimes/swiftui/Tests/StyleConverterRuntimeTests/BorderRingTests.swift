//
//  BorderRingTests.swift
//  Wave 58 lane L28 (A2.8, A2.9) - borders as rings with mitred corners, drawn. Every
//  test here fails when BorderRingPlan.handles returns false. Kotlin twin:
//  BorderRingPlanTest.kt.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class BorderRingTests: XCTestCase {

    /// `inset green`, 5px: dark at the top and left, light at the bottom and right, and the
    /// two meet on the diagonal of the bottom left corner.
    @MainActor
    func testInsetBorderHasMitredCorners() throws {
        let roots = try ComposedRaster.roots(Self.CURRENT_COLOR)
        let img = try ComposedRaster(try XCTUnwrap(roots.first { $0.name.hasSuffix("currentcolor__1") }), height: 80)
        let bottom = try XCTUnwrap((0..<80).last { img.rgb(2, $0) != ComposedRaster.white })
        func isDark(_ x: Int, _ y: Int) -> Bool { img.rgb(x, y)[1] < 100 }
        XCTAssertTrue(isDark(100, 2))
        XCTAssertFalse(isDark(100, bottom - 2))
        // Bottom left corner, 5 x 5: above the diagonal the left side, below it the bottom.
        XCTAssertTrue(isDark(1, bottom - 3), "left side")
        XCTAssertFalse(isDark(3, bottom - 1), "bottom side")
    }

    /// `double`, 10px, 50% radius: both lines follow the circle and the corner stays empty.
    @MainActor
    func testRoundDoubleBorder() throws {
        let root = try XCTUnwrap(ComposedRaster.roots(Self.ROUND_DOUBLE).last)
        let img = try ComposedRaster(root, height: 320)
        // On the 45 degree line of the 150px circle, distance d from its edge.
        func at(_ d: Double) -> [Int] {
            let p = Int(150 - (150 - d) / 2.0.squareRoot())
            return img.rgb(p, p)
        }
        XCTAssertEqual(img.rgb(5, 5), ComposedRaster.white)
        XCTAssertLessThan(at(1.5)[1], 80, "outer line")
        XCTAssertGreaterThan(at(5)[1], 180, "the gap shows the page")
        XCTAssertLessThan(at(8.5)[1], 80, "inner line")
        XCTAssertEqual(at(20), ComposedRaster.green)
    }

    func testDoubleLinesAndGrooveHalves() {
        func pieces(_ w: CGFloat, _ style: BorderStyleValue, rounded: Bool) -> [RingPiece] {
            let edge = BorderRingPlan.Edge(width: w, style: style, color: .red)
            return BorderRingPlan.pieces([edge, edge, edge, edge], rounded: rounded)
        }
        func lines(_ w: CGFloat) -> [CGFloat] {
            pieces(w, .double, rounded: false).map { $0.inner.top - $0.outer.top }
        }
        // As Chrome 155 draws them.
        XCTAssertEqual(lines(2), [2])
        XCTAssertEqual(lines(3), [1, 1])
        XCTAssertEqual(lines(5), [2, 2])
        XCTAssertEqual(lines(7), [2, 2])
        XCTAssertEqual(lines(8), [3, 3])
        // The odd pixel of a groove: outside at the top and left of a square box, else inside.
        func outerHalves(_ rounded: Bool) -> [CGFloat] {
            pieces(5, .groove, rounded: rounded).filter { $0.outer == EdgeBands() }.map(\.inner.top)
        }
        XCTAssertEqual(outerHalves(false), [3, 2, 2, 3])
        XCTAssertEqual(outerHalves(true), [2, 2, 2, 2])
    }

    func testAThickSideStopsWhereItsCornerLinesMeet() {
        let widths = EdgeBands(top: 40, right: 30, bottom: 0, left: 30)
        let top = RingPiece(color: .red, outer: EdgeBands(), inner: widths, side: .top)
        let cut = BorderRingPlan.mitre(top, widths: widths, in: CGSize(width: 60, height: 80))
        XCTAssertEqual(cut[2], CGPoint(x: 30, y: 40))
    }

    func testTheStrokesKeepWhatTheyPaintRight() {
        func all(_ style: BorderStyleValue) -> AllBordersConfig {
            let s = BorderSideConfig(width: 2, color: .red, style: style)
            return AllBordersConfig(top: s, end: s, bottom: s, start: s)
        }
        XCTAssertFalse(BorderRingPlan.handles(all(.solid), rounded: false))
        XCTAssertFalse(BorderRingPlan.handles(all(.dashed), rounded: true))
        var two = all(.solid)
        two.top.color = .blue
        XCTAssertTrue(BorderRingPlan.handles(two, rounded: false))
        XCTAssertFalse(BorderRingPlan.handles(AllBordersConfig(), rounded: true))
    }

    /// css-color/border-color-currentcolor and css-backgrounds/background-attachment-local/
    /// attachment-local-clipping-color-4, verbatim from wave57-final.
    static let CURRENT_COLOR = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-color__border-color-currentcolor__0-087","name":"wpt__css-color__border-color-currentcolor__0","properties":[],"text":"Test passes if all the border colors are green","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-color__border-color-currentcolor__1-088","name":"wpt__css-color__border-color-currentcolor__1","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopColor","data":{"original":"currentColor"}},{"type":"BorderRightColor","data":{"original":"currentColor"}},{"type":"BorderBottomColor","data":{"original":"currentColor"}},{"type":"BorderLeftColor","data":{"original":"currentColor"}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"MarginBottom","data":{"px":2}},{"type":"BorderTopStyle","data":"INSET"},{"type":"BorderRightStyle","data":"INSET"},{"type":"BorderBottomStyle","data":"INSET"},{"type":"BorderLeftStyle","data":"INSET"}],"text":"inset","meta":{"role":"ws-after"}},{"id":"wpt__css-color__border-color-currentcolor__2-089","name":"wpt__css-color__border-color-currentcolor__2","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopColor","data":{"original":"currentColor"}},{"type":"BorderRightColor","data":{"original":"currentColor"}},{"type":"BorderBottomColor","data":{"original":"currentColor"}},{"type":"BorderLeftColor","data":{"original":"currentColor"}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"MarginBottom","data":{"px":2}},{"type":"BorderTopStyle","data":"OUTSET"},{"type":"BorderRightStyle","data":"OUTSET"},{"type":"BorderBottomStyle","data":"OUTSET"},{"type":"BorderLeftStyle","data":"OUTSET"}],"text":"outset","meta":{"role":"ws-after"}},{"id":"wpt__css-color__border-color-currentcolor__3-090","name":"wpt__css-color__border-color-currentcolor__3","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopColor","data":{"original":"currentColor"}},{"type":"BorderRightColor","data":{"original":"currentColor"}},{"type":"BorderBottomColor","data":{"original":"currentColor"}},{"type":"BorderLeftColor","data":{"original":"currentColor"}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"MarginBottom","data":{"px":2}},{"type":"BorderTopStyle","data":"RIDGE"},{"type":"BorderRightStyle","data":"RIDGE"},{"type":"BorderBottomStyle","data":"RIDGE"},{"type":"BorderLeftStyle","data":"RIDGE"}],"text":"ridge","meta":{"role":"ws-after"}},{"id":"wpt__css-color__border-color-currentcolor__4-091","name":"wpt__css-color__border-color-currentcolor__4","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopColor","data":{"original":"currentColor"}},{"type":"BorderRightColor","data":{"original":"currentColor"}},{"type":"BorderBottomColor","data":{"original":"currentColor"}},{"type":"BorderLeftColor","data":{"original":"currentColor"}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"MarginBottom","data":{"px":2}},{"type":"BorderTopStyle","data":"GROOVE"},{"type":"BorderRightStyle","data":"GROOVE"},{"type":"BorderBottomStyle","data":"GROOVE"},{"type":"BorderLeftStyle","data":"GROOVE"}],"text":"groove"}]}
"""#
    static let ROUND_DOUBLE = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-4__0-049","name":"wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-4__0","properties":[{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"PaddingTop","data":{"px":40}},{"type":"PaddingRight","data":{"px":40}},{"type":"PaddingBottom","data":{"px":40}},{"type":"PaddingLeft","data":{"px":40}},{"type":"BorderTopWidth","data":{"px":10}},{"type":"BorderRightWidth","data":{"px":10}},{"type":"BorderBottomWidth","data":{"px":10}},{"type":"BorderLeftWidth","data":{"px":10}},{"type":"BorderTopStyle","data":"DOUBLE"},{"type":"BorderRightStyle","data":"DOUBLE"},{"type":"BorderBottomStyle","data":"DOUBLE"},{"type":"BorderLeftStyle","data":"DOUBLE"},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderTopLeftRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderTopRightRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderBottomRightRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderBottomLeftRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BackgroundAttachment","data":[{"type":"local"}]},{"type":"BackgroundOrigin","data":[{"type":"border-box"}]},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}]},{"id":"background-attachment-local__attachment-local-clipping-color-4__0__0-050","name":"background-attachment-local__attachment-local-clipping-color-4__0__0","properties":[{"type":"Height","data":{"type":"length","px":500}}],"slot":{"parent":"wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-4__0-049"}},{"id":"background-attachment-local__attachment-local-clipping-color-4__0__0__0-051","name":"background-attachment-local__attachment-local-clipping-color-4__0__0__0","properties":[{"type":"MarginTop","data":{"px":20}}],"slot":{"parent":"background-attachment-local__attachment-local-clipping-color-4__0__0-050"},"text":"Test","meta":{"sourceTag":"p"}}]}
"""#
}
