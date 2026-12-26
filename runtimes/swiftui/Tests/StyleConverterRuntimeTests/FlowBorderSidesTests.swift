//
//  FlowBorderSidesTests.swift
//  Wave 58 (L6) — the first frame of css-writing-modes/direction-upright-002,
//  drawn. Every expectation is a frame of the reference picture, clockwise from
//  the top. Kotlin twin: FlowBorderSidesTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class FlowBorderSidesTests: XCTestCase {

    @MainActor
    func testTheSidesFollowTheWritingMode() throws {
        // Upright letters make the used direction ltr, in the vertical modes only.
        XCTAssertEqual(try colours("VERTICAL_RL", "RTL"), "orange aqua lime yellow")
        XCTAssertEqual(try colours("VERTICAL_LR", "RTL"), "orange yellow lime aqua")
        XCTAssertEqual(try colours(nil, "RTL"), "aqua orange yellow lime")
        XCTAssertEqual(try colours("SIDEWAYS_RL", "RTL"), "lime aqua orange yellow")
        XCTAssertEqual(try colours("SIDEWAYS_LR", "RTL"), "orange yellow lime aqua")
        XCTAssertEqual(try colours(nil, nil), "aqua lime yellow orange")
    }

    /// The four border colours of the box as drawn at 60 x 40 px, without its margin.
    @MainActor
    private func colours(_ mode: String?, _ direction: String?) throws -> String {
        let root = try XCTUnwrap(ComposedRaster.roots(Self.wire).first)
        var own = root.properties.filter {
            !["WritingMode", "Direction", "Float"].contains($0.type) && !$0.type.hasPrefix("Margin")
        }
        own += try verticalWire(#"{"type":"Width","data":{"type":"length","px":60}}"#)
        own += try verticalWire(#"{"type":"Height","data":{"type":"length","px":40}}"#)
        if let mode { own.append(IRProperty(type: "WritingMode", data: .string(mode))) }
        if let direction { own.append(IRProperty(type: "Direction", data: .string(direction))) }
        let img = try ComposedRaster(root.withProperties(own))
        // An rtl box stands at the right end of the page: find it by its middle row.
        let row = (0..<390).filter { img.rgb($0, 23) != ComposedRaster.white }
        let left = try XCTUnwrap(row.first), right = try XCTUnwrap(row.last)
        let sides = [img.rgb(left + 33, 1), img.rgb(right - 1, 23), img.rgb(left + 33, 44), img.rgb(left + 1, 23)]
        return sides.map { Self.names[$0] ?? "\($0)" }.joined(separator: " ")
    }

    private static let names: [[Int]: String] = [
        [255, 165, 0]: "orange", [0, 255, 255]: "aqua", [0, 255, 0]: "lime", [255, 255, 0]: "yellow",
    ]

    private static let wire = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"n0","name":"n0","properties":[{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.7529411764705882,"g":0.7529411764705882,"b":0.7529411764705882},"original":"silver"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.7529411764705882,"g":0.7529411764705882,"b":0.7529411764705882},"original":"silver"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7529411764705882,"g":0.7529411764705882,"b":0.7529411764705882},"original":"silver"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.7529411764705882,"g":0.7529411764705882,"b":0.7529411764705882},"original":"silver"}},{"type":"Float","data":"LEFT"},{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"original":{"v":1,"u":"EM"}}},{"type":"BorderInlineStartColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderBlockStartColor","data":{"srgb":{"r":0,"g":1,"b":1},"original":"aqua"}},{"type":"BorderInlineEndColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":"lime"}},{"type":"BorderBlockEndColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"TextOrientation","data":"UPRIGHT"},{"type":"Direction","data":"RTL"}],"meta":{"role":"ws-after"}}]}
"""#
}
