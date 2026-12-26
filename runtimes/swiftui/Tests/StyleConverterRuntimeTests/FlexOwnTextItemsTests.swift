// Wave 59 (lane L6) — the own text of a flex box as its items. Twin: FlexOwnTextItemsTest.kt.
// SEEN FAILING without the fix: with `withTextItems` returning its input the text stays one piece.
import XCTest
@testable import StyleConverterRuntime

final class FlexOwnTextItemsTests: XCTestCase {

    /// The texts of the children after the composer's tree rules, and the text left on the box.
    private func read(_ display: String, text: String, runs: String, kids: [String]) throws -> [String?] {
        let children = kids.map { #"{"id":"\#($0)","name":"\#($0)","text":"\#($0)","properties":[],"slot":{"parent":"f"}}"# }
        let box = #"{"id":"f","name":"f","text":"\#(text)","properties":[{"type":"Display","data":"\#(display)"}],"meta":{"runs":\#(runs)}}"#
        let all = ([box] + children).joined(separator: ",")
        let doc = #"{"irVersion":2,"minReaderVersion":2,"components":[\#(all)]}"#
        let root = try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[0]
        return [root.text] + (root.children ?? []).map(\.text)
    }

    func testTextBehindAndBetweenTheItemsIsAnItem() throws {
        // <div style="display:flex">A <span>B</span> C <b>D</b> E</div>
        let runs = #"[{"text":"A "},{"child":"B"},{"text":" C "},{"child":"D"},{"text":" E"}]"#
        for display in ["FLEX", "GRID"] {
            XCTAssertEqual(try read(display, text: "A C E", runs: runs, kids: ["B", "D"]), [nil, "A", "B", "C", "D", "E"])
        }
        XCTAssertEqual(try read("FLEX", text: "r", runs: #"[{"child":"B"},{"text":" r"}]"#, kids: ["B"]), [nil, "B", "r"])
    }

    func testOtherBoxesKeepTheirText() throws {
        // css-multicol/baseline-004, css-writing-modes/direction-upright-002: the text only leads.
        let leads = #"[{"text":"A "},{"child":"B"},{"text":" "}]"#
        XCTAssertEqual(try read("FLEX", text: "A", runs: leads, kids: ["B"]), ["A", "B"])
        let behind = #"[{"child":"B"},{"text":" r"}]"#
        XCTAssertEqual(try read("BLOCK", text: "r", runs: behind, kids: ["B"]), ["r", "B"])
    }
}
