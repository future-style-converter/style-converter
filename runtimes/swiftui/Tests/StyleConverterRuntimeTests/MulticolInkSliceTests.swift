//
//  MulticolInkSliceTests.swift
//  Wave 56 lane L17 (U1-ios-slices) — children without a declared height,
//  and runs of several children, fragment across the columns on iOS.
//
//  The documents are the per-test IR of tools/titan/runs/wave56-open
//  (css-break), verbatim except that component ids and names are shortened.
//  What each reference shows: block-in-inline-001/002/003 a 100x100 green
//  square; borders-002 a pink-bordered yellow box over columns two to four.
//  What wave56-open iOS painted: one 400px strip in column one (300px of red
//  beside it), and one whole 270px box in column two.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class MulticolInkSliceTests: XCTestCase {

    // MARK: - The documents

    /// css-break/block-in-inline-001
    private static let blockInInline001 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"c111","name":"c111","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"c112","name":"c112","properties":[{"type":"ColumnCount","data":4},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Orphans","data":1},{"type":"Widows","data":1},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"c113","name":"c113","properties":[],"slot":{"parent":"c112"},"meta":{"sourceTag":"span"}},{"id":"c114","name":"c114","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c113"},"meta":{"role":"ws-after"}},{"id":"c115","name":"c115","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c113"},"meta":{"role":"ws-after"}},{"id":"c116","name":"c116","properties":[{"type":"Height","data":{"type":"length","px":150}}],"slot":{"parent":"c115"},"meta":{"role":"ws-after"}},{"id":"c117","name":"c117","properties":[{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c115"}},{"id":"c118","name":"c118","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c113"}}]}
        """#

    /// css-break/block-in-inline-002
    private static let blockInInline002 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"c119","name":"c119","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"c120","name":"c120","properties":[{"type":"ColumnCount","data":4},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Orphans","data":1},{"type":"Widows","data":1},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"c121","name":"c121","properties":[],"slot":{"parent":"c120"},"meta":{"sourceTag":"span"}},{"id":"c122","name":"c122","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c121"},"meta":{"role":"ws-after"}},{"id":"c123","name":"c123","properties":[{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c121"},"meta":{"role":"ws-after"}},{"id":"c124","name":"c124","properties":[{"type":"Height","data":{"type":"length","px":250}}],"slot":{"parent":"c123"},"meta":{"role":"ws-after"}},{"id":"c125","name":"c125","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c123"}},{"id":"c126","name":"c126","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c121"}}]}
        """#

    /// css-break/block-in-inline-003
    private static let blockInInline003 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"c127","name":"c127","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"c128","name":"c128","properties":[{"type":"ColumnCount","data":4},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Orphans","data":1},{"type":"Widows","data":1},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"c129","name":"c129","properties":[],"slot":{"parent":"c128"},"meta":{"sourceTag":"span"}},{"id":"c130","name":"c130","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c129"},"meta":{"role":"ws-after"}},{"id":"c131","name":"c131","properties":[{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c129"}},{"id":"c132","name":"c132","properties":[{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"c131"},"meta":{"role":"ws-after"}},{"id":"c133","name":"c133","properties":[{"type":"Height","data":{"type":"length","px":300}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c131"}}]}
        """#

    /// css-break/borders-000
    private static let borders000 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"c311","name":"c311","properties":[],"text":"There should be a yellow box with a hotpink border in the second column.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"c312","name":"c312","properties":[{"type":"ColumnCount","data":4},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":430}},{"type":"Height","data":{"type":"length","px":100}}]},{"id":"c313","name":"c313","properties":[{"type":"Height","data":{"type":"length","px":95}}],"slot":{"parent":"c312"},"meta":{"role":"ws-after"}},{"id":"c314","name":"c314","properties":[{"type":"BorderTopWidth","data":{"px":10}},{"type":"BorderRightWidth","data":{"px":10}},{"type":"BorderBottomWidth","data":{"px":10}},{"type":"BorderLeftWidth","data":{"px":10}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}},{"type":"Height","data":{"type":"length","px":80}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"c312"}}]}
        """#

    /// css-break/borders-002
    private static let borders002 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"c319","name":"c319","properties":[],"text":"There should be a yellow box that starts in the second column and ends in the fourth. The top border should be in the second column, and the bottom border should be in the fourth.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"c320","name":"c320","properties":[{"type":"ColumnCount","data":4},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":430}},{"type":"Height","data":{"type":"length","px":100}}]},{"id":"c321","name":"c321","properties":[{"type":"Height","data":{"type":"length","px":95}}],"slot":{"parent":"c320"},"meta":{"role":"ws-after"}},{"id":"c322","name":"c322","properties":[{"type":"BorderTopWidth","data":{"px":10}},{"type":"BorderRightWidth","data":{"px":10}},{"type":"BorderBottomWidth","data":{"px":10}},{"type":"BorderLeftWidth","data":{"px":10}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}},{"type":"Height","data":{"type":"length","px":250}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"c320"}}]}
        """#

    /// The multicol root of a document (the last root: a paragraph precedes it).
    private func multicol(_ json: String) throws -> IRComponent {
        try XCTUnwrap(JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components.last)
    }

    /// The root on the white 390px WPT canvas, content origin at (16, 16).
    @MainActor
    private func raster(_ json: String) throws -> RasterImage {
        try CaptureCanvasMirror.raster(
            ComponentHost(component: try multicol(json))
                .frame(maxWidth: 358, alignment: .topLeading)
                .padding(16)
                .frame(width: 390, height: 600, alignment: .topLeading)
                .background(Color.white)
                .environment(\.styleViewport, CaptureCanvasMirror.viewport)
                .environment(\.wptCaptureMode, true))
    }

    // MARK: - The height proof

    func testUndeclaredHeightsAreProvenFromTheChildren() throws {
        // 50 + 100 + 50 of flow, but the middle box holds 150 + 200.
        let c1 = try XCTUnwrap(multicol(Self.blockInInline001).children?.first)
        XCTAssertEqual(MulticolInkExtent.extent(of: c1, lineWidthPx: 25, fontSizePx: 16),
                       .init(flowPx: 200, inkPx: 400))
        XCTAssertEqual(MulticolInkExtent.undeclaredInkPx(of: c1), 400)
        let c2 = try XCTUnwrap(multicol(Self.blockInInline002).children?.first)
        XCTAssertEqual(MulticolInkExtent.undeclaredInkPx(of: c2), 400)
        let c3 = try XCTUnwrap(multicol(Self.blockInInline003).children?.first)
        XCTAssertEqual(MulticolInkExtent.undeclaredInkPx(of: c3), 400)
    }

    func testBorderBandsCountAndDeclaredHeightsAreLeftToThePlan() throws {
        // borders-002's box: 250 of content plus two 10px borders.
        let box = try XCTUnwrap(multicol(Self.borders002).children?.last)
        XCTAssertEqual(MulticolInkExtent.extent(of: box, lineWidthPx: 100, fontSizePx: 16),
                       .init(flowPx: 270, inkPx: 270))
        XCTAssertNil(MulticolInkExtent.undeclaredInkPx(of: box))
    }

    func testUnprovableShapesAnswerNil() throws {
        func nilFor(_ properties: String, text: String = "null", line: UInt = #line) throws {
            let c = try JSONDecoder().decode(IRComponent.self, from: Data(
                #"{"id":"a","name":"a","properties":[\#(properties)],"text":\#(text)}"#.utf8))
            XCTAssertNil(MulticolInkExtent.extent(of: c, lineWidthPx: 100, fontSizePx: 16), line: line)
        }
        let h = #"{"type":"Height","data":{"type":"length","px":50}}"#
        // Boxes outside the flow, floats, moved, clipped and capped boxes.
        try nilFor(h + #",{"type":"Position","data":"ABSOLUTE"}"#)
        try nilFor(h + #",{"type":"Float","data":"LEFT"}"#)
        try nilFor(h + #",{"type":"MarginTop","data":{"px":10}}"#)
        try nilFor(h + #",{"type":"OverflowY","data":"HIDDEN"}"#)
        try nilFor(h + #",{"type":"MaxHeight","data":{"type":"length","px":10}}"#)
        try nilFor(h + #",{"type":"Contain","data":["SIZE"]}"#)
        // Other layout rules, and an inline-block that shares its line.
        try nilFor(h + #",{"type":"Display","data":"FLEX"}"#)
        try nilFor(h + #",{"type":"Display","data":"INLINE_BLOCK"}"#)
        // Heights and text that need a layout pass.
        try nilFor(#"{"type":"Height","data":{"type":"percentage","value":50}}"#)
        try nilFor("", text: #""word""#)
        try nilFor(h, text: #""two words""#)
    }

    func testTextIsHeldAgainstTheBoxesOwnWidth() throws {
        func extent(_ properties: String, text: String = #""a b""#) throws -> MulticolInkExtent.Extent? {
            let box = try JSONDecoder().decode(IRComponent.self, from: Data(
                #"{"id":"a","name":"a","properties":[\#(properties)],"text":\#(text)}"#.utf8))
            return MulticolInkExtent.extent(of: box, lineWidthPx: 100, fontSizePx: 16)
        }
        let tall = #"{"type":"Height","data":{"type":"length","px":40}},"#
        func width(_ px: Int) -> String { #"{"type":"Width","data":{"type":"length","px":\#(px)}}"# }
        let proven = MulticolInkExtent.Extent(flowPx: 40, inkPx: 40)
        // "a b" needs at most 48px: one line in a 60px box …
        XCTAssertEqual(try extent(tall + width(60)), proven)
        // … but not in a 20px box, where it wraps and may run out below.
        XCTAssertNil(try extent(tall + width(20)))
        // Side padding narrows the line like a width does.
        XCTAssertNil(try extent(tall + #"{"type":"PaddingLeft","data":{"type":"length","px":60}}"#))
        // A width that needs a layout pass proves no line at all …
        let half = #"{"type":"Width","data":{"type":"percentage","value":50}}"#
        XCTAssertNil(try extent(tall + half))
        // … yet it does not matter to a box without text.
        XCTAssertEqual(try extent(tall + half, text: "null"), proven)
    }

    func testTextIsHeldAgainstItsParentsWidthToo() throws {
        // The narrow box is the PARENT; its child declares no width.
        func extent(parentWidth px: Int) throws -> MulticolInkExtent.Extent? {
            MulticolInkExtent.extent(of: try multicol(#"""
                {"irVersion":2,"minReaderVersion":2,"components":[{"id":"p","name":"p","properties":[{"type":"Width","data":{"type":"length","px":\#(px)}}]},{"id":"c","name":"c","properties":[{"type":"Height","data":{"type":"length","px":40}}],"text":"a b","slot":{"parent":"p"}}]}
                """#), lineWidthPx: 100, fontSizePx: 16)
        }
        XCTAssertNotNil(try extent(parentWidth: 60))
        XCTAssertNil(try extent(parentWidth: 20))
    }

    // MARK: - The run plan

    /// The plan of a document's multicol root (width and height declared).
    private func plan(_ json: String, width: Double, columns: Int, gap: Double) throws -> MulticolSlicePlan? {
        let children = try multicol(json).children ?? []
        return MulticolSlicePlan.run(
            children: children, specs: MulticolSpannerFlow.specsFor(children: children),
            in: .init(used: .init(count: columns, widthPx: (width - gap * Double(columns - 1)) / Double(columns)),
                      gapPx: gap, widthPx: width, heightPx: 100, fillAuto: true, fontSizePx: 16))
    }

    func testBorders002PushesTheBoxAndCutsItThreeTimes() throws {
        let p = try XCTUnwrap(plan(Self.borders002, width: 430, columns: 4, gap: 10))
        // The childless box moves whole to column two (css-break-3 §4.1) …
        XCTAssertEqual(p.offsetsPx, [0, 100])
        // … and the 370px run then needs all four columns.
        XCTAssertEqual(p.windows.map(\.clipRect.minX), [0, 110, 220, 330])
        XCTAssertEqual(p.windows.map(\.translate.height), [0, -100, -200, -300])
        XCTAssertEqual(p.blockSizePx, 100)
    }

    func testBoxesThatFitWholeKeepTheGreedyLayout() throws {
        // borders-000: 95 + 100, the second box moves whole — nothing is cut.
        XCTAssertNil(try plan(Self.borders000, width: 430, columns: 4, gap: 10))
    }

    // MARK: - The pictures

    /// The green square fills the red container: four 25px slices.
    @MainActor
    func testBlockInInlinePaintsAFullGreenSquare() throws {
        for json in [Self.blockInInline001, Self.blockInInline002, Self.blockInInline003] {
            let img = try raster(json)
            XCTAssertEqual(CaptureCanvasMirror.count(img, (255, 0, 0), tol: 40), 0, "red shows")
            XCTAssertEqual(CaptureCanvasMirror.count(img, (0, 128, 0), tol: 8), 10_000,
                           "exactly the 100x100 square, no ink below it")
        }
    }

    /// Column two starts with the border, column three has none on top,
    /// column four ends it 70px down.
    @MainActor
    func testBorders002PaintsSlicesInColumnsTwoToFour() throws {
        let img = try raster(Self.borders002)
        func isPink(_ x: Int, _ y: Int) -> Bool {
            let c = CaptureCanvasMirror.rgb(img, 16 + x, 16 + y)
            return c.0 > 240 && c.1 < 130 && c.2 > 150
        }
        func isYellow(_ x: Int, _ y: Int) -> Bool {
            CaptureCanvasMirror.rgb(img, 16 + x, 16 + y) == (255, 255, 0)
        }
        func isWhite(_ x: Int, _ y: Int) -> Bool {
            CaptureCanvasMirror.rgb(img, 16 + x, 16 + y) == (255, 255, 255)
        }
        XCTAssertTrue(isPink(160, 5), "top border in column two")
        XCTAssertTrue(isYellow(160, 95), "column two is cut, not closed")
        XCTAssertTrue(isYellow(270, 5) && isYellow(270, 95), "column three is all middle")
        XCTAssertTrue(isYellow(345, 55) && isPink(345, 65), "bottom border in column four")
        XCTAssertTrue(isWhite(345, 75), "the box ends 70px down column four")
        XCTAssertTrue(isWhite(160, 105), "nothing below the 100px container")
    }
}
