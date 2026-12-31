import XCTest
@testable import StyleConverterRuntime

/// Wave 62 — the static position after the words of a table cell is on their line, inside its padding (css-position-3
/// §4.1): a cell is a block container like any other. The box stood in the corner of the cell.
final class AbsposInCellTests: XCTestCase {

    /// The blue box behind `CPU ` in a `display`, padding 10px, 150px wide.
    @MainActor
    private func badge(_ display: String, _ insets: String, after: String = "") throws -> CGRect {
        let sides = ["Top", "Right", "Bottom", "Left"].map { #"{"type":"Padding\#($0)","data":{"px":10}},"# }.joined()
        let own = #"\#(sides){"type":"FontSize","data":{"px":13}},{"type":"FontFamily","data":["Arial"]},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}}"#
        let runs = #""text":"CPU \#(after)","meta":{"runs":[{"text":"CPU "},{"child":"c"}\#(after.isEmpty ? "" : #",{"text":"\#(after)"}"#)]}"#
        var doc = #"{"id":"t","name":"t","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":150}}"#
        doc += display == "TABLE_CELL" ? #",{"type":"Display","data":"TABLE"}]},"# : "]},"
        doc += display == "TABLE_CELL" ? #"{"id":"r","name":"r","slot":{"parent":"t"},"properties":[{"type":"Display","data":"TABLE_ROW"}]},"# : ""
        doc += #"{"id":"d","name":"d","slot":{"parent":"\#(display == "TABLE_CELL" ? "r" : "t")"},"properties":[{"type":"Display","data":"\#(display)"},\#(own)],\#(runs)},"#
        doc += #"{"id":"c","name":"c","slot":{"parent":"d"},"properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":20}},"#
        doc += #"{"type":"Height","data":{"type":"length","px":18}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}\#(insets)],"meta":{"sourceTag":"em"}}"#
        return try VerticalDocRaster.box(doc, VerticalDocRaster.isBlue)
    }

    @MainActor
    func testTheBoxStandsOnTheLine() throws {
        for display in ["TABLE_CELL", "BLOCK"] {
            XCTAssertEqual(try badge(display, #",{"type":"Right","data":{"px":2}}"#), CGRect(x: 128, y: 10, width: 20, height: 18), display)
        }
    }

    /// Without any inset it stands behind the last letter; the space counts only when the line goes on.
    @MainActor
    func testNoInsetAtAll() throws {
        for display in ["TABLE_CELL", "BLOCK"] {
            let end = try badge(display, ""), middle = try badge(display, "", after: "more")
            XCTAssertEqual(end.minY, 10, display)
            XCTAssertEqual(end.minX, 38, accuracy: 1, display)
            XCTAssertEqual(middle.minX, 42, accuracy: 1, display)
        }
    }
}
