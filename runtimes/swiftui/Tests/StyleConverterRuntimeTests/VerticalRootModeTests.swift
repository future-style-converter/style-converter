//
//  VerticalRootModeTests.swift
//  Wave 57 lane L5 (U1) — the wires that gained a `writing-mode` from <html>:
//  css-writing-modes/img-intrinsic-size-contribution-001 (the image replaced
//  by a box of its size) and dynamic-offset-vrl-rtl-002.
//

import XCTest
@testable import StyleConverterRuntime

final class VerticalRootModeTests: XCTestCase {

    /// The blue-framed grid with an orange-framed child around 200 × 100 px.
    private func grid(_ mode: String) -> String {
        func border(_ side: String, _ color: String) -> String {
            #"{"type":"Border\#(side)Width","data":{"px":1}},{"type":"Border\#(side)Style","data":"SOLID"},{"type":"Border\#(side)Color","data":\#(color)}"#
        }
        func frame(_ color: String) -> String {
            ["Top", "Right", "Bottom", "Left"].map { border($0, color) }.joined(separator: ",")
        }
        let blue = #"{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}"#
        let orange = #"{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}"#
        return #"{"id":"g","name":"g","properties":[\#(frame(blue)),{"type":"Display","data":"GRID"},{"type":"Height","data":{"type":"length","px":150}}\#(mode)]},"#
            + #"{"id":"c","name":"c","slot":{"parent":"g"},"properties":[\#(frame(orange))]},"#
            + #"{"id":"i","name":"i","slot":{"parent":"c"},"properties":[{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":100}}]}"#
    }

    @MainActor
    func testTheGridHugsItsContent() throws {
        // The reference closes the frame around the image: 204 × 152. A
        // horizontal grid, which this was, fills the page.
        let box = try VerticalDocRaster.box(
            grid(#",{"type":"WritingMode","data":"VERTICAL_LR"}"#), VerticalDocRaster.isBlue)
        XCTAssertEqual(box, CGRect(x: 0, y: 0, width: 204, height: 152))
        XCTAssertEqual(try VerticalDocRaster.box(grid(""), VerticalDocRaster.isBlue).width, 358)
    }

    @MainActor
    func testAnAbsoluteBoxWithInsetsKeepsItsPlace() throws {
        func doc(_ mode: String) -> String {
            #"{"id":"p","name":"p","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Direction","data":"RTL"}\#(mode)]},"#
                + #"{"id":"c","name":"c","slot":{"parent":"p"},"properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":70}},{"type":"Top","data":{"px":80}},{"type":"Width","data":{"type":"length","px":10}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}]}"#
        }
        for mode in ["", #",{"type":"WritingMode","data":"VERTICAL_RL"}"#] {
            XCTAssertEqual(try VerticalDocRaster.box(doc(mode), VerticalDocRaster.isBlue),
                           CGRect(x: 70, y: 80, width: 10, height: 10), mode)
        }
    }
}
