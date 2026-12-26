// Wave 59 (lane L6) — the document of css-flexbox/align-self-016, names shortened.
// Twin: ColumnWrapItemSizeTest.kt. SEEN FAILING without the fix: with `resolved`
// returning its input the item has no height of its own.
import XCTest
@testable import StyleConverterRuntime

final class ColumnWrapItemSizeTests: XCTestCase {

    /// "width x height" the first item declares after the tree rules.
    private func item(_ from: String = "", _ to: String = "") throws -> String {
        let text = from.isEmpty ? doc : doc.replacingOccurrences(of: from, with: to)
        XCTAssertTrue(from.isEmpty || text != doc, from)
        let box = try JSONDecoder().decode(IRDocument.self, from: Data(text.utf8)).components[0]
        let first = try XCTUnwrap(box.children?.first)
        func px(_ type: String) -> String {
            let value = first.properties.last { $0.type == type }?.data["px"]?.doubleValue
            return value.map { String(Int($0)) } ?? "auto"
        }
        return px("Width") + " x " + px("Height")
    }

    func testTheItemKeepsTheHeightItHadInTheContainer() throws {
        XCTAssertEqual(try item(), "200 x 200")
        // A line of 150 has room for one float only: both fits agree, nothing to declare.
        XCTAssertEqual(try item(#""px":200"#, #""px":150"#), "auto x auto")
        // A container as wide as the line, too.
        XCTAssertEqual(try item(#"{"type":"Width","data":{"type":"length","px":100}},{"type":"BorderRight"#,
                                #"{"type":"Width","data":{"type":"length","px":200}},{"type":"BorderRight"#), "auto x auto")
    }

    func testAnUnprovenSizeIsLeftAlone() throws {
        XCTAssertEqual(try item(#""Float","data":"LEFT""#, #""Float","data":"RIGHT""#), "auto x auto")
        XCTAssertEqual(try item(#""WRAP""#, #""NOWRAP""#), "auto x auto")
        XCTAssertEqual(try item(#""BorderRightStyle","data":"SOLID""#, #""BoxSizing","data":"BORDER_BOX""#), "auto x auto")
    }

    private let doc = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"c1","name":"c1","properties":[{"type":"Display","data":"FLEX"},{"type":"FlexDirection","data":"COLUMN"},{"type":"FlexWrap","data":"WRAP"},{"type":"Width","data":{"type":"length","px":100}},{"type":"BorderRightWidth","data":{"px":100}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0}}}]},
    {"id":"i1__0","name":"i1__0","properties":[{"type":"AlignSelf","data":"START"},{"type":"BackgroundImage","data":[{"type":"linear-gradient","angle":{"deg":180},"stops":[{"color":{"srgb":{"r":1,"g":0,"b":0}},"position":50},{"color":{"srgb":{"r":0,"g":0.5,"b":0}},"position":50}]}]}],"slot":{"parent":"c1"},"meta":{"role":"ws-after"}},
    {"id":"i1__0__0","name":"i1__0__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5,"b":0}}}],"slot":{"parent":"i1__0"},"meta":{"role":"ws-after"}},
    {"id":"i1__0__1","name":"i1__0__1","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5,"b":0}}}],"slot":{"parent":"i1__0"}},
    {"id":"i1__1","name":"i1__1","properties":[{"type":"Width","data":{"type":"length","px":200}}],"slot":{"parent":"c1"}}]}
    """#
}
