//
//  NormalLineBoxSeamTests.swift — wave 56 (lane L18, U3).
//
//  The label's use of Blink's rounded `line-height: normal` box, on pixels,
//  over verbatim per-test IR: it sets the block's height, and it stands down
//  where TextKit wraps one of our lines again (the reason wave 55's version
//  was reverted: hyphenate-character-002 ios .9534 -> .9165).
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class NormalLineBoxSeamTests: XCTestCase {

    /// css-text/hyphens/hyphenate-character-002's container and its breaks.
    private let hyphenless = #"""
{"irVersion": 2, "minReaderVersion": 2, "components": [{"id": "wpt__css-text__hyphens__hyphenate-character-002__1-185", "name": "wpt__css-text__hyphens__hyphenate-character-002__1", "properties": [{"type": "FontSize", "data": {"px": 16, "original": {"type": "length", "px": 16}}}, {"type": "FontFamily", "data": ["monospace"]}, {"type": "LineHeight", "data": {"multiplier": 1.2, "original": "normal"}}, {"type": "Width", "data": {"type": "length", "original": {"v": 4.5, "u": "CH"}}}, {"type": "Hyphens", "data": "AUTO"}, {"type": "HyphenateCharacter", "data": {"type": "string", "value": ""}}], "text": "implementation initialization realization hyphenation", "meta": {"lang": "en", "runs": [{"text": "implementation"}, {"child": "hyphens__hyphenate-character-002__1__0"}, {"child": "hyphens__hyphenate-character-002__1__1"}, {"text": " initialization"}, {"child": "hyphens__hyphenate-character-002__1__2"}, {"child": "hyphens__hyphenate-character-002__1__3"}, {"text": " realization"}, {"child": "hyphens__hyphenate-character-002__1__4"}, {"child": "hyphens__hyphenate-character-002__1__5"}, {"text": " hyphenation"}]}}, {"id": "hyphens__hyphenate-character-002__1__0-186", "name": "hyphens__hyphenate-character-002__1__0", "properties": [{"type": "Width", "data": {"type": "length", "px": 0}}, {"type": "Height", "data": {"type": "length", "px": 0}}], "slot": {"parent": "wpt__css-text__hyphens__hyphenate-character-002__1-185"}, "meta": {"sourceTag": "br", "role": "line-break", "lang": "en"}}, {"id": "hyphens__hyphenate-character-002__1__1-187", "name": "hyphens__hyphenate-character-002__1__1", "properties": [{"type": "Width", "data": {"type": "length", "px": 0}}, {"type": "Height", "data": {"type": "length", "px": 19.2}}], "slot": {"parent": "wpt__css-text__hyphens__hyphenate-character-002__1-185"}, "meta": {"sourceTag": "br", "role": "line-break", "lang": "en"}}, {"id": "hyphens__hyphenate-character-002__1__2-188", "name": "hyphens__hyphenate-character-002__1__2", "properties": [{"type": "Width", "data": {"type": "length", "px": 0}}, {"type": "Height", "data": {"type": "length", "px": 0}}], "slot": {"parent": "wpt__css-text__hyphens__hyphenate-character-002__1-185"}, "meta": {"sourceTag": "br", "role": "line-break", "lang": "en"}}, {"id": "hyphens__hyphenate-character-002__1__3-189", "name": "hyphens__hyphenate-character-002__1__3", "properties": [{"type": "Width", "data": {"type": "length", "px": 0}}, {"type": "Height", "data": {"type": "length", "px": 19.2}}], "slot": {"parent": "wpt__css-text__hyphens__hyphenate-character-002__1-185"}, "meta": {"sourceTag": "br", "role": "line-break", "lang": "en"}}, {"id": "hyphens__hyphenate-character-002__1__4-190", "name": "hyphens__hyphenate-character-002__1__4", "properties": [{"type": "Width", "data": {"type": "length", "px": 0}}, {"type": "Height", "data": {"type": "length", "px": 0}}], "slot": {"parent": "wpt__css-text__hyphens__hyphenate-character-002__1-185"}, "meta": {"sourceTag": "br", "role": "line-break", "lang": "en"}}, {"id": "hyphens__hyphenate-character-002__1__5-191", "name": "hyphens__hyphenate-character-002__1__5", "properties": [{"type": "Width", "data": {"type": "length", "px": 0}}, {"type": "Height", "data": {"type": "length", "px": 19.2}}], "slot": {"parent": "wpt__css-text__hyphens__hyphenate-character-002__1-185"}, "meta": {"sourceTag": "br", "role": "line-break", "lang": "en"}}]}
"""#

    /// css-text-decor/text-decoration-dotted-002's first block: Arial 92.
    private let dotted = #"""
{"irVersion": 2, "minReaderVersion": 2, "components": [{"id": "wpt__css-text-decor__text-decoration-dotted-002__1-047", "name": "wpt__css-text-decor__text-decoration-dotted-002__1", "properties": [{"type": "FontSize", "data": {"px": 92, "original": {"type": "length", "px": 92}}}, {"type": "FontFamily", "data": ["Arial", "sans-serif"]}, {"type": "LineHeight", "data": {"multiplier": 1.2, "original": "normal"}}, {"type": "Generic", "data": {"propertyName": "-webkit-text-decoration", "rawValue": "dotted red underline", "_unmapped": true}}, {"type": "TextDecorationStyle", "data": "DOTTED"}, {"type": "TextDecorationColor", "data": {"srgb": {"r": 1, "g": 0, "b": 0}, "original": "red"}}, {"type": "TextDecorationLine", "data": ["UNDERLINE"]}, {"type": "MarginTop", "data": {"original": {"v": 0.5, "u": "EM"}}}, {"type": "MarginRight", "data": {"original": {"v": 0.5, "u": "EM"}}}, {"type": "MarginBottom", "data": {"original": {"v": 0.5, "u": "EM"}}}, {"type": "MarginLeft", "data": {"original": {"v": 0.5, "u": "EM"}}}, {"type": "TextDecorationThickness", "data": {"type": "length", "px": 10}}], "text": "foobarbaz", "meta": {"role": "ws-after"}}]}
"""#

    /// One root component as the capture canvas hosts it, on white.
    @MainActor
    private func raster(_ json: String) throws -> RasterImage {
        // Faces another test's document declared must not reach this one.
        DocumentFontRegistry.shared.clear()
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8))
        let view = ComponentHost(component: try XCTUnwrap(doc.components.first))
            .frame(width: 358, alignment: .topLeading)
            .padding(16).background(Color.white)
            .environment(\.styleViewport, CaptureCanvasMirror.viewport)
            .environment(\.wptCaptureMode, true)
            .environment(\.wptBlockFlowFillWidth, 358)
        return try CaptureCanvasMirror.raster(view)
    }

    @MainActor
    func testArialNinetyTwoTakesTheReferenceLineBox() throws {
        // The reference advances 105 px per block (NormalLineBoxTests P2); the
        // raw face lays out on 103. Read from the live face because
        // DocumentFontRegistryTests leaves a deleted copy of Arial registered
        // in this process, which answers to the same name with other metrics.
        let face = try XCTUnwrap(UIFont(name: "ArialMT", size: 92))
        let box = NormalLineBox.blinkLineSpacing(ascender: face.ascender, descender: face.descender,
                                                 leading: face.leading)
        // Plus the 46 px margins and this host's 16 px pads.
        XCTAssertEqual(CGFloat(try raster(dotted).h), box + 2 * 46 + 2 * 16)
    }

    @MainActor
    func testARunTextKitWrapsAgainKeepsItsNaturalHeight() throws {
        // `tation` does not fit 4.5ch and the empty hyphen string left the
        // dictionary no better break, so TextKit adds a line per such word.
        let img = try raster(hyphenless)
        let first = try XCTUnwrap((0..<img.h).first { y in
            (16..<80).contains { CaptureCanvasMirror.rgb(img, $0, y).0 < 128 } })
        // An under-counted pin centres the taller text over its box: the first
        // line then starts above the container's top edge.
        XCTAssertGreaterThanOrEqual(first, 16)
    }
}
