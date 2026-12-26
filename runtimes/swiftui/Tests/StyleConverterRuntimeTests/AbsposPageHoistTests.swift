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
}
