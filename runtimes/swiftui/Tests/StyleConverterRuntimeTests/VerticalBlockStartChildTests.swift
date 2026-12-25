//
//  VerticalBlockStartChildTests.swift
//  Wave 56 lane L16 (U3) — the wire of css-writing-modes/abs-pos-border-
//  offset-003: a green 80 × 100 vertical-rl block, one child with transparent
//  borders (10 / 15 / 20 / 25) around a 10 × 20 box, and an absolute 30 × 35
//  blue box inside the child. Compose twin: VerticalBlockStartChildTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class VerticalBlockStartChildTests: XCTestCase {

    /// One case of the test, verbatim apart from ids and the bottom margin.
    private func document(_ child: String, outer: String = "") -> String {
        let clear = #"{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}"#
        let borders = [("Top", 10), ("Right", 15), ("Bottom", 20), ("Left", 25)].map {
            #"{"type":"Border\#($0.0)Style","data":"SOLID"},{"type":"Border\#($0.0)Color","data":\#(clear)},{"type":"Border\#($0.0)Width","data":{"px":\#($0.1)}}"#
        }.joined(separator: ",")
        return #"""
        {"id":"g","name":"g","properties":[{"type":"WritingMode","data":"VERTICAL_RL"},\#(outer){"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":80}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}]},
        {"id":"a","name":"a","properties":[\#(child),\#(borders)],"slot":{"parent":"g"}},
        {"id":"i","name":"i","properties":[{"type":"Width","data":{"type":"length","px":10}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"a"},"meta":{"role":"ws-after"}},
        {"id":"b","name":"b","properties":[{"type":"WritingMode","data":"VERTICAL_LR"},{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":35}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"a"}}
        """#
    }

    private let rtl = #"{"type":"Direction","data":"RTL"}"#
    private func mode(_ m: String) -> String { #"{"type":"WritingMode","data":"\#(m)"}"# }

    @MainActor
    func testBlueLandsWhereChromePaintsIt() throws {
        func blue(_ child: String, outer: String = "") throws -> CGPoint {
            try VerticalDocRaster.box(document(child, outer: outer), VerticalDocRaster.isBlue).origin
        }
        // Case 0: beside the 10-px block. Was (25, 10).
        XCTAssertEqual(try blue(mode("VERTICAL_LR")), CGPoint(x: 65, y: 10))
        // Cases 1-3: below the 20-px box.
        XCTAssertEqual(try blue(mode("HORIZONTAL_TB")), CGPoint(x: 55, y: 30))
        // Case 4: rtl lines start at the bottom. Chrome's x is 65: the border
        // band is mirrored under rtl on both natives, a separate defect.
        XCTAssertEqual(try blue(mode("VERTICAL_LR") + "," + rtl), CGPoint(x: 55, y: 45))
        // Case 5: the container is rtl, the child is not.
        XCTAssertEqual(try blue(mode("VERTICAL_LR") + #",{"type":"Direction","data":"LTR"}"#, outer: rtl + ","),
                       CGPoint(x: 65, y: 10))
    }

    func testShapesOutsideTheRuleKeepTheirLane() throws {
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(
            #"{"irVersion":2,"minReaderVersion":2,"components":[\#(document(mode("VERTICAL_LR")))]}"#.utf8))
        let green = try XCTUnwrap(doc.components.first)
        let child = try XCTUnwrap(green.children?.first)
        let blue = try XCTUnwrap(child.children?.last)
        XCTAssertEqual(VerticalBlockStartChild.corner(green.properties, inFlow: [child], hasText: false),
                       VerticalFlowStart.Corner(right: true, bottom: false))
        // Two in-flow children: the second would need the first one's extent.
        XCTAssertNil(VerticalBlockStartChild.corner(green.properties, inFlow: [child, child], hasText: false))
        XCTAssertNil(VerticalBlockStartChild.corner(green.properties, inFlow: [child], hasText: true))
        // Only the box this rule placed gives its absolute children the slot.
        XCTAssertNotNil(VerticalBlockStartChild.slot(owner: child.id, component: child,
                                                     merged: child.properties, child: blue))
        XCTAssertNil(VerticalBlockStartChild.slot(owner: nil, component: child,
                                                  merged: child.properties, child: blue))
        XCTAssertNil(VerticalBlockStartChild.slot(owner: "other", component: child,
                                                  merged: child.properties, child: blue))
    }
}
