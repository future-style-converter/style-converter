//
//  LiftedBoxStartTests.swift
//  Wave 58 (lane L1): a nested box keeps its browser margin and its static x when it is lifted.
//  Twin: Compose LiftedBoxStartTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class LiftedBoxStartTests: XCTestCase {

    private let cellBody = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"wpt__css2__css21-errata__s-11-1-1b-005__0-006","name":"wpt__CSS2__css21-errata__s-11-1-1b-005__0","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Display","data":"TABLE"},{"type":"BorderSpacing","data":{"type":"single","px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"MarginTop","data":{"px":40}},{"type":"MarginRight","data":{"px":8}},{"type":"MarginBottom","data":{"px":8}},{"type":"MarginLeft","data":{"px":8}}],"meta":{"role":"body-root"}},
    {"id":"wpt__css2__css21-errata__s-11-1-1b-005__1-007","name":"wpt__CSS2__css21-errata__s-11-1-1b-005__1","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":20}},{"type":"MarginTop","data":{"px":-15}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}]},
    {"id":"css21-errata__s-11-1-1b-005__0-008","name":"css21-errata__s-11-1-1b-005__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}}],"slot":{"parent":"wpt__css2__css21-errata__s-11-1-1b-005__1-007"},"text":"Test passes if there is a black square below.","meta":{"sourceTag":"p"}}
    ]}
    """#

    private func lifted(_ doc: String) throws -> IRComponent {
        let boxes = FixedHoist.split(roots: PagePlacement.rewrite(try ComposedRaster.roots(doc))).hoisted
        XCTAssertEqual(boxes.count, 1)
        return try XCTUnwrap(boxes.first)
    }

    private func px(_ c: IRComponent, _ type: String) -> CGFloat? {
        ValueExtractors.extractPx(c.properties.last { $0.type == type }?.data)
    }

    func testTheParagraphStartsAtTheCellsContentEdgeAndOneEmLower() throws {
        let p = try lifted(cellBody)
        XCTAssertEqual(px(p, "MarginTop"), 16)
        // The table's margin; the cell has none (CSS 2.1 §8.3).
        XCTAssertEqual(px(p, "Left"), 8)
    }

    func testDeclaredValuesWin() throws {
        let position = #"{"type":"Position","data":"ABSOLUTE"}"#
        let more = #",{"type":"MarginTop","data":{"px":3}},{"type":"Right","data":{"px":5}}"#
        let p = try lifted(cellBody.replacingOccurrences(of: position, with: position + more))
        XCTAssertEqual(px(p, "MarginTop"), 3)
        XCTAssertNil(px(p, "Left"))
    }

    func testAnAncestorWhoseContentEdgeIsNotKnownLeavesTheBoxAtThePagesEdge() throws {
        let flex = cellBody.replacingOccurrences(of: #""TABLE""#, with: #""FLEX""#)
        XCTAssertNil(px(try lifted(flex), "Left"))
    }
}
