import XCTest
@testable import StyleConverterRuntime

/// Wave 57 L15 U7 — a nested absolute box with no containing block above it
/// belongs to the page (CSS 2.1 §10.1 rule 4). The Compose rows are in
/// CanvasRootHoistTest.kt.
final class AbsposPageHoistTests: XCTestCase {

    /// The absolute box of anchor-name-005, off the wire (used px insets).
    private static let abs = #"""
    {"id":"abs","name":"abs","properties":[{"type":"Position","data":"ABSOLUTE"},
     {"type":"Top","data":{"px":82}},{"type":"Left","data":{"px":10}},
     {"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}]}
    """#

    /// A root holding a wrapper with `wrapper` declarations around the box.
    private func split(root: String = "", wrapper: String = "", box: String = abs)
        throws -> (flow: [IRComponent], hoisted: [IRComponent]) {
        let json = #"{"id":"root","name":"root","properties":[\#(root)],"children":[{"id":"w","name":"w","properties":[\#(wrapper)],"children":[\#(box)]}]}"#
        let comp = try JSONDecoder().decode(IRComponent.self, from: Data(json.utf8))
        return FixedHoist.split(roots: [comp])
    }

    func testAnchorName005BoxGoesToThePage() throws {
        // Static ancestors only: the box used to count its 82px from the
        // wrapper, one paragraph too low.
        let out = try split(wrapper: #"{"type":"Position","data":"STATIC"}"#)
        XCTAssertEqual(out.hoisted.map(\.id), ["abs"])
        XCTAssertNil(out.flow[0].children?[0].children)
    }

    func testAnythingThatContainsTheBoxKeepsIt() throws {
        // clip-path-blending-offset: the polygon clips its absolute child.
        let polygon = #"{"type":"ClipPath","data":{"type":"polygon","points":[{"x":{"px":0},"y":{"px":0}},{"x":{"px":100},"y":{"px":0}},{"x":{"px":0},"y":{"px":100}}]}}"#
        XCTAssertTrue(ClipPathSubtreeScope.establishesUnescapableClip(
            try JSONDecoder().decode([IRProperty].self, from: Data("[\(polygon)]".utf8))))
        let binders = [
            polygon,
            #"{"type":"Position","data":"RELATIVE"}"#,
            // backface-visibility-hidden-003: a 3D context contains it too.
            #"{"type":"TransformStyle","data":"PRESERVE_3D"}"#,
            // capture-with-offscreen-child: no box at all under display:none.
            #"{"type":"Display","data":"NONE"}"#,
        ]
        for binder in binders {
            // On the wrapper and one level higher.
            XCTAssertTrue(try split(wrapper: binder).hoisted.isEmpty, binder)
            XCTAssertTrue(try split(root: binder).hoisted.isEmpty, binder)
        }
        // clip-path: none binds nothing.
        XCTAssertEqual(try split(wrapper: #"{"type":"ClipPath","data":"none"}"#).hoisted.count, 1)
    }

    func testABoxWithoutInsetsStaysAtItsStaticPosition() throws {
        let still = #"{"id":"s","name":"s","properties":[{"type":"Position","data":"ABSOLUTE"}]}"#
        XCTAssertTrue(try split(box: still).hoisted.isEmpty)
    }

    func testTheLiftedBoxKeepsWhatItInherits() throws {
        // The overlay is outside the tree: the size and the mode come along,
        // `direction` does not (the insets are physical and already used).
        let out = try split(
            root: #"{"type":"FontSize","data":{"px":30}},{"type":"Direction","data":"RTL"}"#,
            wrapper: #"{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"Width","data":{"type":"length","px":7}}"#)
        let types = Set(out.hoisted[0].properties.map(\.type))
        XCTAssertTrue(types.isSuperset(of: ["FontSize", "WritingMode", "Position", "Top"]))
        XCTAssertFalse(types.contains("Direction"))
        // The wrapper's own width is not inherited.
        XCTAssertEqual(out.hoisted[0].properties.filter { $0.type == "Width" }.count, 1)
    }

    /// Wave 63: a size in `em` counts from the size around it (css-fonts-4 §2.5), which the page does not know; the
    /// bold and the slant of a tag inherit like a declared one.
    func testTheLiftedBoxKeepsSizesInEmAndTheStyleOfTags() throws {
        func em(_ v: Double) -> String { #"{"type":"FontSize","data":{"original":{"type":"length","original":{"v":\#(v),"u":"EM"}}}}"# }
        let twenty = #"{"type":"FontSize","data":{"px":20}}"#
        func lifted(_ root: String, _ wrapper: String, own: String = "", tags: (String, String, String) = ("div", "div", "div")) throws -> [IRProperty] {
            func meta(_ tag: String) -> String { #""meta":{"sourceTag":"\#(tag)"}"# }
            let fixed = #"{"id":"f","name":"f",\#(meta(tags.2)),"properties":[{"type":"Position","data":"FIXED"},{"type":"Top","data":{"px":1}}\#(own)]}"#
            let json = #"{"id":"r","name":"r",\#(meta(tags.0)),"properties":[\#(root)],"children":[{"id":"w","name":"w",\#(meta(tags.1)),"properties":[\#(wrapper)],"children":[\#(fixed)]}]}"#
            return try XCTUnwrap(FixedHoist.split(roots: [try JSONDecoder().decode(IRComponent.self, from: Data(json.utf8))]).hoisted.first).properties
        }
        func size(_ all: [IRProperty]) -> CGFloat? { ValueExtractors.extractPx(all.last { $0.type == "FontSize" }?.data) }
        XCTAssertEqual(size(try lifted(twenty, em(0.8))), 16)
        XCTAssertEqual(size(try lifted(twenty, "", own: "," + em(0.5))), 10)
        XCTAssertEqual(size(try lifted(twenty, em(0.5), own: "," + em(0.5))), 5)
        XCTAssertEqual(size(try lifted(twenty, "", tags: ("div", "h2", "span"))), 30)
        XCTAssertEqual(size(try lifted(twenty, "", tags: ("div", "div", "h2"))), 30)
        // Nothing above says a size: the page's holds, and the renderer knows the tag of the box.
        XCTAssertNil(size(try lifted("", "", tags: ("div", "div", "h2"))))
        let bold = try lifted("", "", tags: ("b", "i", "span"))
        XCTAssertEqual(FontWeightExtractor.extract(from: bold)?.numeric, 700)
        XCTAssertEqual(bold.last { $0.type == "FontStyle" }?.data.stringValue, "italic")
        XCTAssertEqual(FontWeightExtractor.extract(from: try lifted("", "", own: #",{"type":"FontWeight","data":{"weight":400}}"#, tags: ("h1", "div", "span")))?.numeric, 400)
    }

    /// Wave 63: the custom properties above a box are in reach where it is lifted to, too (css-variables-1 §2), and a size
    /// that nobody knows yet (`5vw`) is left alone.
    func testTheLiftedBoxKeepsTheVariablesInReach() throws {
        func lifted(_ position: String, _ size: String, own: String = "") throws -> IRComponent {
            let flat = #"""
            [{"id":"r","name":"r","properties":[{"type":"FontSize","data":{"px":14}}],"variables":{"--fs":"30px","--ink":"red"}},
             {"id":"w","name":"w","slot":{"parent":"r"},"properties":[],"variables":{"--fs":"11px"}},
             {"id":"t","name":"t","slot":{"parent":"w"},"variables":{\#(own)},"properties":[{"type":"Position","data":"\#(position)"},{"type":"Top","data":{"px":4}},
              {"type":"FontSize","data":{"original":{"type":"expression","expr":"\#(size)"}}}]}]
            """#
            let roots = IRComposer.compose(try JSONDecoder().decode([IRComponent].self, from: Data(flat.utf8)))
            return try XCTUnwrap(FixedHoist.split(roots: roots).hoisted.first)
        }
        func size(_ box: IRComponent) -> IRValue? { box.properties.last { $0.type == "FontSize" }?.data }
        for position in ["ABSOLUTE", "FIXED"] {
            XCTAssertEqual(size(try lifted(position, "var(--fs)"))?["px"]?.doubleValue, 11, position)
            XCTAssertEqual(size(try lifted(position, "var(--no, 12px)"))?["px"]?.doubleValue, 12, position)
            XCTAssertEqual(size(try lifted(position, "var(--fs)", own: #""--fs":"9px""#))?["px"]?.doubleValue, 9, position)
            let late = try lifted(position, "var(--wide)", own: #""--wide":"5vw""#)
            XCTAssertNil(size(late)?["px"], position)
            XCTAssertEqual(size(late)?["original"]?["expr"]?.stringValue, "var(--wide)", position)
            XCTAssertEqual(late.variables, ["--fs": "11px", "--ink": "red", "--wide": "5vw"], position)
        }
    }

    /// Wave 63: a fixed box is lifted in the same way (css-cascade-4 §7.1), its own declaration last.
    func testALiftedFixedBoxKeepsWhatItInherits() throws {
        let fixed = Self.abs.replacingOccurrences(of: "ABSOLUTE", with: "FIXED")
        let out = try split(root: #"{"type":"FontSize","data":{"px":14}},{"type":"Direction","data":"RTL"}"#, box: fixed)
        XCTAssertEqual(out.hoisted.map(\.id), ["abs"])
        XCTAssertEqual(ValueExtractors.extractPx(out.hoisted[0].properties.last { $0.type == "FontSize" }?.data), 14)
        XCTAssertFalse(out.hoisted[0].properties.contains { $0.type == "Direction" })
    }
}
