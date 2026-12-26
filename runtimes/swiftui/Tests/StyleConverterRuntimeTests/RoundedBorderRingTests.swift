//
//  RoundedBorderRingTests.swift
//  StyleConverterRuntimeTests — wave 58 (lane L26).
//
//  css-backgrounds-3 §5.2 and §5.4: the scale factor belongs to the border box,
//  the inner curve is the outer radius less the border. The box is css-backgrounds/
//  background-clip-content-box-with-border-radius-002: 100 px, border 25, ONE
//  corner of 100%. The reference has 7748 black pixels; the stroke gave 8278.
//  Fails with BorderRadiusShape shrinking the radii before the factor.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class RoundedBorderRingTests: XCTestCase {

    private let quarterDisc = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-backgrounds__background-clip-content-box-with-border-radius-002__0-134","name":"wpt__css-backgrounds__background-clip-content-box-with-border-radius-002__0","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderTopLeftRadius","data":{"original":{"v":100,"u":"PERCENT"}}},{"type":"BorderTopRightRadius","data":{"px":0}},{"type":"BorderBottomRightRadius","data":{"px":0}},{"type":"BorderBottomLeftRadius","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BackgroundClip","data":["CONTENT_BOX"]}]}
        ]}
        """#

    private func oneCorner(_ r: CGFloat) -> BorderRadiusConfig {
        var c = BorderRadiusConfig()
        c.topLeft = BorderRadiusCorner(x: r, y: r)
        return c
    }

    @MainActor func testTheBlackBoxIsAQuarterDisc() throws {
        let page = try ComposedRaster(try ComposedRaster.roots(quarterDisc)[0], height: 120)
        var ink = 0.0
        for y in 0..<120 {
            for x in 0..<120 { ink += Double(255 - page.rgb(x, y)[0]) / 255 }
        }
        // A quarter of a disc with radius 100.
        XCTAssertEqual(ink, 7854, accuracy: 30)
    }

    func testTheInnerCurveKeepsItsCentreAndIsCutByTheBox() {
        // Chrome 155: box 80, radius 80, border 20 -> inner radius 60 around
        // (80, 80), cut by the 40-px inner box: ink starts at x 55, 46, 35, 28
        // in the rows 45, 50, 60 and 70 (measured in a page offset by 20).
        let rect = CGRect(x: 20, y: 20, width: 80, height: 80)
        let inner = BorderRadiusShape(radius: oneCorner(80), inset: 20).path(in: rect)
        for (row, first) in [(45, 55), (50, 46), (60, 35), (70, 28)] {
            let y = CGFloat(row) + 0.5, x = CGFloat(first + 20)
            XCTAssertTrue(inner.contains(CGPoint(x: x + 1, y: y)), "row \(row)")
            XCTAssertFalse(inner.contains(CGPoint(x: x - 1, y: y)), "row \(row)")
        }
    }

    func testAPillStaysAPill() {
        // 9999 px on 200x100 -> 50; the inner curve of a 2-px border is 48.
        var pill = BorderRadiusConfig()
        let c = BorderRadiusCorner(x: 9999, y: 9999)
        pill.topLeft = c; pill.topRight = c; pill.bottomRight = c; pill.bottomLeft = c
        let used = BorderRadiusShape(radius: pill).usedRadius(in: CGSize(width: 200, height: 100))
        XCTAssertEqual(used.topLeft.x, 50, accuracy: 0.001)
        let inner = BorderRadiusShape(radius: pill, inset: 2)
            .path(in: CGRect(x: 0, y: 0, width: 200, height: 100))
        XCTAssertTrue(inner.contains(CGPoint(x: 3, y: 50)))
        XCTAssertFalse(inner.contains(CGPoint(x: 1, y: 50)))
    }

    func testABandWiderThanTheBoxFillsIt() {
        let ring = RoundedBorderRing(radius: oneCorner(5), width: 30)
            .path(in: CGRect(x: 0, y: 0, width: 40, height: 40))
        XCTAssertTrue(ring.contains(CGPoint(x: 20, y: 20), eoFill: true))
    }
}
