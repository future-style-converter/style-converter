//
//  RootTileTests.swift — wave 64: a page's background picture is as high as
//  <html>, not as the screen. SEEN FAILING without RootTile.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class RootTileTests: XCTestCase {
    private let gradient = BackgroundImageLayer.linear(angleDeg: 180, stops: [])
    private let file = BackgroundImageLayer.url("a.png")

    func testAGradientFillsTheBoxOfTheRoot() {
        let whole = BackgroundSizeLayer.explicit(w: .percent(100), h: .px(200))
        XCTAssertEqual(RootTile.size(nil, of: gradient, high: 200), whole)
        XCTAssertEqual(RootTile.size(.auto, of: gradient, high: 200), whole)
        XCTAssertEqual(RootTile.size(.cover, of: gradient, high: 200), whole)
        XCTAssertEqual(RootTile.size(.explicit(w: .px(40), h: .auto), of: gradient, high: 200), .explicit(w: .px(40), h: .px(200)))
    }

    func testAShareCountsFromTheRootAndALengthStays() {
        XCTAssertEqual(RootTile.size(.explicit(w: .percent(100), h: .percent(50)), of: file, high: 200), .explicit(w: .percent(100), h: .px(100)))
        XCTAssertEqual(RootTile.size(.explicit(w: .auto, h: .px(30)), of: gradient, high: 200), .explicit(w: .auto, h: .px(30)))
    }

    func testAFileWithoutAHeightKeepsItsOwn() {
        XCTAssertEqual(RootTile.size(.cover, of: file, high: 200), .cover)
        XCTAssertNil(RootTile.size(nil, of: file, high: 200))
    }
}
