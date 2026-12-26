//
//  CurrentColorLayersTests.swift — wave 58 (lane L11)
//
//  css-color-4 §5: `currentcolor` inside shadows, drop-shadow() and gradients is the element's own colour
//  (css-color/currentcolor-003). Twin: CurrentColorLayersTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class CurrentColorLayersTests: XCTestCase {
    func testEveryLayerGetsTheGreenOfTheElement() throws {
        let span = try XCTUnwrap(FirstLetterLaneDocs.root(FirstLetterLaneDocs.currentColor003).children?.first)
        let layers: Set<String> = ["BoxShadow", "TextShadow", "Filter", "BackgroundImage"]
        let before = span.properties.filter { layers.contains($0.type) }
        XCTAssertEqual(before.filter { "\($0.data)".contains("currentColor") }.count, 4)
        for p in CurrentColorLayers.resolved(span.properties) where layers.contains(p.type) {
            XCTAssertFalse("\(p.data)".contains("currentColor"), p.type)
            XCTAssertTrue("\(p.data)".contains("0.50196"), p.type)
        }
    }
}
