//
//  ClipRoundCornersTests.swift
//  StyleConverterRuntimeTests — wave 56 (L9 U4).
//
//  Independent corner radii of inset() / rect() / xywh(). The first wire is
//  the converter's output for WPT css-masking/clip-path/
//  clip-path-inset-round-rendering on its 661x445 box.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class ClipRoundCornersTests: XCTestCase {

    // Decode a wire string the way a document is decoded.
    private func shape(_ json: String) throws -> ClipShape? {
        let data = try JSONDecoder().decode(IRValue.self, from: Data(json.utf8))
        return ClipExtractor.extract(from: [IRProperty(type: "ClipPath", data: data)])?.shape
    }

    private let ref = ClipRef(box: .borderBox, metrics: .none)

    func testCorpusArchIsRoundOnTopAndSquareBelow() throws {
        let side = #"{"original":{"v":11.2923,"u":"PERCENT"}}"#
        let half = #"{"original":{"v":50,"u":"PERCENT"}}"#
        let wire = #"{"type":"inset","t":\#(side),"r":\#(side),"b":\#(side),"l":\#(side),"#
            + #""roundCorners":{"h":[\#(half),\#(half),{"px":0},{"px":0}]}}"#
        guard case .inset(let sides, let cr, let frac, let corners) = try shape(wire) else {
            return XCTFail("not an inset")
        }
        let p = InsetShape(sides: sides, cornerRadius: cr, cornerRadiusFraction: frac,
                           corners: corners, ref: ref).path(in: CGRect(x: 0, y: 0, width: 661, height: 445))
        // The kept rect is 74.64…586.36 by 50.25…394.75; the arch is 255.86
        // wide per side and 172.25 tall (both radii scaled by 0.7742).
        XCTAssertTrue(p.contains(CGPoint(x: 330, y: 52)), "crown")
        XCTAssertFalse(p.contains(CGPoint(x: 80, y: 56)), "top-left corner is cut")
        XCTAssertFalse(p.contains(CGPoint(x: 581, y: 56)), "top-right corner is cut")
        XCTAssertTrue(p.contains(CGPoint(x: 76, y: 393)), "bottom-left corner stays square")
        XCTAssertTrue(p.contains(CGPoint(x: 585, y: 393)), "bottom-right corner stays square")
        // On the ellipse at 45°: centre 330.5,222.5 minus 0.7071 of each radius.
        XCTAssertTrue(p.contains(CGPoint(x: 330.5 - 0.70 * 255.86, y: 222.5 - 0.70 * 172.25)))
        XCTAssertFalse(p.contains(CGPoint(x: 330.5 - 0.715 * 255.86, y: 222.5 - 0.715 * 172.25)))
    }

    func testSlashRadiiLandPerAxisInCssOrder() throws {
        let wire = #"{"type":"xywh","x":{"px":0},"y":{"px":0},"w":{"px":90},"h":{"px":90},"roundCorners":"#
            + #"{"h":[{"px":1},{"px":2},{"px":3},{"px":4}],"v":[{"px":5},{"px":6},{"px":7},{"px":8}]}}"#
        guard case .xywh(_, _, _, _, _, let corners) = try shape(wire) else { return XCTFail("not an xywh") }
        XCTAssertEqual(corners?.topLeft, BorderRadiusCorner(x: 1, y: 5))
        XCTAssertEqual(corners?.topRight, BorderRadiusCorner(x: 2, y: 6))
        XCTAssertEqual(corners?.bottomRight, BorderRadiusCorner(x: 3, y: 7))
        XCTAssertEqual(corners?.bottomLeft, BorderRadiusCorner(x: 4, y: 8))
    }

    func testOneValueRadiusCarriesNoCorners() throws {
        guard case .inset(_, let cr, _, let corners) =
            try shape(#"{"type":"inset","t":{"px":0},"r":{"px":0},"b":{"px":0},"l":{"px":0},"round":{"px":8}}"#)
        else { return XCTFail("not an inset") }
        XCTAssertEqual(cr, 8)
        XCTAssertNil(corners)
    }
}
