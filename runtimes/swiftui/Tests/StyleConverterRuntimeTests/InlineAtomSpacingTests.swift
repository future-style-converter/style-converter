import XCTest
@testable import StyleConverterRuntime

/// Wave 57 L15 U4 — a space stands between two boxes of a line only when the
/// source has one (CSS 2.1 §9.2.2.1). Twin: InlineAtomSpacingTest.kt, same rows.
final class InlineAtomSpacingTests: XCTestCase {

    /// One box off the v2 wire: `role` is `meta.role`, `abs` is out of flow.
    private func box(_ id: String, role: String? = nil, abs: Bool = false) throws -> IRComponent {
        let props = abs ? #"{"type":"Position","data":"ABSOLUTE"}"# : ""
        let meta = role.map { #","meta":{"role":"\#($0)"}"# } ?? ""
        let json = #"{"id":"\#(id)","name":"\#(id)","properties":[\#(props)]\#(meta)}"#
        return try JSONDecoder().decode(IRComponent.self, from: Data(json.utf8))
    }

    private func after(_ boxes: [IRComponent]) -> [Bool] {
        InlineAtomSpacing.after(boxes, outOfFlow: ComponentRenderer.isOutOfFlow)
    }

    private func pack(_ widths: [Double], _ height: Double, _ spaces: [Bool]) -> InlineBlockAtom.RootRowPlan {
        InlineBlockAtom.rootRowPlan(
            widthsPx: widths, heightsPx: widths.map { _ in height }, availableWidthPx: 200,
            gapPx: UAWidgetIntrinsics.atomGapPx, spaceAfter: spaces)
    }

    func testAnchorPosition005TwoTouchingBoxesFillTheLine() throws {
        // The three children of the 200px box, roles off the wire.
        let row = [try box("0"), try box("1", role: "ws-after"), try box("2", abs: true)]
        let spaces = after(row)
        XCTAssertEqual(spaces, [false, true, false])
        let plan = pack([100, 100], 50, Array(spaces.prefix(2)))
        // One row, the second box flush against the first.
        XCTAssertEqual(plan.xPx, [0, 100])
        XCTAssertEqual(plan.yPx[0], plan.yPx[1])
        XCTAssertEqual(plan.heightPx, 54)
        // The old answer (a space after every box) broke the line.
        XCTAssertEqual(pack([100, 100], 50, []).heightPx, 108)
        // The renderer's list is the sorted in-flow one: matched by id.
        let rendered = InlineAtomSpacing.after(
            rendered: [row[1], row[0]], siblings: row, outOfFlow: ComponentRenderer.isOutOfFlow)
        XCTAssertEqual(rendered, [true, false])
    }

    func testAWrittenSpaceStillCountsPerPair() throws {
        let spaces = after([try box("a", role: "ws-after"), try box("b"), try box("c")])
        XCTAssertEqual(pack([10, 10, 10], 10, spaces).xPx, [0, 14.5, 24.5])
    }

    func testAnOutOfFlowBoxBetweenDoesNotHideTheSpace() throws {
        let spaced = [try box("a"), try box("x", role: "ws-after", abs: true), try box("b")]
        XCTAssertTrue(after(spaced)[0])
        // In-flow siblings are not looked through.
        XCTAssertFalse(after([try box("a"), try box("b", role: "ws-after")])[0])
    }
}
