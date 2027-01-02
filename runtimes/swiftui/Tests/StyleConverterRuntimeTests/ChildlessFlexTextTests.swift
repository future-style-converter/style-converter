//
//  ChildlessFlexTextTests.swift
//  Wave 56 (lane L15, U5) — align-items places a flex row's own text. The
//  document is the first box of css-images/gradient/gradient-analogous-
//  missing-components-004's per-test IR from the wave-56 opening run,
//  verbatim: a 200x50 flex row, align-items center, holding only text.
//  Twin: ChildlessFlexTextTest.kt.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class ChildlessFlexTextTests: XCTestCase {

    /// Decode a captured v2 document (IRDocument composes the slots); its first root.
    private func root(_ doc: String) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[0]
    }

    /// First and last raster row holding text ink, over the box's 200x50 area. The gradient runs left to
    /// right, so every row of the bare box is identical: a pixel far from the bottom row's is a glyph.
    @MainActor
    private func inkRows(capture: Bool) throws -> (first: Int, last: Int) {
        let img = try CaptureCanvasMirror.raster(
            ComponentHost(component: try root(doc))
                .frame(width: 220, height: 120, alignment: .topLeading)
                .background(Color.white)
                .environment(\.wptCaptureMode, capture))
        let ink = (0..<49).filter { y in
            (0..<200).contains { x in
                let i = (y * img.w + x) * 4, bare = (49 * img.w + x) * 4
                return (0..<3).contains { abs(Int(img.px[i + $0]) - Int(img.px[bare + $0])) > 60 }
            }
        }
        return (try XCTUnwrap(ink.first), try XCTUnwrap(ink.last))
    }

    /// Product path: the 20px line sits at (50 - 20) / 2 = 15, so its glyphs lie inside rows 15..35.
    @MainActor
    func testTextIsCentredInCaptureMode() throws {
        let ink = try inkRows(capture: true)
        XCTAssertGreaterThanOrEqual(ink.first, 15)
        XCTAssertLessThan(ink.last, 35)
    }

    /// The dark stage keeps the text at the top, as the web harness does.
    @MainActor
    func testDarkStageKeepsTheTop() throws {
        XCTAssertLessThan(try inkRows(capture: false).first, 15)
    }

    func testEveryOtherShapeKeepsTheTop() throws {
        let box = try root(doc)
        func place(_ type: String, _ value: String) -> Alignment? {
            ChildlessFlexText.crossPlace(box, effective: box.properties + [IRProperty(type: type, data: .string(value))])
        }
        XCTAssertEqual(place("AlignItems", "CENTER"), .leading)
        XCTAssertEqual(place("AlignItems", "FLEX_END"), .bottomLeading)
        // self-end is the bottom edge too: a horizontal row's item ends downwards.
        XCTAssertEqual(place("AlignItems", "SELF_END"), .bottomLeading)
        // Start-like alignment, a column, a wrapping row, a block, a vertical flow.
        XCTAssertNil(place("AlignItems", "FLEX_START"))
        XCTAssertNil(place("FlexDirection", "COLUMN"))
        XCTAssertNil(place("FlexWrap", "WRAP"))
        XCTAssertNil(place("Display", "BLOCK"))
        XCTAssertNil(place("WritingMode", "VERTICAL_RL"))
        // No definite height: no free space to hand out.
        XCTAssertNil(ChildlessFlexText.crossPlace(box, effective: box.properties.filter { $0.type != "Height" }))
        // Wave 64: a grid area 48px high stretches the box.
        XCTAssertEqual(ChildlessFlexText.crossPlace(box, effective: box.properties.filter { $0.type != "Height" }, isStretched: true), .leading)
    }

    private let doc = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__css-images__gradient__gradient-analogous-missing-components-004__1-045","name":"wpt__css-images__gradient__gradient-analogous-missing-components-004__1","properties":[{"type":"Display","data":"FLEX"},{"type":"AlignItems","data":"CENTER"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundImage","data":[{"type":"linear-gradient","angle":{"deg":90},"stops":[{"color":{"srgb":{"r":0,"g":1,"b":0},"original":{"r":0,"g":255,"b":0}},"position":null},{"color":{"srgb":{"r":1,"g":0,"b":0},"original":{"r":255,"g":0,"b":0}},"position":null}],"interp":"in oklab"}]}],"text":"rgb() contains none","meta":{"role":"ws-after","lang":"en"}}]}
"""##
}
