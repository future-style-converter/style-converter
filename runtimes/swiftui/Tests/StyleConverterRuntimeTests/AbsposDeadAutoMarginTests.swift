//
//  AbsposDeadAutoMarginTests.swift
//  StyleConverterRuntimeTests — wave 58 (lane L26).
//
//  css-position-3 §4: an auto margin beside an auto inset is 0. The boxes are
//  the ninth and the sixth of css-flexbox/abspos/flex-abspos-staticpos-margin-001:
//  a 6x8 teal box without insets, `margin-left: auto` and `margin-top: auto`.
//  Fails without the AbsposDeadAutoMargin call in ComponentRenderer.swift.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class AbsposDeadAutoMarginTests: XCTestCase {

    private let leftAuto = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"abspos__flex-abspos-staticpos-margin-001__0__9-152","name":"abspos__flex-abspos-staticpos-margin-001__0__9","properties":[{"type":"Display","data":"FLEX"},{"type":"FlexDirection","data":"ROW"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"MarginBottom","data":{"px":5}},{"type":"MarginRight","data":{"px":10}},{"type":"Float","data":"LEFT"},{"type":"Height","data":{"type":"length","px":14}},{"type":"Width","data":{"type":"length","px":20}}],"meta":{"role":"ws-after"}},
        {"id":"abspos__flex-abspos-staticpos-margin-001__0__9__0-153","name":"abspos__flex-abspos-staticpos-margin-001__0__9__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}},{"type":"MarginLeft","data":"auto"}],"slot":{"parent":"abspos__flex-abspos-staticpos-margin-001__0__9-152"}}
        ]}
        """#

    private let topAuto = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"abspos__flex-abspos-staticpos-margin-001__0__6-146","name":"abspos__flex-abspos-staticpos-margin-001__0__6","properties":[{"type":"Display","data":"FLEX"},{"type":"FlexDirection","data":"ROW"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"MarginBottom","data":{"px":5}},{"type":"MarginRight","data":{"px":10}},{"type":"Float","data":"LEFT"},{"type":"Height","data":{"type":"length","px":14}},{"type":"Width","data":{"type":"length","px":20}}],"meta":{"role":"ws-after"}},
        {"id":"abspos__flex-abspos-staticpos-margin-001__0__6__0-147","name":"abspos__flex-abspos-staticpos-margin-001__0__6__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}},{"type":"MarginTop","data":"auto"}],"slot":{"parent":"abspos__flex-abspos-staticpos-margin-001__0__6-146"}}
        ]}
        """#

    private let teal = [0, 128, 128]

    @MainActor func testTheBoxStaysAtItsStaticPosition() throws {
        // Border 1 + padding 2 from the left, border 1 + padding 1 from the top.
        let left = try ComposedRaster(try ComposedRaster.roots(leftAuto)[0], height: 60)
        XCTAssertEqual(left.span(teal, row: 5), 3...10)
        let top = try ComposedRaster(try ComposedRaster.roots(topAuto)[0], height: 60)
        XCTAssertEqual(top.span(teal, column: 5), 2...7)
    }

    private func zeroed(_ props: String) throws -> MarginConfig? {
        let list = try JSONDecoder().decode([IRProperty].self, from: Data(props.utf8))
        let style = StyleBuilder.build(from: list)
        return AbsposDeadAutoMargin.zeroed(style.spacing.margin, size: style.size, properties: list)
    }

    func testAnAxisWithBothInsetsAndASizeKeepsItsAutoMargins() throws {
        // Horizontal is solvable (left, width, right), vertical is not (no height).
        let m = try zeroed("""
            [{"type":"Left","data":{"px":0}},{"type":"InsetInlineEnd","data":{"px":0}},
             {"type":"Top","data":{"px":0}},{"type":"Bottom","data":{"px":0}},
             {"type":"Width","data":{"type":"length","px":100}},
             {"type":"MarginLeft","data":"auto"},{"type":"MarginRight","data":"auto"},
             {"type":"MarginTop","data":"auto"},{"type":"MarginBottom","data":{"px":7}}]
            """)
        XCTAssertEqual(m?.left, .auto)
        XCTAssertEqual(m?.right, .auto)
        XCTAssertEqual(m?.top, .exact(px: 0))
        XCTAssertEqual(m?.bottom, .exact(px: 7))
    }

    func testAnInsetThatSaysAutoIsNoInset() throws {
        let m = try zeroed("""
            [{"type":"Left","data":"auto"},{"type":"Right","data":{"px":0}},
             {"type":"Width","data":{"type":"length","px":100}},{"type":"MarginLeft","data":"auto"}]
            """)
        XCTAssertEqual(m?.left, .exact(px: 0))
    }
}
