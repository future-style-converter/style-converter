//
//  FloatClearedStackTests.swift
//  Wave 58 (L33 U2) — floats that also clear, then an auto-width formatting
//  context (CSS 2.1 §9.5, §9.5.2). The literal is the wave57-final document of
//  CSS2/floats-clear/floats-bfc-003 verbatim, ids shortened to c0…c7 as in
//  FloatClearanceWireTests. Twin: FloatClearedStackTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class FloatClearedStackTests: XCTestCase {

    private func plan(_ doc: String) throws -> FloatClearance.Plan? {
        FloatClearance.resolve(try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[1])
    }

    private func swapped(_ from: String, _ to: String) -> String {
        XCTAssertTrue(Self.doc.contains(from), "the literal no longer holds \(from)")
        return Self.doc.replacingOccurrences(of: from, with: to)
    }

    private func head(_ id: String) -> String { "\"id\":\"\(id)\",\"name\":\"\(id)\",\"properties\":[" }
    private let cleared = #"{"type":"Float","data":"LEFT"},{"type":"Clear","data":"LEFT"},"#

    func testTheContextIsAsNarrowAsTheWidestFloatBesideIt() throws {
        // 300px box: float 100x25, float 200x25 (clear: left, so below it), then
        // the context with two 100x50 floats. Beside the first float alone it
        // would be 200 wide and 50 tall and would meet the second one; so 100
        // wide, its own floats wrap, 100 tall, at x 200.
        let p = try XCTUnwrap(try plan(Self.doc))
        XCTAssertEqual(Array(p.stacks.keys), ["c2"])
        let shape = try XCTUnwrap(p.stacks["c2"])
        XCTAssertEqual(shape.solved, FloatClearedStack.Solution(x: [0, 0, 200], y: [0, 25, 0], bfcWidthPx: 100))
        XCTAssertEqual(p.wrapRow, "c5")
        // The margins around the container are not this plan's.
        XCTAssertEqual(p.scopeIds, [])
        // Laid out at twice the size, the container as tall as the context.
        let placed = FloatAvoidPlan.place(shape, floatWidths: [200, 400], floatHeights: [50, 50],
                                          incomingWidth: 600, bfcHeight: 200, scale: 2)
        XCTAssertEqual(placed.x, [0, 0, 400])
        XCTAssertEqual(placed.y, [0, 50, 0])
        XCTAssertEqual(placed.height, 200)
    }

    func testAContextTooWideForTheGapGoesBelowTheFloat() throws {
        // The second float is 250 wide: 50px are left and a 100px float inside
        // the context does not fit there. Below both floats it has all 300.
        let before = head("c4") + cleared + #"{"type":"Width","data":{"type":"length","px":200}}"#
        let after = head("c4") + cleared + #"{"type":"Width","data":{"type":"length","px":250}}"#
        let p = try plan(swapped(before, after))
        XCTAssertEqual(p?.stacks["c2"]?.solved, FloatClearedStack.Solution(x: [0, 0, 0], y: [0, 25, 50], bfcWidthPx: 300))
    }

    func testShapesThePxArithmeticCannotProveRefuse() throws {
        // A positioned container paints away from its slot (§9.4.3).
        XCTAssertNil(try plan(swapped(head("c2"), head("c2") + #"{"type":"Position","data":"RELATIVE"},"#)))
        // The context has a width of its own, or a padding band.
        XCTAssertNil(try plan(swapped(head("c5"), head("c5") + #"{"type":"Width","data":{"type":"length","px":100}},"#)))
        XCTAssertNil(try plan(swapped(head("c5"), head("c5") + #"{"type":"PaddingLeft","data":{"px":5}},"#)))
        // A percentage float.
        let px = head("c3") + cleared + #"{"type":"Width","data":{"type":"length","px":100}}"#
        let percent = head("c3") + cleared + #"{"type":"Width","data":{"type":"percentage","value":50}}"#
        XCTAssertNil(try plan(swapped(px, percent)))
    }

    private static let doc = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"c0","name":"c0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"c1","name":"c1","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"}]},{"id":"c2","name":"c2","properties":[{"type":"Width","data":{"type":"length","px":300}},{"type":"Height","data":{"type":"length","px":100}},{"type":"MarginLeft","data":{"px":-200}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"c1"}},{"id":"c3","name":"c3","properties":[{"type":"Float","data":"LEFT"},{"type":"Clear","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":25}}],"slot":{"parent":"c2"},"meta":{"role":"ws-after"}},{"id":"c4","name":"c4","properties":[{"type":"Float","data":"LEFT"},{"type":"Clear","data":"LEFT"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":25}}],"slot":{"parent":"c2"},"meta":{"role":"ws-after"}},{"id":"c5","name":"c5","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c2"}},{"id":"c6","name":"c6","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"c5"},"meta":{"role":"ws-after"}},{"id":"c7","name":"c7","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"c5"}}]}
    """#
}
