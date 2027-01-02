//
//  PseudoStripesTests.swift
//  Wave 64 — found beside page bodies. Twin: PseudoStripesTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class PseudoStripesTests: XCTestCase {

    private func layer(_ css: String) -> IRValue? {
        guard case .array(let layers)? = PseudoValues.background(css)?.first(where: { $0.type == "BackgroundImage" })?.data else { return nil }
        return layers.first
    }

    /// css-images-3 §3.3, §3.4: `body::after` as a striped bar.
    func testStripesWithStopsInPx() throws {
        let bar = try XCTUnwrap(layer("repeating-linear-gradient(90deg,#e53935 0,#e53935 20px,#fff 20px,#fff 40px)"))
        XCTAssertEqual(bar["type"]?.stringValue, "repeating-linear-gradient")
        guard case .array(let stops)? = bar["stops"] else { return XCTFail("no stops") }
        XCTAssertEqual(stops.map { $0["positionLength"]?["px"]?.doubleValue }, [0, 20, 20, 40])
        XCTAssertEqual(layer("linear-gradient(red, blue 50%)")?["type"]?.stringValue, "linear-gradient")
        XCTAssertNil(layer("repeating-linear-gradient(red, blue 3nonsense)"))
    }

    /// HTML §15.3.7: the browser's 40px are padding of the list, on the side its lines begin.
    func testAListWithoutAPaddingOfItsOwnStandsInByForty() {
        func insets(_ tag: String, _ rtl: Bool, _ own: [IRProperty] = []) -> [Double] {
            let list = IRComponent(id: "l", name: "l", properties: own, selectors: nil, media: nil, children: nil, slot: nil, text: nil,
                                   pseudos: nil, meta: IRMeta(sourceTag: tag, lang: nil))
            let edges = FloatFlowItems.edges(list, width: 300, rtl: rtl).insets
            return [edges.left, edges.right]
        }
        XCTAssertEqual(insets("ul", false), [40, 0])
        XCTAssertEqual(insets("ol", true), [0, 40])
        XCTAssertEqual(insets("div", false), [0, 0])
        XCTAssertEqual(insets("ul", false, [IRProperty(type: "PaddingLeft", data: .object(["px": .double(6)]))]), [6, 0])
    }
}
