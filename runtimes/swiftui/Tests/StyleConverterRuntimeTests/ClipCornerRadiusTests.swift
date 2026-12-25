//
//  ClipCornerRadiusTests.swift
//  StyleConverterRuntimeTests — wave 56 (L9 U2).
//
//  `closest-corner` / `farthest-corner` radii and px centres. The wires are the
//  converter's output for WPT css-masking/clip-path/clip-path-{circle-closest-
//  corner,circle-farthest-corner,ellipse-closest-farthest-corner,ellipse-004};
//  the expected boxes are the references' own circles and ellipses.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class ClipCornerRadiusTests: XCTestCase {

    // Decode a wire string the way a document is decoded.
    private func shape(_ json: String) throws -> ClipShape? {
        let data = try JSONDecoder().decode(IRValue.self, from: Data(json.utf8))
        return ClipExtractor.extract(from: [IRProperty(type: "ClipPath", data: data)])?.shape
    }

    // Bounds of the clip outline on a w x h box, through the real Shape.
    private func bounds(_ json: String, _ w: CGFloat, _ h: CGFloat) throws -> CGRect {
        let ref = ClipRef(box: .borderBox, metrics: .none)
        let rect = CGRect(x: 0, y: 0, width: w, height: h)
        switch try shape(json) {
        case .circle(let r, let k, let cx, let cy):
            return CircleClip(radius: r, kind: k, cx: cx, cy: cy, ref: ref).path(in: rect).boundingRect
        case .ellipse(let rx, let ry, let kx, let ky, let cx, let cy):
            return EllipseClip(rx: rx, ry: ry, rxKind: kx, ryKind: ky, cx: cx, cy: cy, ref: ref)
                .path(in: rect).boundingRect
        default:
            XCTFail("not a radial shape"); return .null
        }
    }

    private func assertRect(_ a: CGRect, _ b: CGRect, line: UInt = #line) {
        for (x, y) in [(a.minX, b.minX), (a.minY, b.minY), (a.width, b.width), (a.height, b.height)] {
            XCTAssertEqual(x, y, accuracy: 0.01, line: line)
        }
    }

    func testBothCircleTestsDrawTheReferenceCircle() throws {
        // Box at 150,100 with centre 150,200: the reference's 500px circle at 50,50.
        assertRect(try bounds(#"{"type":"circle","r":"closest-corner","pos":{"x":{"px":150},"y":{"px":200}}}"#, 350, 450),
                   CGRect(x: -100, y: -50, width: 500, height: 500))
        // Box at 100,150 with centre 200,150: the same circle.
        assertRect(try bounds(#"{"type":"circle","r":"farthest-corner","pos":{"x":{"px":200},"y":{"px":150}}}"#, 200, 300),
                   CGRect(x: -50, y: -100, width: 500, height: 500))
    }

    func testAPercentRadiusMeasuresAgainstTheDiagonal() throws {
        // css-shapes-1 §3.1: √(w² + h²) / √2, not the shorter side. The wire of
        // css-transforms/css-scale-of-clip-path, `circle(50%)` on 620x671: the
        // reference draws radius 323 (the shorter side gave 310).
        let tile = try bounds(#"{"type":"circle","original":{"v":50,"u":"PERCENT"}}"#, 620, 671)
        XCTAssertEqual(tile.width / 2, 323.004, accuracy: 0.01)
        XCTAssertEqual(tile.midY, 335.5, accuracy: 0.01)
        // clip-path-basic-shapes ClipPath_Circle_AtCenter: 40% on 160x120.
        let small = try bounds(#"{"type":"circle","r":{"original":{"v":40,"u":"PERCENT"}},"pos":{"x":{"original":{"v":50,"u":"PERCENT"}},"y":{"original":{"v":50,"u":"PERCENT"}}}}"#, 160, 120)
        XCTAssertEqual(small.width / 2, 56.569, accuracy: 0.01)
    }

    func testEllipseUsesTheSameDistanceOnEitherAxis() throws {
        assertRect(try bounds(#"{"type":"ellipse","rx":"farthest-corner","ry":"closest-corner","pos":{"x":{"px":175},"y":{"px":100}}}"#, 250, 275),
                   CGRect(x: 175 - 247.487, y: -25, width: 494.975, height: 250))
    }

    func testPxCentreIsNotReadAsTheMiddle() throws {
        // ellipse-004: `ellipse(75px 50px at 125px 100px)` on 200x200 — the
        // old reader centred it at 100,100 (0.9514 against the reference).
        assertRect(try bounds(#"{"type":"ellipse","rx":{"px":75},"ry":{"px":50},"pos":{"x":{"px":125},"y":{"px":100}}}"#, 200, 200),
                   CGRect(x: 50, y: 50, width: 150, height: 100))
        // The flattened spelling of `circle(at 200px 150px)` reads the same.
        let flat = try shape(#"{"type":"circle","x":{"px":200},"y":{"px":150}}"#)
        XCTAssertEqual(flat, .circle(radius: 0, radiusKind: .closestSide,
                                     cx: ClipAxisPosition(px: 200), cy: ClipAxisPosition(px: 150)))
        // `at right 40px bottom 25%` measures from the far edges.
        XCTAssertEqual(ClipAxisPosition(px: 40, fromFarEdge: true).offset(in: 200), 160)
        XCTAssertEqual(ClipAxisPosition(fraction: 0.25, fromFarEdge: true).offset(in: 200), 150)
    }
}
