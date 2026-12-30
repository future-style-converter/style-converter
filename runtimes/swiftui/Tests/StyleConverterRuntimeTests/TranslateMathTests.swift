//
//  TranslateMathTests.swift - wave 61.
//  `calc(100% - 90px)` is a part of the box and pixels, in the longhand and in the function list.
//  Twin: transforms/TranslateLonghandWireTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class TranslateMathTests: XCTestCase {

    private func aggregate(_ type: String, _ json: String) throws -> TransformsAggregate {
        let data = try JSONDecoder().decode(IRValue.self, from: Data(json.utf8))
        return try XCTUnwrap(TransformsExtractor.extract(from: [IRProperty(type: type, data: data)]))
    }

    func testMathWithAPercentageKeepsBothParts() throws {
        let two = try aggregate("Translate", #"{"type":"2d","x":{"type":"length","expr":"calc(100% - 90px)"},"y":{"type":"length","px":4}}"#)
        XCTAssertEqual(two.translate, .translate(x: -90, y: 4, z: 0, xFrac: 1, yFrac: 0))
        let one = try aggregate("Translate", #"{"type":"length","length":{"expr":"calc(50% + 16px)"}}"#)
        XCTAssertEqual(one.translate, .translate(x: 16, y: 0, z: 0, xFrac: 0.5, yFrac: 0))
        let listed = try aggregate("Transform", #"{"type":"functions","list":[{"fn":"translate","x":{"expr":"calc(50% + 16px)"},"y":{"px":3}}]}"#)
        XCTAssertEqual(listed.functions, [.translate(x: 16, y: 3, z: 0, xFrac: 0.5, yFrac: 0)])
    }

    /// `min(50%, 40px)` is no sum of the two: it has no single share.
    func testAMinimumHasNoShare() {
        XCTAssertNil(TranslatePercent.share(.object(["expr": .string("min(50%, 40px)")])))
    }

    /// So the box decides, in the function list and in the longhand (twin of the Compose test).
    func testAnAxisThatComparesAShareWithALength() throws {
        func moved(_ type: String, _ json: String, _ size: CGSize = CGSize(width: 200, height: 40)) throws -> CGPoint {
            let read = try aggregate(type, json)
            let fn = try XCTUnwrap(read.functions.first ?? read.translate)
            guard case .shift = fn else { XCTFail("\(fn)"); return .zero }
            let at = ParentPerspectiveMath.matrix(fn, size: size)
            return CGPoint(x: at.m41, y: at.m42)
        }
        let list = #"{"type":"functions","list":[{"fn":"translate","x":{"expr":"min(50%, 40px)"},"y":{"expr":"calc(50% + 4px)"}}]}"#
        XCTAssertEqual(try moved("Transform", list), CGPoint(x: 40, y: 24))
        XCTAssertEqual(try moved("Transform", list, CGSize(width: 60, height: 40)), CGPoint(x: 30, y: 24))
        let one = #"{"type":"functions","list":[{"fn":"translateX","x":{"expr":"clamp(20px, 5%, 60px)"}}]}"#
        XCTAssertEqual(try moved("Transform", one), CGPoint(x: 20, y: 0))
        let both = #"{"type":"2d","x":{"type":"length","expr":"min(10px, 20%)"},"y":{"type":"percentage","percentage":50}}"#
        XCTAssertEqual(try moved("Translate", both), CGPoint(x: 10, y: 20))
        XCTAssertEqual(try moved("Translate", #"{"type":"length","expr":"min(10px, 20%)"}"#), CGPoint(x: 10, y: 0))
    }
}
