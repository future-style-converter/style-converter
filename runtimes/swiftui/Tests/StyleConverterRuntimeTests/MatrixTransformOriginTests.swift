//
//  MatrixTransformOriginTests.swift
//  Wave 56 (lane L10, U1) — matrix()/matrix3d() compose about
//  `transform-origin` (css-transforms-1 §4) and keep the perspective row.
//
//  Wires are VERBATIM from the converted corpus documents of
//  css-view-transitions (3d-transform-outgoing `__vt__1`,
//  3d-transform-incoming `__vt__1`, content-with-transform-new-image `__0`).
//  Expected corners are read off the Chromium reference pictures, which
//  carry a 16 px page pad (subtracted here).
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class MatrixTransformOriginTests: XCTestCase {

    /// 3d-transform-outgoing: a rotation with a translation, px origin.
    private let outgoing = """
    [{"type":"Transform","data":{"type":"functions","list":[{"fn":"matrix",
      "a":0.804738,"b":0.505879,"c":-0.310617,"d":0.804738,"e":20,"f":100}]}},
     {"type":"TransformOrigin","data":{"x":{"type":"length","px":50},
                                       "y":{"type":"length","px":50}}}]
    """
    /// 3d-transform-incoming: d2 ≠ 0, i.e. a real perspective row.
    private let incoming = """
    [{"type":"Transform","data":{"type":"functions","list":[{"fn":"matrix3d",
      "a1":1,"b1":0,"c1":0,"d1":0,"a2":-0.68404,"b2":0.939693,"c2":0,"d2":-0.0034202,
      "a3":0,"b3":0,"c3":1,"d3":0,"a4":200,"b4":0,"c4":0,"d4":1}]}},
     {"type":"TransformOrigin","data":{"x":{"type":"length","px":50},
                                       "y":{"type":"length","px":50}}}]
    """

    /// The projective map the applier would attach for this wire.
    private func matrix(_ json: String) throws -> (ProjectiveMatrix, TransformOriginValue?) {
        let props = try JSONDecoder().decode([IRProperty].self, from: Data(json.utf8))
        let agg = try XCTUnwrap(TransformsExtractor.extract(from: props))
        switch try XCTUnwrap(agg.functions.first) {
        case .matrix(let a, let b, let c, let d, let e, let f):
            return (ProjectiveMatrix(a: a, c: c, e: e, b: b, d: d, f: f), agg.origin)
        case .projective(let m):
            return (m, agg.origin)
        default:
            // A skip would hide a lost case; an unwrapped nil fails the test.
            return try XCTUnwrap(nil, "not a matrix function")
        }
    }

    /// Map a box point through the effect on a 100×100 box, w-divided.
    private func map(_ json: String, _ x: CGFloat, _ y: CGFloat) throws -> CGPoint {
        let (m, origin) = try matrix(json)
        let t = MatrixEffect(matrix: m, anchor: origin?.unit ?? .center,
                             anchorXPx: origin?.xPx, anchorYPx: origin?.yPx)
            .effectValue(size: CGSize(width: 100, height: 100))
        let w = t.m13 * x + t.m23 * y + t.m33
        return CGPoint(x: (t.m11 * x + t.m21 * y + t.m31) / w,
                       y: (t.m12 * x + t.m22 * y + t.m32) / w)
    }

    /// The rotated square of the reference: topmost corner (61, 100) and
    /// leftmost corner (30, 181) on the padded canvas.
    func testRotationMatrixTurnsAboutTheOrigin() throws {
        let topLeft = try map(outgoing, 0, 0)
        XCTAssertEqual(topLeft.x + 16, 61.3, accuracy: 1)
        XCTAssertEqual(topLeft.y + 16, 100.5, accuracy: 1)
        let bottomLeft = try map(outgoing, 0, 100)
        XCTAssertEqual(bottomLeft.x + 16, 30.2, accuracy: 1)
        XCTAssertEqual(bottomLeft.y + 16, 181, accuracy: 1)
    }

    /// The reference is a symmetric trapezoid — narrow edge on top, wide
    /// edge below, both horizontal. Affine maps cannot produce it.
    func testPerspectiveRowDrawsATrapezoid() throws {
        let tl = try map(incoming, 0, 0), tr = try map(incoming, 100, 0)
        let bl = try map(incoming, 0, 100), br = try map(incoming, 100, 100)
        XCTAssertEqual(tl.y, tr.y, accuracy: 0.01)
        XCTAssertEqual(bl.y, br.y, accuracy: 0.01)
        // Reference widths: 85 px on top, 121 px below.
        XCTAssertEqual(tr.x - tl.x, 85.4, accuracy: 1)
        XCTAssertEqual(br.x - bl.x, 120.6, accuracy: 1)
        // Symmetric about the box centre moved by the 200 px translation —
        // both edges share the midpoint the reference shows (x ≈ 266).
        XCTAssertEqual((tl.x + tr.x) / 2, (bl.x + br.x) / 2, accuracy: 0.5)
        XCTAssertEqual((tl.x + tr.x) / 2 + 16, 266, accuracy: 1)
    }

    /// An affine matrix3d() stays on the affine case, so nothing about the
    /// backface-visibility-hidden-animated documents changes shape.
    func testAffineMatrix3dStaysAffine() throws {
        let props = try JSONDecoder().decode([IRProperty].self, from: Data("""
        [{"type":"Transform","data":{"type":"functions","list":[{"fn":"matrix3d",
          "a1":-1,"b1":0,"c1":0,"d1":0,"a2":0,"b2":1,"c2":0,"d2":0,
          "a3":0,"b3":0,"c3":-1,"d3":0,"a4":0,"b4":0,"c4":0,"d4":1}]}}]
        """.utf8))
        let agg = try XCTUnwrap(TransformsExtractor.extract(from: props))
        XCTAssertEqual(agg.functions, [.matrix(a: -1, b: 0, c: 0, d: 1, e: 0, f: 0)])
    }

    /// A pure translation must not pick up rounding noise from the origin:
    /// 0.1-ish fractions would soften a whole-pixel edge.
    func testTranslationIsBitExactForAnyOrigin() {
        let m = ProjectiveMatrix(a: 1, c: 0, e: 15, b: 0, d: 1, f: 81)
        XCTAssertEqual(m.anchored(at: CGPoint(x: 167.3, y: 33.7)), m)
    }

    /// Through the live applier: `matrix(2,0,0,3,0,0)` with no declared
    /// origin grows a 100×100 box from its centre, to 200×300.
    @MainActor
    func testAppliedMatrixScalesFromTheCentre() throws {
        let comp = try JSONDecoder().decode(IRComponent.self, from: Data("""
        {"id":"vt-new","name":"VtNew","properties":[
          {"type":"Width","data":{"type":"length","px":100}},
          {"type":"Height","data":{"type":"length","px":100}},
          {"type":"Transform","data":{"type":"functions","list":[
            {"fn":"matrix","a":2,"b":0,"c":0,"d":3,"e":0,"f":0}]}},
          {"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},
                                            "original":"blue"}}]}
        """.utf8))
        // Box border at (150,150) on a 400×400 white stage → painted
        // rectangle x 100…300, y 50…350.
        let view = ComponentRenderer(component: comp)
            .padding(.leading, 150).padding(.top, 150)
            .frame(width: 400, height: 400, alignment: .topLeading)
            .background(Color.white)
            .environment(\.wptCaptureMode, true)
        let renderer = ImageRenderer(content: view)
        renderer.scale = 1
        let image = try XCTUnwrap(renderer.cgImage)
        XCTAssertTrue(try isBlue(image, 105, 55), "top-left corner missing")
        XCTAssertTrue(try isBlue(image, 295, 345), "bottom-right corner missing")
        // Where the corner-anchored drawing reached (x 150…350).
        XCTAssertFalse(try isBlue(image, 330, 200), "still scaled from the corner")
    }

    /// Dominant-blue test at one pixel, through a fixed sRGB buffer.
    private func isBlue(_ image: CGImage, _ x: Int, _ y: Int) throws -> Bool {
        let space = try XCTUnwrap(CGColorSpace(name: CGColorSpace.sRGB))
        let ctx = try XCTUnwrap(CGContext(
            data: nil, width: image.width, height: image.height, bitsPerComponent: 8,
            bytesPerRow: 0, space: space,
            bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue))
        ctx.draw(image, in: CGRect(x: 0, y: 0, width: image.width, height: image.height))
        let base = try XCTUnwrap(ctx.data).bindMemory(
            to: UInt8.self, capacity: ctx.bytesPerRow * image.height)
        let i = y * ctx.bytesPerRow + x * 4
        return base[i] < 60 && base[i + 2] > 200
    }
}
