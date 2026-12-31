//
//  InlineBlockFlowTests.swift — wave 62: an inline-block with blocks in it is a block container inside.
//  Twin: layout/InlineBlockFlowTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class InlineBlockFlowTests: XCTestCase {

    /// The JSON of one box.
    private func box(_ tag: String, _ css: [(String, String)] = [], _ children: [String] = []) -> String {
        let properties = css.map { #"{"type":"\#($0.0)","data":"\#($0.1)"}"# }.joined(separator: ",")
        return #"{"id":"\#(tag)","name":"\#(tag)","meta":{"sourceTag":"\#(tag)"},"properties":[\#(properties)],"children":[\#(children.joined(separator: ","))]}"#
    }

    private func stacks(_ css: [(String, String)], _ children: [String]) throws -> Bool {
        let host = try JSONDecoder().decode(IRComponent.self, from: Data(box("div", css, children).utf8))
        XCTAssertEqual(host.children?.count, children.count)
        return InlineBlockFlow.stacks(host, host.properties)
    }

    func testAnInlineBlockWithABlockInItIsLaidOutAsABlock() throws {
        let atom = [("Display", "INLINE_BLOCK")]
        XCTAssertTrue(try stacks(atom, [box("p"), box("p")]))
        XCTAssertTrue(try stacks(atom, [box("button"), box("button"), box("div")]))
        // Only boxes on a line, a float, a box outside the flow, a hidden one.
        XCTAssertFalse(try stacks(atom, [box("button"), box("span")]))
        XCTAssertFalse(try stacks(atom, [box("span"), box("div", [("Float", "LEFT")])]))
        XCTAssertFalse(try stacks(atom, [box("span"), box("div", [("Position", "ABSOLUTE")])]))
        XCTAssertFalse(try stacks(atom, [box("span"), box("div", [("Display", "NONE")])]))
        // An inline box, and vertical lines in the box or in a child (css-writing-modes/baseline-with-orthogonal-flow-001).
        XCTAssertFalse(try stacks([("Display", "INLINE")], [box("p")]))
        XCTAssertFalse(try stacks(atom + [("WritingMode", "VERTICAL_RL")], [box("p")]))
        XCTAssertFalse(try stacks(atom, [box("p"), box("div", [("WritingMode", "VERTICAL_RL")])]))
    }
}
