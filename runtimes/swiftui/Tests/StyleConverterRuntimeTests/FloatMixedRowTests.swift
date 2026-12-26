//
//  FloatMixedRowTests.swift
//  Left and right floats beside each other, and the edge of a lone float in a
//  right-to-left block (CSS 2.1 §9.5.1; twins of FloatMixedRowTest.kt, FloatAlignmentTest.kt).
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class FloatMixedRowTests: XCTestCase {
    private func fact(_ side: String, width: IRValue = .object(["type": .string("length"), "px": .double(50)])) -> FloatRowPacking.ChildFacts {
        let props = [IRProperty(type: "Float", data: .string(side)), IRProperty(type: "Width", data: width)]
        var fact = FloatRowPacking.facts(from: props, hasChildren: false)
        fact.fixedWidth = FloatRowPacking.hasFixedWidth(props)
        fact.relativeWidth = !fact.fixedWidth
        return fact
    }

    private func joined(_ facts: [FloatRowPacking.ChildFacts]) -> [FloatRowPacking.Segment] {
        FloatMixedRow.joined(FloatRowPacking.segment(facts), facts: facts)
    }

    // css-contain/contain-inline-size-bfc-floats-001: right, left, right, then a block.
    func testFloatsOfBothSidesAreOneRun() {
        let run = joined([fact("RIGHT"), fact("LEFT"), fact("RIGHT"), fact("NONE")])
        XCTAssertEqual(run.map(\.indices), [[0, 1, 2], [3]])
        XCTAssertEqual(run[0].rights, [0, 2])
        XCTAssertEqual(joined([fact("LEFT"), fact("LEFT")])[0].rights, [])
        // 30% needs the containing block, which a run does not hand on.
        let third = fact("RIGHT", width: .object(["type": .string("percentage"), "value": .double(30)]))
        XCTAssertEqual(joined([fact("LEFT"), third]).count, 2)
    }

    /// CSS2/floats-clear/adjoining-float-nested-forced-clearance-002: a box two levels down clears the left float
    /// (10 px high) and stands beside the right one (20 px); one row for both would push it below the right one too.
    func testABoxThatClearsOneSideKeepsTheFloatsBeforeItApart() throws {
        let document = try JSONDecoder().decode(IRDocument.self, from: Data(Self.clearsLeft.utf8))
        let children = try XCTUnwrap(document.components.first?.children)
        XCTAssertEqual(children.map(FloatMixedRow.clearing), [.none, .none, .oneSide])
        var behind = fact("NONE")
        behind.clearing = .oneSide
        XCTAssertEqual(joined([fact("LEFT"), fact("RIGHT"), behind]).count, 3)
        // The page header: what follows clears both, so one row is right.
        behind.clearing = .both
        XCTAssertEqual(joined([fact("LEFT"), fact("RIGHT"), behind])[0].rights, [1])
        // A float that clears stands below the other one.
        var float = fact("RIGHT")
        float.clearing = .both
        XCTAssertEqual(joined([fact("LEFT"), float]).count, 2)
    }

    private static let clearsLeft = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-002__1-180","name":"wpt__CSS2__floats-clear__adjoining-float-nested-forced-clearance-002__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}]},{"id":"floats-clear__adjoining-float-nested-forced-clearance-002__1__0-181","name":"floats-clear__adjoining-float-nested-forced-clearance-002__1__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":25}},{"type":"Height","data":{"type":"length","px":10}}],"slot":{"parent":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-002__1-180"},"meta":{"role":"ws-after"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-002__1__1-182","name":"floats-clear__adjoining-float-nested-forced-clearance-002__1__1","properties":[{"type":"Float","data":"RIGHT"},{"type":"Width","data":{"type":"length","px":25}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-002__1-180"},"meta":{"role":"ws-after"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2-183","name":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2","properties":[],"slot":{"parent":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-002__1-180"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0-184","name":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0","properties":[{"type":"Clear","data":"LEFT"}],"slot":{"parent":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2-183"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0-185","name":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0","properties":[],"slot":{"parent":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0-184"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0__0-186","name":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0__0","properties":[{"type":"MarginBottom","data":{"px":40}},{"type":"MarginTop","data":{"px":-20}}],"slot":{"parent":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0-185"},"meta":{"role":"ws-after"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0__1-187","name":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0__1","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":25}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0-185"},"meta":{"role":"ws-after"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0__2-188","name":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0__2","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":60}},{"type":"Height","data":{"type":"length","px":80}},{"type":"MarginTop","data":{"px":-30}}],"slot":{"parent":"floats-clear__adjoining-float-nested-forced-clearance-002__1__2__0__0-185"}}]}
    """#

    func testEachFloatGoesToItsOwnEdgeAndBelowWhenTheLineIsFull() {
        func at(_ line: Double?) -> FloatRowPacking.RunLayout {
            FloatMixedRow.layout(right: [true, false, true], widths: [60, 70, 80], heights: [40, 30, 40], line: line, strutPx: 0)
        }
        XCTAssertEqual(at(300), FloatRowPacking.RunLayout(x: [240, 0, 160], y: [0, 0, 0], width: 300, height: 40))
        XCTAssertEqual(at(200), FloatRowPacking.RunLayout(x: [140, 0, 120], y: [0, 0, 40], width: 200, height: 80))
        XCTAssertEqual(at(nil).width, 210)
    }

    func testLeftAndRightStayPhysicalInARightToLeftBlock() {
        XCTAssertEqual(FloatSide.alignment(.right, rtl: false), .topTrailing)
        XCTAssertNil(FloatSide.alignment(.left, rtl: false))
        XCTAssertNil(FloatSide.alignment(.right, rtl: true))
        XCTAssertEqual(FloatSide.alignment(.left, rtl: true), .topTrailing)
        // The logical ones turn with the block.
        XCTAssertEqual(FloatSide.alignment(.inlineEnd, rtl: true), .topTrailing)
        XCTAssertNil(FloatSide.alignment(.inlineStart, rtl: true))
    }
}
