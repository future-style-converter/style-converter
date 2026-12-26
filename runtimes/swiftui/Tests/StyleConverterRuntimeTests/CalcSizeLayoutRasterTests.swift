//
//  CalcSizeLayoutRasterTests.swift
//  Wave 58 lane L27: calc-size() in the width, height, min-width and min-height
//  slots, drawn. Every page of this family shows one green square of 100 by 100
//  (WPT reference/ref-filled-green-100px-square.xht). The arithmetic rows are the
//  same in CalcSizeValueTest.kt.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class CalcSizeLayoutRasterTests: XCTestCase {

    /// The box around the green pixels and the number of red ones.
    @MainActor
    private func ink(_ name: String) throws -> (green: CGRect, red: Int) {
        let root = try XCTUnwrap(try CalcSizeAndTextIR.roots(name).last)
        let view = ComponentRenderer(component: root)
            .frame(width: 358, height: 200, alignment: .topLeading)
            .background(Color.white)
            .environment(\.wptCaptureMode, true)
        let renderer = ImageRenderer(content: view)
        renderer.scale = 1
        let cg = try XCTUnwrap(renderer.cgImage)
        var px = [UInt8](repeating: 0, count: cg.width * cg.height * 4)
        let context = try XCTUnwrap(CGContext(
            data: &px, width: cg.width, height: cg.height, bitsPerComponent: 8, bytesPerRow: cg.width * 4,
            space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        context.draw(cg, in: CGRect(x: 0, y: 0, width: cg.width, height: cg.height))
        var green = CGRect.null
        var red = 0
        for y in 0..<cg.height {
            for x in 0..<cg.width {
                let i = (y * cg.width + x) * 4
                let (r, g, b) = (Int(px[i]), Int(px[i + 1]), Int(px[i + 2]))
                if r > 200, g < 60, b < 60 { red += 1 }
                if r < 60, g > 100, b < 60 { green = green.union(CGRect(x: x, y: y, width: 1, height: 1)) }
            }
        }
        return (green, red)
    }

    @MainActor
    private func assertSquare(_ names: [String], file: StaticString = #filePath, line: UInt = #line) throws {
        for name in names {
            let found = try ink(name)
            XCTAssertEqual(found.green, CGRect(x: 0, y: 0, width: 100, height: 100), name, file: file, line: line)
            XCTAssertEqual(found.red, 0, name, file: file, line: line)
        }
    }

    /// `min-width` / `min-height: calc-size(auto, …)` on a flex item whose
    /// container is too small; 007 is `height: calc-size()` with `max-height`.
    @MainActor
    func testFlexItemsTakeTheirCalcSizeMinimum() throws {
        try assertSquare((1...6).map { "calc-size-flex-00\($0)" } + ["calc-size-flex-007", "calc-size-flex-009"])
    }

    /// The ratio gives the preferred size, the content the minimum.
    @MainActor
    func testRatioBoxes() throws {
        try assertSquare((1...5).map { "calc-size-aspect-ratio-00\($0)" })
    }

    /// The two 20px boxes stand side by side: 20 is the min-content width, 40
    /// the max-content width, and `fit-content` around them clamps.
    @MainActor
    func testContentSizesOfTwoInlineBlocks() throws {
        try assertSquare((1...6).map { "calc-size-min-max-sizes-00\($0)" })
    }

    // MARK: - Arithmetic (twin rows in CalcSizeValueTest.kt)

    private func value(_ basis: CalcSizeBasis, _ factor: CGFloat = 1, _ offset: CGFloat = 0) -> CalcSizeValue {
        CalcSizeValue(basis: basis, factor: factor, offsetPx: offset)
    }

    func testPreferredBasis() {
        let row = { (basis: CalcSizeBasis, available: CGFloat?) in
            self.value(basis).preferredBasis(min: 20, max: 40, available: available)
        }
        XCTAssertEqual(row(.fitContent, 0), 20)
        XCTAssertEqual(row(.fitContent, 30), 30)
        XCTAssertEqual(row(.fitContent, 200), 40)
        XCTAssertEqual(row(.fitContent, nil), 40)
        XCTAssertEqual(row(.auto, nil), 40)
        XCTAssertEqual(row(.minContent, 200), 20)
        XCTAssertEqual(row(.maxContent, 0), 40)
    }

    func testMinimum() {
        let used = { (v: CalcSizeValue, specified: CGFloat?, ratio: Bool, content: CGFloat) in
            v.usedAsMinimum(specified: specified, fromRatio: ratio, natural: content,
                            min: content, max: content, available: 0)
        }
        // flex-001, -002, -003, -009.
        XCTAssertEqual(used(value(.auto, 1, 20), nil, false, 80), 100)
        XCTAssertEqual(used(value(.auto, 1, 40), 60, false, 80), 100)
        XCTAssertEqual(used(value(.auto, 1, 40), 80, false, 60), 100)
        XCTAssertEqual(used(value(.auto, 2, 0), 80, false, 50), 100)
        // aspect-ratio-003: the ratio size 50 is not the content's minimum 150.
        XCTAssertEqual(used(value(.auto, 1, -50), 50, true, 150), 100)
        // A preferred size above the floor stays.
        XCTAssertEqual(used(value(.auto, 1, 10), 200, false, 80), 200)
    }
}
