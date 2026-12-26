import XCTest
@testable import StyleConverterRuntime

/// Wave 58 (L9 U5) — which boxes hang a marker of their own, and where. Boxes as
/// in the per-test IR of the named documents. Twin: OwnOutsideMarkerTest.kt.
final class OwnOutsideMarkerTests: XCTestCase {

    private func mark(_ props: String, _ rest: String = "") throws -> OwnOutsideMarker.Mark? {
        let json = #"{"id":"a","name":"a","properties":[\#(props)]\#(rest)}"#
        let c = try JSONDecoder().decode(IRComponent.self, from: Data(json.utf8))
        return OwnOutsideMarker.mark(for: c, properties: c.properties, rtl: false)
    }

    private let item = #"{"type":"Display","data":"LIST_ITEM"}"#
    private func p(_ type: String, _ px: Int) -> String { #"{"type":"\#(type)","data":{"px":\#(px)}}"# }

    func testAnOutsideItemByItsOwnDisplayHangsFromItsBorderEdge() throws {
        // css-lists/change-list-style-position-002, the outer box: the overlay
        // starts at the content box, so border and padding are the way out.
        let outer = try XCTUnwrap(mark("\(item),\(p("MarginLeft", 40)),\(p("BorderLeftWidth", 5)),\(p("PaddingLeft", 2))"))
        XCTAssertEqual(outer.insetStart, 7)
        XCTAssertEqual(outer.type, .disc)
        XCTAssertFalse(outer.alignsByBaseline)
        // css-display/display-flow-root-list-item-001, the third box.
        let flowRoot = item.replacingOccurrences(of: "LIST_ITEM", with: "FLOW_ROOT_LIST_ITEM")
        let third = try XCTUnwrap(mark("\(flowRoot),\(p("BorderLeftWidth", 1))", #","text":"x","meta":{"sourceTag":"span"}"#))
        XCTAssertEqual(third.insetStart, 1)
        XCTAssertTrue(third.alignsByBaseline)
        // css-anchor-position/anchor-position-multicol-011: the "y" is in column two.
        let columns = #",{"type":"ColumnCount","data":{"type":"count","value":2}}"#
        XCTAssertEqual(try mark(item + columns, #","text":"y""#)?.alignsByBaseline, false)
    }

    /// Wave 58 (L47) — SEEN FAILING without the log lines.
    func testAMarkerThatIsNotDrawnSaysWhy() throws {
        func isLogged(_ why: String, _ props: String, _ rest: String = "") throws -> Bool {
            PropertyTracker._resetForTests()
            XCTAssertNil(try mark(props, rest))
            return !PropertyTracker.logOnce(key: "own-outside-marker:\(why)", message: "dup")
        }
        func em(_ type: String) -> String { #"{"type":"\#(type)","data":{"original":{"v":2,"u":"EM"}}}"# }
        // <div style="display:list-item; margin-left:2em">
        for type in ["MarginLeft", "MarginTop", "PaddingTop", "PaddingLeft"] {
            XCTAssertTrue(try isLogged(type, item + "," + em(type)), type)
        }
        XCTAssertTrue(try isLogged("all", #"{"type":"All","data":"INITIAL"},"# + item))
        XCTAssertTrue(try isLogged("out-of-flow", item + #",{"type":"Position","data":"ABSOLUTE"}"#))
        XCTAssertTrue(try isLogged("content", item, ##","pseudos":{"marker":{"properties":{"content":"\"x\""}}}"##))
        // Here CSS has no marker either.
        XCTAssertFalse(try isLogged("content", item, #","pseudos":{"marker":{"properties":{"content":"none"}}}"#))
    }

    func testEveryBoxWithoutAMarkerOfThisKindIsLeftAlone() throws {
        XCTAssertNil(try mark(#"{"type":"Display","data":"BLOCK"}"#))
        // An <li> in a list is marked by its list.
        XCTAssertNil(try mark(item, #","meta":{"sourceTag":"li"}"#))
        // css-lists/change-list-style-position-003: `inside` is a line of its own.
        XCTAssertNil(try mark(item + #",{"type":"ListStylePosition","data":"INSIDE"}"#))
        XCTAssertNil(try mark(item + #",{"type":"ListStyleType","data":"none"}"#))
        // css-lists/counter-reset-reversed-list-item.
        XCTAssertNil(try mark(item, #","pseudos":{"marker":{"properties":{"content":"none"}}}"#))
        // css-pseudo/first-letter-list-item-dynamic-001: its own clip hides it.
        XCTAssertNil(try mark(item + #",{"type":"OverflowX","data":"AUTO"},{"type":"OverflowY","data":"AUTO"}"#))
        // css-cascade/all-prop-001: `all` takes the display back.
        XCTAssertNil(try mark(item + #",{"type":"All","data":"INITIAL"}"#))
        XCTAssertNil(try mark(item + #",{"type":"MarginLeft","data":"auto"}"#))
        XCTAssertNil(try mark(item + #",{"type":"Position","data":"ABSOLUTE"}"#))
    }

    func testFlowRootListItemIsAListItemForAnLiToo() {
        let own = [IRProperty(type: "Display", data: .string("FLOW_ROOT_LIST_ITEM"))]
        XCTAssertFalse(ListItemMarkerGate.displayTakesMarkerAway(own))
    }
}
