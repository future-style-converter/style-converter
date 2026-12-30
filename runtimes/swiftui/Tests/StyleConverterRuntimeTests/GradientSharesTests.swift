//
//  GradientSharesTests.swift
//  Wave 61: stops of a gradient that mix a share and a length (css-images-4 §3.5.1). Twin: GradientSharesTest.kt.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class GradientSharesTests: XCTestCase {

    /// Where the stops of `text` stand on a line of `line` px, in px.
    private func places(_ text: String, line: Double) -> [Double] {
        guard let layers = WrittenValue.typed(IRProperty(type: "BackgroundImage", data: .array([.object(["raw": .string(text)])])), LengthText.Bases()),
              let stops = layers.arrayValue?.last?["stops"]?.arrayValue else { return [] }
        return GradientStopResolver.fixup(BackgroundImageExtractor.parseStops(stops).stops, lengthPx: line).map { ($0.loc * line * 100).rounded() / 100 }
    }

    func testAStopCountsFromTheLine() {
        XCTAssertEqual(places("linear-gradient(to right, #c44 32px, #3b82c4 calc(100% - 32px))", line: 150), [32, 118])
        XCTAssertEqual(places("linear-gradient(#c44 calc(50% - 8px), #3b82c4 calc(50% + 8px))", line: 40), [12, 28])
        XCTAssertEqual(places("linear-gradient(45deg, #c44 min(50%, 30px), #3b82c4 max(60%, 40px))", line: 50), [25, 40])
        XCTAssertEqual(places("radial-gradient(circle 80px, #c44 calc(50% - 8px), #3b82c4)", line: 80), [32, 80])
    }

    /// Around a circle an angle is a share.
    func testAConicStopMixesAShareAndAnAngle() {
        XCTAssertEqual(places("conic-gradient(#c44 calc(25% + 10deg), #3b82c4 calc(75% - 10deg))", line: 360), [100, 260])
        XCTAssertEqual(places("conic-gradient(#c44 90deg, #3b82c4 calc(0.5turn + 10%))", line: 360), [90, 216])
    }

    /// Two places, a hint in the middle, a picture above: the layer is drawn.
    func testTheLayerStays() {
        XCTAssertEqual(places("url(a.png), linear-gradient(#c44 10px calc(50% - 5px), #393)", line: 100), [10, 45, 100])
        XCTAssertEqual(places("linear-gradient(#c44, calc(50% - 30px), #3b82c4)", line: 100), [0, 100])
        // A number is no place: Chrome drops this one too.
        XCTAssertEqual(places("linear-gradient(#c44 calc(5), #3b82c4)", line: 100), [])
    }

    /// A picture above such a gradient keeps its place in the list, with the shape of the converter.
    func testAPictureKeepsItsPlace() throws {
        for address in ["a.png", "data:image/png,%89"] {
            let raw = IRValue.array([.object(["raw": .string("url(\(address)), linear-gradient(#ddd, #bbb calc(10px + 50%))")])])
            let typed = try XCTUnwrap(WrittenValue.typed(IRProperty(type: "BackgroundImage", data: raw), LengthText.Bases()))
            let read = try XCTUnwrap(BackgroundImageExtractor.extract(from: [IRProperty(type: "BackgroundImage", data: typed)]))
            XCTAssertEqual(read.layers.count, 2)
            XCTAssertEqual(read.layers.first, .url(address))
        }
    }

    /// The last 40px of a masked row fade.
    func testAMaskCountsFromItsLine() throws {
        func stop(_ alpha: Double, _ place: IRValue?) -> IRValue {
            .object(["color": .object(["srgb": .object(["r": .int(0), "g": .int(0), "b": .int(0), "a": .double(alpha)])]),
                     "position": .null].merging(place.map { ["positionLength": $0] } ?? [:]) { $1 })
        }
        let fields: [String: IRValue] = ["stops": .array([stop(1, .object(["expr": .string("calc(100% - 40px)")])), stop(0, nil)])]
        guard case .atLengths(let angle, let shape, let stops, let repeating)? = MaskStopLengths.layer("linear-gradient", angleDeg: 90, fields)
        else { return XCTFail("the mask does not wait for its box") }
        let placed = MaskStopLengths.placed(angleDeg: angle, shape: shape, stops: stops, repeating: repeating, size: CGSize(width: 160, height: 20))
        guard case .linearGradient(_, let shares, false) = placed else { return XCTFail("no linear gradient") }
        XCTAssertEqual(shares[0].location, 0.75, accuracy: 1e-6)
        XCTAssertEqual(shares[shares.count - 1].location, 1, accuracy: 1e-6)
    }
}
