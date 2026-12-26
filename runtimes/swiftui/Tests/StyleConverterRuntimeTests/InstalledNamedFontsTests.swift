//
//  InstalledNamedFontsTests.swift — wave 56 (lane L18, U2).
//
//  A named installed family beats the generic behind it, and
//  `text-underline-offset` places the underline row. Pinned on the VERBATIM
//  per-test IR of css-text-decor/text-decoration-inset-007 and its reference
//  picture: heading ink x 17..<269, underline rows 170-172.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class InstalledNamedFontsTests: XCTestCase {

    /// css-text-decor/text-decoration-inset-007, unedited.
    private let inset007 = #"""
{"irVersion": 2, "minReaderVersion": 2, "components": [{"id": "wpt__css-text-decor__text-decoration-inset-007__0-080", "name": "wpt__css-text-decor__text-decoration-inset-007__0", "properties": [{"type": "BackgroundColor", "data": {"srgb": {"r": 1, "g": 1, "b": 1}, "original": "white"}}, {"type": "Color", "data": {"srgb": {"r": 0, "g": 0, "b": 0}, "original": "black"}}, {"type": "FontFamily", "data": ["times new roman", "serif"]}], "meta": {"role": "body-root"}}, {"id": "wpt__css-text-decor__text-decoration-inset-007__1-081", "name": "wpt__css-text-decor__text-decoration-inset-007__1", "properties": [{"type": "FontFamily", "data": ["times new roman", "serif"]}, {"type": "Color", "data": {"srgb": {"r": 0, "g": 0, "b": 0}, "original": "black"}}], "text": "The underline for \"\u062c\u0644\u062f\u064a brown\" should be offset by 10px to the right, and not interrupted at the direction boundary:", "meta": {"sourceTag": "p", "role": "ws-after"}}, {"id": "wpt__css-text-decor__text-decoration-inset-007__2-082", "name": "wpt__css-text-decor__text-decoration-inset-007__2", "properties": [{"type": "Position", "data": "RELATIVE"}, {"type": "FontFamily", "data": ["times new roman", "serif"]}, {"type": "Color", "data": {"srgb": {"r": 0, "g": 0, "b": 0}, "original": "black"}}]}, {"id": "text-decoration-inset-007__1__0-083", "name": "text-decoration-inset-007__1__0", "properties": [{"type": "Position", "data": "ABSOLUTE"}, {"type": "TextDecorationSkipInk", "data": "NONE"}, {"type": "TextDecorationColor", "data": {"srgb": {"r": 0, "g": 0, "b": 0}, "original": "black"}}, {"type": "TextUnderlineOffset", "data": {"type": "length", "px": 10}}, {"type": "FontSize", "data": {"px": 32, "original": {"type": "length", "px": 32}}}, {"type": "FontWeight", "data": {"weight": 700, "original": "bold"}}, {"type": "MarginTop", "data": {"px": 21.44}}, {"type": "MarginBottom", "data": {"px": 21.44}}], "slot": {"parent": "wpt__css-text-decor__text-decoration-inset-007__2-082"}, "text": "the \u062c\u0644\u062f\u064a brown fox", "meta": {"sourceTag": "h1", "decorations": [{"line": "underline", "color": "black"}]}}]}
"""#

    func testTheFirstAvailableNameWins() {
        // The corpus's own lists: inset-007 / -008, dotted-001 / -002.
        XCTAssertEqual(InstalledNamedFonts.faceName(walk: ["times new roman", "serif"], weight: 400),
                       "TimesNewRomanPSMT")
        XCTAssertEqual(InstalledNamedFonts.faceName(walk: ["times new roman", "serif"], weight: 700),
                       "TimesNewRomanPS-BoldMT")
        XCTAssertEqual(InstalledNamedFonts.faceName(walk: ["Arial", "sans-serif"], weight: nil), "ArialMT")
        // A name nobody has is skipped, a generic ends the search.
        XCTAssertEqual(InstalledNamedFonts.faceName(walk: ["no such family", "arial"], weight: 700),
                       "Arial-BoldMT")
        XCTAssertNil(InstalledNamedFonts.faceName(walk: ["serif", "arial"], weight: 400))
        // Installed in front of ours, but not a checked family: left alone.
        XCTAssertNil(InstalledNamedFonts.faceName(walk: ["Georgia", "arial"], weight: 400))
        // css-text/hyphens/hyphens-auto-control's own list.
        XCTAssertEqual(InstalledNamedFonts.faceName(walk: ["Courier New", "Courier", "monospace"], weight: nil),
                       "CourierNewPSMT")
        XCTAssertNil(InstalledNamedFonts.faceName(walk: ["sans-serif"], weight: 400))
    }

    func testOnlyWptCaptureAndOnlyWithoutADocumentFace() throws {
        let p = try XCTUnwrap(UAHeadingFaceReplay.path(
            inset007, "wpt__css-text-decor__text-decoration-inset-007__1-081").last).properties
        var text = TextConfig()
        InstalledNamedFonts.apply(to: &text, properties: p, enabled: false)
        XCTAssertNil(text.fontFaceName, "outside WPT capture all platforms stay on Inter")
        InstalledNamedFonts.apply(to: &text, properties: p, enabled: true)
        XCTAssertEqual(text.fontFaceName, "TimesNewRomanPSMT")
        // A family the document declared with @font-face keeps its claim.
        text.fontFaceName = "Declared"
        InstalledNamedFonts.apply(to: &text, properties: p, enabled: true)
        XCTAssertEqual(text.fontFaceName, "Declared")
    }

    /// css-fonts-4 §5.2 walks the names in order. The capture host defines
    /// `monospace`, which stands last in hyphens-auto-control's list: the
    /// installed Courier New in front of it wins, and loses behind it.
    func testADocumentFaceWinsOnlyWhenItsNameComesFirst() throws {
        let source = "/System/Library/Fonts/Supplemental/Arial.ttf"
        guard FileManager.default.fileExists(atPath: source) else { throw XCTSkip("no \(source)") }
        let base = FileManager.default.temporaryDirectory
            .appendingPathComponent("w58-\(UUID().uuidString)", isDirectory: true)
        try FileManager.default.createDirectory(at: base, withIntermediateDirectories: true)
        try FileManager.default.copyItem(atPath: source, toPath: base.appendingPathComponent("Face.ttf").path)
        defer {
            DocumentFontRegistry.shared.clear()
            try? FileManager.default.removeItem(at: base)
        }
        DocumentFontRegistry.shared.register(
            [IRFontFace(family: "monospace", src: "Face.ttf")], baseDirectory: base)
        let documentFace = try XCTUnwrap(DocumentFontRegistry.shared.resolvedName(for: "monospace"))

        func face(_ list: String) throws -> String? {
            let json = "[{\"type\": \"FontFamily\", \"data\": \(list)}]"
            let p = try JSONDecoder().decode([IRProperty].self, from: Data(json.utf8))
            var text = TextConfig()
            text.fontFaceName = documentFace             // StyleBuilder's match
            InstalledNamedFonts.apply(to: &text, properties: p, enabled: true)
            return text.fontFaceName
        }
        XCTAssertEqual(try face(#"["Courier New", "Courier", "monospace"]"#), "CourierNewPSMT")
        XCTAssertEqual(try face(#"["monospace", "Courier New"]"#), documentFace)
    }

    /// css-text/hyphens/hyphens-auto-control: a `12ch` box is as wide as
    /// twelve zeros of the face the label paints (Courier New: 0.6001 em).
    func testTheChUnitMeasuresTheNamedFace() throws {
        let p = try JSONDecoder().decode([IRProperty].self, from: Data(#"""
        [{"type": "FontFamily", "data": ["Courier New", "Courier", "monospace"]},
         {"type": "Width", "data": {"type": "length", "original": {"v": 12, "u": "CH"}}}]
        """#.utf8))
        var style = StyleBuilder.build(from: p)
        InstalledNamedFonts.apply(to: &style, properties: p, enabled: true)
        XCTAssertEqual(style.text.fontFaceName, "CourierNewPSMT")
        XCTAssertEqual(try XCTUnwrap(style.spacing.context.chAdvancePx), 9.6016, accuracy: 0.001)
    }

    func testALengthOffsetReplacesTheThicknessGap() {
        // Times New Roman bold 32: ascent 29 -> baseline row 160 on the page,
        // the reference's first underline row is 170.
        XCTAssertEqual(DecorationMetrics.top(kind: .underline, ascentPx: 29, fontSizePx: 32,
                                             explicitThicknessPx: nil, underlineOffsetPx: 10), 39)
        XCTAssertEqual(DecorationMetrics.top(kind: .underline, ascentPx: 29, fontSizePx: 32,
                                             explicitThicknessPx: 10, underlineOffsetPx: 10), 39)
        // The other kinds do not know the property.
        for kind in [DecorationColorOps.LineKind.overline, .lineThrough] {
            XCTAssertEqual(DecorationMetrics.top(kind: kind, ascentPx: 29, fontSizePx: 32,
                                                 explicitThicknessPx: nil, underlineOffsetPx: 10),
                           DecorationMetrics.top(kind: kind, ascentPx: 29, fontSizePx: 32,
                                                 explicitThicknessPx: nil))
        }
        // inset-009: two underlines, one offset, no owner on the wire.
        let u = DecorationColorOps.DecorationLine(kind: .underline, color: nil)
        XCTAssertEqual(DecorationMetrics.ownedUnderlineOffset(10, requests: [u]), 10)
        XCTAssertNil(DecorationMetrics.ownedUnderlineOffset(10, requests: [u, u]))
        // The ranged overlay: the same rule, until a box has a range (and then
        // an offset) of its own.
        XCTAssertNil(DecorationMetrics.rangedUnderlineOffset(10, requests: [u, u]))
        let ranged = DecorationColorOps.DecorationLine(
            kind: .underline, color: nil, extent: DecorationExtent(start: 0, end: 1))
        XCTAssertEqual(DecorationMetrics.rangedUnderlineOffset(10, requests: [u, ranged]), 10)
    }

    func testADroppedOffsetIsReportedOnlyForTheBuiltInUnderline() {
        // A double / wavy underline: SwiftUI draws it and has no offset.
        XCTAssertTrue(DecorationMetrics.reportBuiltInUnderline(
            offsetPx: 10, underline: true, overlayOwnsIt: false))
        // Our own overlay row, no underline, or no offset: nothing is lost.
        XCTAssertFalse(DecorationMetrics.reportBuiltInUnderline(
            offsetPx: 10, underline: true, overlayOwnsIt: true))
        XCTAssertFalse(DecorationMetrics.reportBuiltInUnderline(
            offsetPx: 10, underline: false, overlayOwnsIt: false))
        XCTAssertFalse(DecorationMetrics.reportBuiltInUnderline(
            offsetPx: nil, underline: true, overlayOwnsIt: false))
    }

    /// Both halves at the seam, on pixels.
    @MainActor
    func testInset007HeadingPaintsTimesWithTheUnderlineOnTheReferenceRows() throws {
        // Faces another test's document declared must not reach this one.
        DocumentFontRegistry.shared.clear()
        let host = try XCTUnwrap(UAHeadingFaceReplay.path(
            inset007, "text-decoration-inset-007__1__0-083").first)
        let view = ComponentHost(component: host)
            .frame(width: 358, height: 200, alignment: .topLeading)
            .padding(16).background(Color.white)
            .environment(\.styleViewport, CaptureCanvasMirror.viewport)
            .environment(\.wptCaptureMode, true)
            // The canvas's block width, which the positioned heading fills.
            .environment(\.wptBlockFlowFillWidth, 358)
        let img = try CaptureCanvasMirror.raster(view)
        func ink(_ x: Int, _ y: Int) -> Bool { CaptureCanvasMirror.rgb(img, x, y).0 < 128 }
        // Width: Times New Roman ends at x = 268; New York ran to 316.
        let right = try XCTUnwrap((16..<374).last { x in (16..<140).contains { ink(x, $0) } })
        XCTAssertEqual(Double(right), 268, accuracy: 1.5)
        // The reference: first glyph row 135, underline rows 170-172.
        let top = try XCTUnwrap((0..<200).first { y in (16..<270).contains { ink($0, y) } })
        let line = (0..<200).filter { y in ink(140, y) && ink(200, y) && ink(20, y) }
        XCTAssertEqual(line.map { $0 - top }, [35, 36, 37])
    }
}
