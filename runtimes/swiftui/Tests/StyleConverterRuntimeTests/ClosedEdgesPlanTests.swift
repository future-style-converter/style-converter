import XCTest
@testable import StyleConverterRuntime

/// Wave 58 (L9 U6, U7) — a container that lets no margin out still has a collapse
/// plan for its children: its own margin does not matter then, and an
/// inline-block is such a container. Twin: compose ClosedEdgesPlanTest.kt. Real
/// wire, names shortened, some declarations left out.
final class ClosedEdgesPlanTests: XCTestCase {

    private func plan(_ rootProps: String, _ children: String, wpt: Bool = true) throws -> MarginCollapse.Plan? {
        let json = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"r","name":"r","properties":[\#(rootProps)]},\#(children)]}"#
        let c = try XCTUnwrap(JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components.first)
        return MarginCollapse.containerPlan(component: c, style: StyleBuilder.build(from: c.properties),
                                            uaBlockMargins: wpt)
    }

    private let margins = #"{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}}"#
    private func border(_ edge: String) -> String {
        #"{"type":"Border\#(edge)Width","data":{"px":1}},{"type":"Border\#(edge)Style","data":"SOLID"}"#
    }

    /// css-counter-styles/disclosure-styles: a list and a paragraph in a bordered div.
    private let list = #"{"id":"u","name":"u","properties":[],"slot":{"parent":"r"},"meta":{"sourceTag":"ul"}},{"id":"l","name":"l","properties":[],"slot":{"parent":"u"},"text":"closed ltr","meta":{"sourceTag":"li"}}"#
    private let paragraph = #"{"id":"p","name":"p","properties":[],"slot":{"parent":"r"},"text":"closed ltr","meta":{"sourceTag":"p"}}"#

    func testABorderedParentsOwnEmMarginDoesNotCostTheChildrenTheirs() throws {
        let props = "\(margins),\(border("Top")),\(border("Bottom"))"
        let p = try XCTUnwrap(plan(props, "\(list),\(paragraph)"))
        XCTAssertEqual(p.overrides, [MarginCollapseOverride(top: 16, bottom: 0),
                                     MarginCollapseOverride(top: 16, bottom: 16)])
        XCTAssertEqual(p.hoistTop, 0)
        XCTAssertEqual(p.hoistBottom, 0)
    }

    /// Wave 60: 1em is 16px (ComputedLengths), so the open bottom edge can be judged:
    /// the paragraph's 16px leaves through it and meets the box's own 16px.
    func testWithOneOpenEdgeTheEmMarginIsKnown() throws {
        let p = try XCTUnwrap(plan("\(margins),\(border("Top"))", "\(list),\(paragraph)"))
        XCTAssertEqual(p.overrides, [MarginCollapseOverride(top: 16, bottom: 0),
                                     MarginCollapseOverride(top: 16, bottom: 0)])
        XCTAssertEqual(p.hoistTop, 0)
        XCTAssertEqual(p.hoistBottom, 0)
    }

    /// css-cascade/scope-pseudo-element, the third box: a list in an inline-block.
    func testAnInlineBlockKeepsItsChildrensMarginsInside() throws {
        let display = #"{"type":"Display","data":"INLINE_BLOCK"}"#
        let p = try XCTUnwrap(plan(display, list))
        XCTAssertEqual(p.overrides, [MarginCollapseOverride(top: 16, bottom: 16)])
        XCTAssertEqual(p.hoistTop, 0)
        XCTAssertEqual(p.hoistBottom, 0)
        XCTAssertNil(try plan(display, list, wpt: false))
    }
}
