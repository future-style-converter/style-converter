import XCTest
@testable import StyleConverterRuntime

/// Wave 62 — the lines of an absolute box are broken at its `max-width` (CSS 2.1 §10.4), and its height counts them.
/// They were broken for the whole containing block and then once more in the narrower box.
final class AbsposMaxWidthTests: XCTestCase {

    /// The dark box of a toast in a 150px wide box, padding 6px.
    @MainActor
    private func toast(_ limit: String, _ text: String = "Your file has been uploaded", more: String = "") throws -> CGRect {
        let host = #"{"id":"h","name":"h","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":150}},"#
            + #"{"type":"Height","data":{"type":"length","px":90}},{"type":"FontSize","data":{"px":13}},{"type":"FontFamily","data":["Arial"]},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}}]},"#
        let sides = ["Top", "Right", "Bottom", "Left"].map { #"{"type":"Padding\#($0)","data":{"px":6}},"# }.joined()
        let box = #"{"id":"c","name":"c","slot":{"parent":"h"},"properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0}},"#
            + #"{"type":"Top","data":{"px":0}},\#(sides){"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}\#(more),"#
            + #"{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"MaxWidth","data":\#(limit)}],"text":"\#(text)"}"#
        return try VerticalDocRaster.box(host + box, VerticalDocRaster.isBlue)
    }

    @MainActor
    func testTheHeightIsThatOfTheLimitedLines() throws {
        let two = CGRect(x: 0, y: 0, width: 102, height: 48)
        XCTAssertEqual(try toast(#"{"type":"length","px":90}"#), two)
        XCTAssertEqual(try toast(#"{"type":"percentage","value":60}"#), two)
        // The padding is inside a border box: 78px are left, and three lines.
        XCTAssertEqual(try toast(#"{"type":"length","px":90}"#, more: #",{"type":"BoxSizing","data":"BORDER_BOX"}"#),
                       CGRect(x: 0, y: 0, width: 90, height: 66))
    }

    /// A lifted box without left and right has the room from its place to the edge (css-position-3 §3.5.1).
    @MainActor
    func testTheRoomIsCountedFromItsPlace() throws {
        let doc = #"{"id":"h","name":"h","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":300}},"#
            + #"{"type":"Height","data":{"type":"length","px":150}},{"type":"FontSize","data":{"px":13}},{"type":"FontFamily","data":["Arial"]},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}}]},"#
            + #"{"id":"w","name":"w","slot":{"parent":"h"},"properties":[{"type":"MarginLeft","data":{"px":200}}]},"#
            + #"{"id":"c","name":"c","slot":{"parent":"w"},"properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}},"#
            + #"{"type":"MaxWidth","data":{"type":"length","px":150}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},"#
            + #"{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"text":"This text is longer than the room that is left"}"#
        let box = try VerticalDocRaster.box(doc, VerticalDocRaster.isBlue)
        XCTAssertEqual(box.minX, 200)
        XCTAssertEqual(box.maxX, 300)
    }

    /// The width of a vertical box counts its columns: one line of 18px, however long.
    @MainActor
    func testAVerticalBoxKeepsItsColumn() throws {
        let vertical = #",{"type":"WritingMode","data":"VERTICAL_RL"}"#
        XCTAssertLessThan(try toast(#"{"type":"length","px":60}"#, "Your file is up", more: vertical).width, 40)
    }

    @MainActor
    func testAShortTextKeepsItsOwnWidth() throws {
        XCTAssertLessThan(try toast(#"{"type":"length","px":90}"#, "Short").width, 50)
    }
}
