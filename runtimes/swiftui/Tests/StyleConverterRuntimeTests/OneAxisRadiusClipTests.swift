//
//  OneAxisRadiusClipTests.swift
//  Wave 58 lane L28 (A9.5) - a box that clips one axis does not clip its content at its
//  border radius. Fails with `ownOverflowClips` at the radius call site. Kotlin twin:
//  OneAxisRadiusClipTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class OneAxisRadiusClipTests: XCTestCase {

    /// The green child is a full square; the wheat circle that holds it clips sideways only.
    @MainActor
    func testClip008KeepsTheSquareChild() throws {
        let img = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(Self.DOC).last), height: 120)
        for (x, y) in [(1, 1), (98, 1), (1, 98), (98, 98), (50, 50)] {
            XCTAssertEqual(img.rgb(x, y), ComposedRaster.green, "(\(x), \(y))")
        }
    }

    func testBothAxesKeepTheRoundedClip() {
        var cfg = VisibilityConfig()
        cfg.touched = true
        cfg.overflowX = .hidden
        // hidden + visible computes to hidden + auto (css-overflow-3 §3.1): both clip.
        XCTAssertTrue(StyleBuilder.ownOverflowClipIsRounded(cfg))
        cfg.overflowX = .clip
        XCTAssertFalse(StyleBuilder.ownOverflowClipIsRounded(cfg))
        XCTAssertTrue(StyleBuilder.ownOverflowClips(cfg))
    }

    /// css-overflow/clip-008, verbatim from wave57-final.
    static let DOC = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__clip-008__0-045","name":"wpt__css-overflow__clip-008__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-overflow__clip-008__1-046","name":"wpt__css-overflow__clip-008__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"clip-008__1__0-047","name":"clip-008__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"OverflowX","data":"CLIP"},{"type":"BackgroundColor","data":{"srgb":{"r":0.9607843137254902,"g":0.8705882352941177,"b":0.7019607843137254},"original":"wheat"}},{"type":"BorderTopLeftRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderTopRightRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderBottomRightRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderBottomLeftRadius","data":{"original":{"v":50,"u":"PERCENT"}}}],"slot":{"parent":"wpt__css-overflow__clip-008__1-046"}},{"id":"clip-008__1__0__0-048","name":"clip-008__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"clip-008__1__0-047"}}]}
"""#
}
