//
//  FloatClearanceChainWireTests.swift
//  Wave 58 (L33 U1) — the §9.5.2 clearance plan on four captured documents
//  that resolved to nothing before: a positioned or bordered scope root, a box
//  that needs no clearance, and floats inside the cleared box. The literals are
//  the wave57-final CSS2/floats-clear documents verbatim, ids shortened to
//  c0…cN as in FloatClearanceWireTests. Twin: FloatClearanceChainWireTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class FloatClearanceChainWireTests: XCTestCase {

    private func plan(_ doc: String, _ index: Int) throws -> FloatClearance.Plan? {
        FloatClearance.resolve(try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[index])
    }

    func testClearOnChildWithMargins() throws {
        // root(relative) > [float(L, mt20, 50x50), pad1 > mt19 > cleared(mt25, h50)]. Float bottom
        // 20 + 50 = 70. Without clear the margins 25 and 19 collapse: top edge 1 + 25 = 26 < 70, so
        // the box gets clearance and stands at 70; its parent starts at 1 + 19 = 20: margin 50.
        let p = try plan(Self.childMargins, 1)
        XCTAssertNotNil(p, "the captured document must resolve a plan")
        XCTAssertEqual(p?.adjustments.filter { $0.value.zeroFlowHeight }.keys.sorted(), ["c2"])
        XCTAssertEqual(p?.adjustments["c5"]?.appliedTopPx, 50)
    }

    func testNoClearanceNeeded() throws {
        // root(relative, border-top 1) > [float(L, h50), cleared(mt25) > child(mt150, h50)]. The
        // border keeps the margins inside: max(25, 150) = 150 is past the float's 50. No clearance,
        // but the float still takes no room and the whole group stands on the cleared box.
        let p = try plan(Self.noClearance, 1)
        XCTAssertNotNil(p, "the captured document must resolve a plan")
        XCTAssertEqual(p?.adjustments.filter { $0.value.zeroFlowHeight }.keys.sorted(), ["c2"])
        XCTAssertEqual(p?.adjustments["c3"]?.appliedTopPx, 150)
        XCTAssertEqual(p?.adjustments["c4"]?.appliedTopPx, 0)
    }

    func testNestedForcedClearance() throws {
        // root(absolute) > div > [float(L, h50), cleared(both) > [float(L, h10), child(mt100, h50)]].
        // The 100px would collapse through the div and pull its float along: clearance is forced,
        // the cleared box stands at 50 and takes the 100px. The inner float leaves the flow too.
        let p = try plan(Self.nested, 2)
        XCTAssertNotNil(p, "the captured document must resolve a plan")
        XCTAssertEqual(p?.adjustments.filter { $0.value.zeroFlowHeight }.keys.sorted(), ["c4", "c6"])
        XCTAssertEqual(p?.adjustments["c5"]?.appliedTopPx, 50)
        XCTAssertEqual(p?.adjustments["c7"]?.appliedTopPx, 0)
    }

    func testNestedForcedClearance002() throws {
        // Clear line 10 (left float). The empty box (-20, 40) and the context (-30) share one group:
        // 40 - 30, all of it taken by the clearance. The 60px context does not fit at 10 between the
        // inner left float (25) and the right one (25, to y 20), so it goes to 20, right of the inner one.
        let p = try plan(Self.nested2, 1)
        XCTAssertNotNil(p, "the captured document must resolve a plan")
        XCTAssertEqual(p?.adjustments.filter { $0.value.zeroFlowHeight }.keys.sorted(), ["c2", "c3", "c8"])
        XCTAssertEqual(p?.adjustments["c5"]?.appliedTopPx, 10)
        XCTAssertEqual(p?.adjustments["c6"]?.appliedTopPx, 0)
        XCTAssertEqual(p?.adjustments["c7"]?.appliedTopPx, 0)
        XCTAssertEqual(p?.adjustments["c9"]?.appliedTopPx, 10)
        XCTAssertEqual(p?.adjustments["c9"]?.shiftRightPx, 25)
    }

    func testWhatThePxArithmeticCannotProveStillRefuses() throws {
        func wired(_ doc: String, _ id: String, _ wire: String) -> String {
            let head = "\"id\":\"\(id)\",\"name\":\"\(id)\",\"properties\":["
            return doc.replacingOccurrences(of: head, with: head + wire + ",")
        }
        // Relative BELOW the root paints away from its flow slot (§9.4.3).
        XCTAssertNil(try plan(wired(Self.childMargins, "c3", #"{"type":"Position","data":"RELATIVE"}"#), 1))
        // A border below the root is not in the ledger; nor is a logical one on it.
        XCTAssertNil(try plan(wired(Self.noClearance, "c3", #"{"type":"BorderTopWidth","data":{"px":1}}"#), 1))
        XCTAssertNil(try plan(wired(Self.noClearance, "c1", #"{"type":"BorderBlockStartWidth","data":{"px":1}}"#), 1))
        // Without a clearance the plan must own every margin: a second one refuses.
        XCTAssertNil(try plan(wired(Self.noClearance, "c3", #"{"type":"MarginBottom","data":{"px":5}}"#), 1))
        // The root is a formatting context (absolute) and must be as tall as its
        // floats (§10.6.7): an inner float below the last block refuses.
        let short = #"{"type":"Height","data":{"type":"length","px":10}}"#
        let tall = #"{"type":"Height","data":{"type":"length","px":70}}"#
        XCTAssertTrue(Self.nested.contains(short))
        XCTAssertNil(try plan(Self.nested.replacingOccurrences(of: short, with: tall), 2))
        // A formatting context whose band is not one px width.
        XCTAssertNil(try plan(wired(Self.nested2, "c5", #"{"type":"PaddingLeft","data":{"px":5}}"#), 1))
    }

    private static let childMargins = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"c0","name":"c0","properties":[],"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"c1","name":"c1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":-20}}]},{"id":"c2","name":"c2","properties":[{"type":"Float","data":"LEFT"},{"type":"MarginTop","data":{"px":20}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c1"},"meta":{"role":"ws-after"}},{"id":"c3","name":"c3","properties":[{"type":"PaddingTop","data":{"px":1}}],"slot":{"parent":"c1"}},{"id":"c4","name":"c4","properties":[{"type":"MarginTop","data":{"px":19}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c3"}},{"id":"c5","name":"c5","properties":[{"type":"Clear","data":"LEFT"},{"type":"MarginTop","data":{"px":25}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c4"}}]}
    """#
    private static let noClearance = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"c0","name":"c0","properties":[],"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"c1","name":"c1","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"Position","data":"RELATIVE"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}},{"type":"Top","data":{"px":-51}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}]},{"id":"c2","name":"c2","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}}],"slot":{"parent":"c1"},"meta":{"role":"ws-after"}},{"id":"c3","name":"c3","properties":[{"type":"Clear","data":"LEFT"},{"type":"MarginTop","data":{"px":25}}],"slot":{"parent":"c1"}},{"id":"c4","name":"c4","properties":[{"type":"Height","data":{"type":"length","px":50}},{"type":"MarginTop","data":{"px":150}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}}],"slot":{"parent":"c3"}}]}
    """#
    private static let nested = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"c0","name":"c0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"c1","name":"c1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"meta":{"role":"ws-after"}},{"id":"c2","name":"c2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}}]},{"id":"c3","name":"c3","properties":[],"slot":{"parent":"c2"}},{"id":"c4","name":"c4","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c3"},"meta":{"role":"ws-after"}},{"id":"c5","name":"c5","properties":[{"type":"Clear","data":"BOTH"}],"slot":{"parent":"c3"}},{"id":"c6","name":"c6","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":10}},{"type":"Height","data":{"type":"length","px":10}}],"slot":{"parent":"c5"},"meta":{"role":"ws-after"}},{"id":"c7","name":"c7","properties":[{"type":"MarginTop","data":{"px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c5"}}]}
    """#
    private static let nested2 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"c0","name":"c0","properties":[],"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"c1","name":"c1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}]},{"id":"c2","name":"c2","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":25}},{"type":"Height","data":{"type":"length","px":10}}],"slot":{"parent":"c1"},"meta":{"role":"ws-after"}},{"id":"c3","name":"c3","properties":[{"type":"Float","data":"RIGHT"},{"type":"Width","data":{"type":"length","px":25}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"c1"},"meta":{"role":"ws-after"}},{"id":"c4","name":"c4","properties":[],"slot":{"parent":"c1"}},{"id":"c5","name":"c5","properties":[{"type":"Clear","data":"LEFT"}],"slot":{"parent":"c4"}},{"id":"c6","name":"c6","properties":[],"slot":{"parent":"c5"}},{"id":"c7","name":"c7","properties":[{"type":"MarginBottom","data":{"px":40}},{"type":"MarginTop","data":{"px":-20}}],"slot":{"parent":"c6"},"meta":{"role":"ws-after"}},{"id":"c8","name":"c8","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":25}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"c6"},"meta":{"role":"ws-after"}},{"id":"c9","name":"c9","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":60}},{"type":"Height","data":{"type":"length","px":80}},{"type":"MarginTop","data":{"px":-30}}],"slot":{"parent":"c6"}}]}
    """#
}
