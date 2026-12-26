// Wave 59 (lane L6) — the document of css-flexbox/align-self-016, names shortened.
// Twin: ColumnWrapItemSizeTest.kt. SEEN FAILING without the fix: with `resolved`
// returning its input the item has no height of its own.
import XCTest
@testable import StyleConverterRuntime

final class ColumnWrapItemSizeTests: XCTestCase {

    /// "width x height" the first item declares after the tree rules.
    private func item(_ from: String = "", _ to: String = "", align: String = "START",
                      in source: String? = nil) throws -> String {
        let original = source ?? doc
        let changed = from.isEmpty ? original : original.replacingOccurrences(of: from, with: to)
        XCTAssertTrue(from.isEmpty || changed != original, from)
        let text = changed.replacingOccurrences(of: #""AlignSelf","data":"START""#, with: #""AlignSelf","data":"\#(align)""#)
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
        // A line of 150 has room for one float only: both fits agree, no height to declare.
        XCTAssertEqual(try item(#""px":200"#, #""px":150"#), "150 x auto")
        // A container as wide as the line, too.
        XCTAssertEqual(try item(#"{"type":"Width","data":{"type":"length","px":100}},{"type":"BorderRight"#,
                                #"{"type":"Width","data":{"type":"length","px":200}},{"type":"BorderRight"#), "200 x auto")
    }

    func testAStretchedItemTakesTheWholeLine() throws {
        // A line of 250: the floats need 200, and only an item that stretches is wider.
        func wide(_ align: String) throws -> String { try item(#""px":200"#, #""px":250"#, align: align) }
        XCTAssertEqual(try wide("START"), "200 x 200")
        for align in ["AUTO", "NORMAL", "STRETCH"] { XCTAssertEqual(try wide(align), "250 x 200", align) }
        // `auto` is the container's align-items.
        let centred = #""data":"WRAP"},{"type":"AlignItems","data":"CENTER"}"#
        XCTAssertEqual(try item(#""data":"WRAP"}"#, centred, align: "AUTO"), "200 x 200")
    }

    func testAStretchedItemDeclaresTheWidthOfItsLineAlsoWhenItsHeightDoesNotChange() throws {
        XCTAssertEqual(try item(#""px":200"#, #""px":150"#, align: "AUTO"), "150 x auto")
        // The line is as wide as the container, unless align-content packs the lines.
        func packed(_ to: String) throws -> String {
            try item(#""px":100}},{"type":"BorderRightWidth"#, #""px":300}},\#(to){"type":"BorderRightWidth"#, align: "AUTO")
        }
        XCTAssertEqual(try packed(""), "300 x auto")
        XCTAssertEqual(try packed(#"{"type":"AlignContent","data":"FLEX_START"},"#), "200 x auto")
    }

    func testAContainerWithAHeightIsOneLineWhileItsItemsFitInIt() throws {
        let end = #""px":200}}],"slot":{"parent":"c1"}}]}"#
        let tall = doc.replacingOccurrences(
            of: end, with: #""px":200}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"c1"}}]}"#)
        func height(_ px: Int, _ extra: String = "", in text: String) throws -> String {
            let to = #"{"type":"Height","data":{"type":"length","px":\#(px)}},\#(extra){"type":"BorderRightWidth"#
            return try item(#"{"type":"BorderRightWidth"#, to, align: "AUTO", in: text)
        }
        XCTAssertEqual(try height(220, in: tall), "200 x 200")
        // 200 + 20 do not fit: two lines, whose widths are not known here.
        XCTAssertEqual(try height(219, in: tall), "auto x auto")
        XCTAssertEqual(try height(220, #"{"type":"RowGap","data":{"px":1}},"#, in: tall), "auto x auto")
        // The second item has no height to count with.
        XCTAssertEqual(try height(900, in: doc), "auto x auto")
    }

    func testAnEmptyItemStretchesToo() throws {
        let lines = doc.components(separatedBy: "\n").filter { !$0.contains(#""id":"i1__0__"#) }
        let empty = lines.joined(separator: "\n").replacingOccurrences(
            of: #"{"type":"AlignSelf"#, with: #"{"type":"Height","data":{"type":"length","px":16}},{"type":"AlignSelf"#)
        XCTAssertEqual(try item(align: "AUTO", in: empty), "200 x 16")
        XCTAssertEqual(try item(in: empty), "0 x 16")
    }

    func testAFloatWithABorderCountsWithItsBorderBox() throws {
        func bordered(_ sizing: String, width: Int = 1) -> String {
            let float = #"{"type":"Float","data":"LEFT"},"#
            let bands = #"{"type":"BoxSizing","data":"\#(sizing)"},{"type":"BorderLeftWidth","data":{"px":\#(width)}},"#
            return doc.replacingOccurrences(of: float, with: float + bands)
        }
        XCTAssertEqual(try item(in: bordered("BORDER_BOX")), "200 x 200")
        // Wider than its width says.
        XCTAssertEqual(try item(in: bordered("CONTENT_BOX")), "auto x auto")
        XCTAssertEqual(try item(in: bordered("BORDER_BOX", width: 101)), "auto x auto")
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
