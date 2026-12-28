//
//  ShiftedSpanLineGrowthTests.swift — wave 56 (lane L18, U1).
//
//  A sup / sub member makes its line box taller (CSS 2.1 §10.8.1). Pinned on
//  the VERBATIM per-test IR of css-text-decor/text-decoration-inset-005,
//  against the reference picture: heading line top 129.44, baselines on rows
//  167 and 213. Twin of ShiftedSpanLineGrowthTest.kt — same numbers.
//

import CoreText
import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class ShiftedSpanLineGrowthTests: XCTestCase {

    /// The folded heading exactly as the renderer folds it.
    private func folded() throws -> InlineRunFlow.Folded {
        let s = try UAHeadingFaceReplay.site(UAHeadingFaceWire.inset005,
                                             "text-decoration-inset-005__1__0-069")
        return try XCTUnwrap(UAHeadingFaceReplay.fold(s.component, s.mergedPreUA))
    }

    /// The label's own call for the wrapped 2em heading.
    private func edges(_ display: String = "the ultra-quick brown\nfox",
                       scales: Bool = true) throws -> [ShiftedSpanLineGrowth.Edge] {
        let f = try folded()
        return ShiftedSpanLineGrowth.perLine(displayText: display, original: f.text, spans: f.spans,
                                             fontSizePx: 32, lineHeightPx: 40, lineHeightScales: scales)
    }

    func testInset005GrowsOnlyTheLineWithTheShiftedMembers() throws {
        let e = try edges()
        XCTAssertEqual(e.count, 2)
        // sup: floor(26 + (33.33 − 32) / 2) = 26, raised 32/3 + 1, over the strut's 31.
        XCTAssertEqual(e[0].top, 6.6667, accuracy: 0.001)
        // sub: 33.33 − 26 = 7.33, lowered 32/5 + 1, under the strut's 9.
        XCTAssertEqual(e[0].bottom, 5.7333, accuracy: 0.001)
        XCTAssertEqual(e[1], ShiftedSpanLineGrowth.Edge(), "'fox' has no shifted member")
        // The reference's rows: 129.44 + 31 + growth, then one more line of 40.
        let first = 129.44 + 31 + ShiftedSpanLineGrowth.baselineDrop(e, line: 0)
        let second = 129.44 + 40 + 31 + ShiftedSpanLineGrowth.baselineDrop(e, line: 1)
        XCTAssertEqual([first.rounded(), second.rounded()], [167, 213])
        // A one-line clamp counts one line's growth only.
        XCTAssertEqual(ShiftedSpanLineGrowth.total(e, lineCount: 1), 12.4, accuracy: 0.001)
    }

    func testALengthLineHeightIsInheritedAsIs() throws {
        // The sup keeps L = 40: floor(26 + 4) = 30, raised 11.67, over 31.
        XCTAssertEqual(try edges(scales: false)[0].top, 10.6667, accuracy: 0.001)
    }

    /// block-ellipsis-007: a 24 px word makes its 20 px line 30 px high.
    /// Strut 16 / 4; the word floor(23 + (30 − 29) / 2) = 23 / 7 (wave 58, L11 U8).
    func testABiggerMemberGrowsItsLine() {
        var big = InlineSpanRing.Style()
        big.fontSizePx = 24
        let edges = ShiftedSpanLineGrowth.perLine(
            displayText: "Line 1\nLine 2", original: "Line 1 Line 2",
            spans: [InlineRunFlow.Span(start: 0, end: 6, style: big, statedLossTypes: [])],
            fontSizePx: 16, lineHeightPx: 20, lineHeightScales: true)
        XCTAssertEqual(edges, [ShiftedSpanLineGrowth.Edge(top: 7, bottom: 3), ShiftedSpanLineGrowth.Edge()])
    }

    func testNothingGrowsWithoutAShiftedMemberOrALineBox() throws {
        let f = try folded()
        XCTAssertEqual(ShiftedSpanLineGrowth.perLine(
            displayText: f.text, original: f.text, spans: nil,
            fontSizePx: 32, lineHeightPx: 40, lineHeightScales: true), [])
        // `line-height: normal`: SwiftUI's natural line already grows.
        XCTAssertEqual(ShiftedSpanLineGrowth.perLine(
            displayText: f.text, original: f.text, spans: f.spans,
            fontSizePx: 32, lineHeightPx: nil, lineHeightScales: true), [])
    }

    /// The label's flag, from the corpus's four `line-height` wires.
    func testOnlyANumberScalesWithTheMember() {
        func isNumber(_ data: IRValue) -> Bool {
            StyleBuilder.build(from: [IRProperty(type: "LineHeight", data: data)]).text.lineHeightIsNumber
        }
        XCTAssertTrue(isNumber(.object(["multiplier": .double(1.25), "original": .object([
            "type": .string("number"), "value": .double(1.25)])])))
        // §10.8.1: these two are inherited as the computed length.
        XCTAssertFalse(isNumber(.object(["original": .object([
            "type": .string("length"), "px": .double(32)])])))
        XCTAssertFalse(isNumber(.object(["multiplier": .double(1.5), "original": .object([
            "type": .string("percentage"), "value": .double(150)])])))
        // The keyword is not a number (its 1.2 is a stand-in on the wire).
        XCTAssertFalse(isNumber(.object(["multiplier": .double(1.2), "original": .string("normal")])))
    }

    /// The seam, on pixels: the real document's positioned heading, painted in
    /// WPT capture. Without the growth in the pin the word "the" sits 6 px high.
    @MainActor
    func testInset005HeadingBaselineSitsOnTheReferenceRow() throws {
        try assertHeadingOnTheReferenceRow(UAHeadingFaceWire.inset005)
        // The same heading with the reference's 1.25 DECLARED as a number: CSS
        // gives the same picture. Taken as a length, the line grows 19 px, not 12.
        let position = #"{"type":"Position","data":"ABSOLUTE"}"#
        let number = #",{"type":"LineHeight","data":{"multiplier":1.25,"original":{"type":"number","value":1.25}}}"#
        let declared = UAHeadingFaceWire.inset005.replacingOccurrences(of: position, with: position + number)
        XCTAssertNotEqual(declared, UAHeadingFaceWire.inset005)
        try assertHeadingOnTheReferenceRow(declared)
    }

    @MainActor
    private func assertHeadingOnTheReferenceRow(_ document: String) throws {
        // The harness registers Inter at launch; a test bundle has to do it.
        let repo = URL(fileURLWithPath: #filePath).deletingLastPathComponent()
            .deletingLastPathComponent().deletingLastPathComponent()
            .deletingLastPathComponent().deletingLastPathComponent()
        let fonts = ["Inter-Regular", "Inter-Bold"].map {
            repo.appendingPathComponent("runtimes/swiftui/Sources/StyleConverterRuntime/Resources/Fonts/\($0).otf") }
        for url in fonts { CTFontManagerRegisterFontsForURL(url as CFURL, .process, nil) }
        defer { for url in fonts { CTFontManagerUnregisterFontsForURL(url as CFURL, .process, nil) } }
        let host = try XCTUnwrap(UAHeadingFaceReplay.path(
            document, "text-decoration-inset-005__1__0-069").first)
        // The relative container at (16, 16) on white; only its heading paints.
        let view = ComponentHost(component: host)
            .frame(width: 358, height: 200, alignment: .topLeading)
            .padding(16).background(Color.white)
            .environment(\.styleViewport, CaptureCanvasMirror.viewport)
            .environment(\.wptCaptureMode, true)
            // The canvas's block width, which the container (and through it the
            // positioned heading) fills.
            .environment(\.wptBlockFlowFillWidth, 358)
        let img = try CaptureCanvasMirror.raster(view)
        // "the" is the only ink left of x = 55 above "fox" (which starts at row 97).
        let rows = (0..<90).filter { y in
            (16..<55).contains { CaptureCanvasMirror.rgb(img, $0, y).0 < 128 } }
        // 16 + 21.44 (UA margin) + 31 + 6.67 = 75.1: the last ink row is 74.
        XCTAssertEqual(Double(try XCTUnwrap(rows.last)), 74, accuracy: 1)
    }

    /// Wave 59: css-text/boundary-shaping-002 and -006, `font: 36px test` (Libertine:
    /// 1832 and 504 / 2048), an "f" raised by 1em and by `super`. The line is
    /// `normal`, 32 + 9 px. Fails with the member's box laid out in Inter.
    func testTheLineGrowsInTheMetricsOfItsOwnFace() {
        let face = ShiftedSpanLineGrowth.Face(ascentEm: 1832.0 / 2048.0, descentEm: 504.0 / 2048.0)
        var style = InlineSpanRing.Style()
        style.shift = InlineSpanRing.VerticalShift(up: true, lengthEm: 1)
        let edge = ShiftedSpanLineGrowth.edge(styles: [style], fontSizePx: 36, lineHeightPx: 41,
                                              lineHeightScales: true, face: face)
        XCTAssertEqual(edge, ShiftedSpanLineGrowth.Edge(top: 36, bottom: 0))
        // A half-leading of another face's metrics would move the line.
        XCTAssertNotEqual(ShiftedSpanLineGrowth.Face.of(name: nil, design: .serif), .inter)
        XCTAssertEqual(ShiftedSpanLineGrowth.Face.of(name: nil, design: .default), .inter)
    }
}
