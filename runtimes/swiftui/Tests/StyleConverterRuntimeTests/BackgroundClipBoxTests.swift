//
//  BackgroundClipBoxTests.swift
//  Wave 58 lane L28 (A2.6, A2.10) - where a background stops when it is not the border box.
//  Kotlin twin: BackgroundClipBoxTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class BackgroundClipBoxTests: XCTestCase {

    /// The page shows through the gap of the double border: a background that scrolls with
    /// the content ends at the padding edge. Fails when localEndsAtPaddingBox returns false.
    @MainActor
    func testALocalBackgroundEndsAtThePaddingEdge() throws {
        let root = try XCTUnwrap(ComposedRaster.roots(Self.LOCAL).last)
        let img = try ComposedRaster(root, height: 340)
        // 10px double: 3 + 4 + 3, black on white, then the padding.
        XCTAssertEqual(img.rgb(150, 1), [0, 0, 0])
        XCTAssertEqual(img.rgb(150, 5), ComposedRaster.white)
        XCTAssertEqual(img.rgb(150, 20), ComposedRaster.green)
    }

    /// Wave 60: the colour is cut at the box of the last layer (css-backgrounds-3 §2.4).
    func testTheColourHasTheBoxOfTheLastLayer() {
        XCTAssertEqual(BackgroundClipExtractor.oneMode(of: [.contentBox, .paddingBox]), .paddingBox)
        XCTAssertEqual(BackgroundClipExtractor.oneMode(of: [.paddingBox, .borderBox]), .borderBox)
        XCTAssertEqual(BackgroundClipExtractor.oneMode(of: [.contentBox, .contentBox]), .contentBox)
        XCTAssertEqual(BackgroundClipExtractor.oneMode(of: [.text, .borderBox]), .borderBox)
        XCTAssertEqual(BackgroundClipExtractor.oneMode(of: [.borderBox, .contentBox]), .contentBox)
        XCTAssertEqual(BackgroundClipExtractor.oneMode(of: [.text, .text]), .text)
    }

    func testOnlyAScrollContainer() throws {
        let root = try XCTUnwrap(ComposedRaster.roots(Self.LOCAL).last)
        XCTAssertTrue(BackgroundClipBox.localEndsAtPaddingBox(StyleBuilder.build(from: root.properties)))
        let visible = root.properties.filter { !$0.type.hasPrefix("Overflow") }
        XCTAssertFalse(BackgroundClipBox.localEndsAtPaddingBox(StyleBuilder.build(from: visible)))
    }

    /// The clip box of a 100px corner behind a 20px border curves by 80px, not by 100px.
    func testTheClipBoxHasTheInnerRadius() throws {
        let root = try XCTUnwrap(ComposedRaster.roots(Self.PADDING_BOX).last)
        let style = StyleBuilder.build(from: root.properties)
        let insets = StyleBuilder.backgroundClipInsets(style)
        XCTAssertEqual(insets.top, 20)
        let border = CGRect(x: 0, y: 0, width: 80, height: 80)
        let clip = InsetBoxShape(radius: style.borderRadius, bands: insets).path(in: border)
        // Circle of radius 60 around (80, 80): the padding edge of the 80px corner.
        XCTAssertTrue(clip.contains(CGPoint(x: 39, y: 39)))
        XCTAssertFalse(clip.contains(CGPoint(x: 36, y: 36)))
        XCTAssertFalse(clip.contains(CGPoint(x: 61, y: 61)))
    }

    /// Two documents of css-backgrounds, verbatim from wave57-final:
    /// background-attachment-local/attachment-local-clipping-color-4 and
    /// background-clip-padding-box-with-border-radius-002.
    static let LOCAL = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-4__0-049","name":"wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-4__0","properties":[{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"PaddingTop","data":{"px":40}},{"type":"PaddingRight","data":{"px":40}},{"type":"PaddingBottom","data":{"px":40}},{"type":"PaddingLeft","data":{"px":40}},{"type":"BorderTopWidth","data":{"px":10}},{"type":"BorderRightWidth","data":{"px":10}},{"type":"BorderBottomWidth","data":{"px":10}},{"type":"BorderLeftWidth","data":{"px":10}},{"type":"BorderTopStyle","data":"DOUBLE"},{"type":"BorderRightStyle","data":"DOUBLE"},{"type":"BorderBottomStyle","data":"DOUBLE"},{"type":"BorderLeftStyle","data":"DOUBLE"},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderTopLeftRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderTopRightRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderBottomRightRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderBottomLeftRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BackgroundAttachment","data":[{"type":"local"}]},{"type":"BackgroundOrigin","data":[{"type":"border-box"}]},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}]},{"id":"background-attachment-local__attachment-local-clipping-color-4__0__0-050","name":"background-attachment-local__attachment-local-clipping-color-4__0__0","properties":[{"type":"Height","data":{"type":"length","px":500}}],"slot":{"parent":"wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-4__0-049"}},{"id":"background-attachment-local__attachment-local-clipping-color-4__0__0__0-051","name":"background-attachment-local__attachment-local-clipping-color-4__0__0__0","properties":[{"type":"MarginTop","data":{"px":20}}],"slot":{"parent":"background-attachment-local__attachment-local-clipping-color-4__0__0-050"},"text":"Test","meta":{"sourceTag":"p"}}]}
"""#
    static let PADDING_BOX = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-backgrounds__background-clip-padding-box-with-border-radius-002__0-139","name":"wpt__css-backgrounds__background-clip-padding-box-with-border-radius-002__0","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":20}},{"type":"PaddingTop","data":{"px":20}},{"type":"PaddingRight","data":{"px":20}},{"type":"PaddingBottom","data":{"px":20}},{"type":"PaddingLeft","data":{"px":20}},{"type":"BorderTopWidth","data":{"px":20}},{"type":"BorderRightWidth","data":{"px":20}},{"type":"BorderBottomWidth","data":{"px":20}},{"type":"BorderLeftWidth","data":{"px":20}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderTopLeftRadius","data":{"original":{"v":100,"u":"PERCENT"}}},{"type":"BorderTopRightRadius","data":{"px":0}},{"type":"BorderBottomRightRadius","data":{"px":0}},{"type":"BorderBottomLeftRadius","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BackgroundClip","data":["PADDING_BOX"]}]}]}
"""#
}
