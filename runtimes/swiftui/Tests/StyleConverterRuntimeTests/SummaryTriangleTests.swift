// Wave 59 (lane L6) — the triangle of a `<summary>`. The item is the wire of
// css-display/display-contents-details-001. Twin: SummaryTriangleTest.kt.
//
// SEEN FAILING without the fix: without the disclosure table in ListMarkerString
// the item has no marker of its own kind ("1.").
import XCTest
@testable import StyleConverterRuntime

final class SummaryTriangleTests: XCTestCase {

    private func item(_ type: String = "disclosure-closed", _ extra: IRProperty...) -> [IRProperty] {
        [IRProperty(type: "Display", data: .string("LIST_ITEM")),
         IRProperty(type: "ListStyleType", data: .string(type)),
         IRProperty(type: "ListStylePosition", data: .string("INSIDE"))] + extra
    }

    private func prefix(_ properties: [IRProperty]) -> String {
        ListMarkerLinePlacement.sameLinePrefix(sourceTag: "summary", text: "Details", hasChildren: false,
                                               properties: properties)
    }

    func testTheSummaryKeepsRoomForTheShape() {
        XCTAssertEqual(prefix(item()), DisclosureTriangle.room)
        XCTAssertEqual(prefix(item("disclosure-open")), DisclosureTriangle.room)
        XCTAssertEqual(ListItemMarkerGate.ownMarkerText(item()), DisclosureTriangle.closed)
        XCTAssertEqual(ListItemMarkerGate.ownMarkerText(item("disclosure-open")), DisclosureTriangle.open)
    }

    func testATurnedLineKeepsTheGlyph() {
        let rtl = IRProperty(type: "Direction", data: .string("RTL"))
        let vertical = IRProperty(type: "WritingMode", data: .string("VERTICAL_RL"))
        XCTAssertEqual(prefix(item("disclosure-closed", rtl)), DisclosureTriangle.closed)
        XCTAssertEqual(prefix(item("disclosure-closed", vertical)), DisclosureTriangle.closed)
        // Another marker is not a shape, and neither is the same glyph as an author's string.
        XCTAssertEqual(prefix(item("\"\u{25B8} \"")), DisclosureTriangle.closed)
        XCTAssertEqual(prefix(item("decimal")), "1.\u{00A0}")
    }
}
