//
//  GroundBehindTests.swift
//  Wave 60, round 10. The places are those of Chrome, in CSS px from the corner of the row: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class GroundBehindTests: XCTestCase {

    @MainActor
    func testBehind() throws {
        // neg z block note, plain page
        try assertRow(GroundBehindExcerpts.behindY1rows0, (255, 246, 214), (4, 0, 342, 32),
                      in: CGRect(x: 0, y: 0, width: 342, height: 60))
        // neg z two levels, outer panel coloured
        try assertRow(GroundBehindExcerpts.behindY1rows3, (150, 150, 160), (10, 12, 107, 19),
                      in: CGRect(x: 0, y: 12, width: 342, height: 18))
        // neg z card with radius ground offset
        try assertRow(GroundBehindExcerpts.behindY1rows4, (153, 204, 255), (4, 0, 140, 32),
                      in: CGRect(x: 0, y: 0, width: 342, height: 60))
        // neg z under own ground
        try assertRow(GroundBehindExcerpts.behindY1rows5, (153, 153, 153), (15, 11, 151, 43),
                      in: CGRect(x: 0, y: 0, width: 342, height: 60))
    }

    /// The border of the ground lies inside the room between its sides, also with `box-sizing: content-box`.
    @MainActor
    func testABorderAtTheGround() throws {
        let drawing = try PageDrawing.of(GroundBehindExcerpts.note, width: 330, height: 80)
        XCTAssertEqual(drawing.bounds((224, 168, 0), near: 8)?.width, 4)
        XCTAssertEqual(drawing.bounds((255, 246, 214), near: 4)?.minX, 4)
        XCTAssertEqual(drawing.bounds((255, 246, 214), near: 4)?.maxX, 330)
    }

    /// Under the ground of a panel, or of the panel's row, the box is hidden; a panel that is a stacking context shows it.
    func testWhichGroundHides() throws {
        func box(_ name: String, _ properties: [IRProperty], _ children: [IRComponent] = []) -> IRComponent {
            IRComponent(id: name, name: name, properties: properties, selectors: [], media: [], children: children, slot: nil, text: nil,
                        pseudos: nil, meta: nil)
        }
        let grey = IRProperty(type: "BackgroundColor", data: .object(["srgb": .object(["r": .double(1), "g": .double(1), "b": .double(0)])]))
        let placed = [IRProperty(type: "Position", data: .string("ABSOLUTE")), IRProperty(type: "ZIndex", data: .object(["value": .int(-1)]))]
            + ["Top", "Right", "Bottom", "Left"].map { IRProperty(type: $0, data: .object(["px": .double(0)])) }
        let host = box("host", [IRProperty(type: "Position", data: .string("RELATIVE"))], [box("ground", placed)])
        func left(_ panel: [IRProperty]) -> Int? {
            HiddenUnderGround.applied(box("page", [], [box("panel", panel, [host])])).children?.first?.children?.first?.children?.count
        }
        XCTAssertEqual(left([]), 1)
        XCTAssertEqual(left([grey]) ?? 0, 0)
        XCTAssertEqual(left([grey, IRProperty(type: "Isolation", data: .string("ISOLATE"))]), 1)
    }
}
