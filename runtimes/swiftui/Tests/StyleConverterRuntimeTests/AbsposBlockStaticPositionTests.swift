//
//  AbsposBlockStaticPositionTests.swift
//  StyleConverterRuntimeTests — wave 58 (lane L26).
//
//  css-position-3 §4.1: an absolute child without insets stands at the corner of
//  its parent's CONTENT box. The grid is the third of css-grid/abspos/
//  descendant-static-position-003: the item has border-left 2 and padding-left 1.
//  Fails without the AbsposBlockStaticPosition call in ComponentRenderer.swift.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class AbsposBlockStaticPositionTests: XCTestCase {

    private let grid = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-grid__abspos__descendant-static-position-003__3-069","name":"wpt__css-grid__abspos__descendant-static-position-003__3","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Display","data":"GRID"},{"type":"GridTemplateRows","data":[{"px":40}]},{"type":"GridTemplateColumns","data":[{"px":43}]},{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":3}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"Width","data":{"type":"length","px":100}},{"type":"JustifyContent","data":"END"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":4}},{"type":"PaddingBottom","data":{"px":6}},{"type":"PaddingLeft","data":{"px":1}}],"meta":{"role":"ws-after"}},
        {"id":"abspos__descendant-static-position-003__2__0-070","name":"abspos__descendant-static-position-003__2__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BackgroundClip","data":["CONTENT_BOX"]},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"wpt__css-grid__abspos__descendant-static-position-003__3-069"}},
        {"id":"abspos__descendant-static-position-003__2__0__0-071","name":"abspos__descendant-static-position-003__2__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"GridColumnStart","data":{"type":"number","number":1}},{"type":"GridColumnEnd","data":{"type":"number","number":2}}],"slot":{"parent":"abspos__descendant-static-position-003__2__0-070"}},
        {"id":"abspos__descendant-static-position-003__2__0__0__0-072","name":"abspos__descendant-static-position-003__2__0__0__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"abspos__descendant-static-position-003__2__0__0-071"},"meta":{"role":"ws-after"}},
        {"id":"abspos__descendant-static-position-003__2__0__0__1-073","name":"abspos__descendant-static-position-003__2__0__0__1","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"grey"}}],"slot":{"parent":"abspos__descendant-static-position-003__2__0__0-071"}}
        ]}
        """#

    @MainActor func testTheChildStandsInsideThePadding() throws {
        let page = try ComposedRaster(try ComposedRaster.roots(grid)[0], height: 80)
        // The item starts at 61: border 61...62, padding 63, content 64.
        XCTAssertEqual(page.span(ComposedRaster.green, row: 20), 64...83)
        XCTAssertNil(page.span(ComposedRaster.red, row: 20))
    }

    private func shift(_ parent: String, _ child: String = "", text: String = "") throws -> CGSize {
        let doc = """
            {"irVersion":2,"minReaderVersion":2,"components":[
            {"id":"p","name":"p","properties":[{"type":"PaddingLeft","data":{"px":3}},
            {"type":"PaddingRight","data":{"px":5}},{"type":"PaddingTop","data":{"px":7}}\(parent)]\(text)},
            {"id":"c","name":"c","properties":[{"type":"Position","data":"ABSOLUTE"}\(child)],"slot":{"parent":"p"}}]}
            """
        let root = try ComposedRaster.roots(doc)[0]
        let child = try XCTUnwrap(root.children?.first)
        return AbsposBlockStaticPosition.staticOffset(parent: root, style: StyleBuilder.build(from: root.properties),
                                                      properties: root.properties, child: child)
    }

    func testEachAxisIsShiftedOnlyWithoutAnInset() throws {
        XCTAssertEqual(try shift(""), CGSize(width: 3, height: 7))
        XCTAssertEqual(try shift("", #",{"type":"Left","data":{"px":0}}"#), CGSize(width: 0, height: 7))
        XCTAssertEqual(try shift("", #",{"type":"InsetBlockEnd","data":{"px":0}}"#), CGSize(width: 3, height: 0))
        XCTAssertEqual(try shift("", #",{"type":"Top","data":"auto"}"#), CGSize(width: 3, height: 7))
    }

    func testRightToLeftComesInFromTheRight() throws {
        XCTAssertEqual(try shift(#",{"type":"Direction","data":"RTL"}"#).width, -5)
    }

    /// Wave 62: a box in front of the words stands where the first line starts; behind them it does not.
    func testABoxInFrontOfTheWords() throws {
        let front = #","text":"Line 1","meta":{"runs":[{"child":"c"},{"text":"Line 1"}]}"#
        let behind = #","text":"Line 1","meta":{"runs":[{"text":"Line 1"},{"child":"c"}]}"#
        let centred = #",{"type":"TextAlign","data":"CENTER"}"#
        XCTAssertEqual(try shift("", text: front), CGSize(width: 3, height: 7))
        XCTAssertEqual(try shift(centred, text: front), CGSize(width: 3, height: 7))
        XCTAssertEqual(try shift("", text: behind), .zero)
    }

    func testParentsWithRulesOfTheirOwnAreLeftAlone() throws {
        for display in ["FLEX", "GRID", "INLINE", "TABLE"] {
            XCTAssertEqual(try shift(#",{"type":"Display","data":"\#(display)"}"#), .zero, display)
        }
        XCTAssertEqual(try shift("", text: #","text":"Line 1""#), .zero)
        XCTAssertEqual(try shift("", text: #","meta":{"sourceTag":"span"}"#), .zero)
    }
}
