//
//  NegativeZPaddingEdgeTests.swift
//  Wave 59 lane L1 (U5) — an absolute box with a negative z-index counts its
//  insets from the padding edge of its container, like every other one.
//
//  Document: css-anchor-position/anchor-position-multicol-002, the container
//  and its first child, without declarations at their initial values.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class NegativeZPaddingEdgeTests: XCTestCase {

    private static let m002 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1","name":"t__1","properties":[{"type":"Transform","data":{"type":"functions","list":[{"fn":"matrix","a":1,"b":0,"c":0,"d":1,"e":0,"f":0}]}},{"type":"Width","data":{"type":"length","px":330}},{"type":"Height","data":{"type":"length","px":100}},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":6}},{"type":"PaddingBottom","data":{"px":7}},{"type":"PaddingLeft","data":{"px":8}},{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":6}},{"type":"BorderBottomWidth","data":{"px":7}},{"type":"BorderLeftWidth","data":{"px":8}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0}}}]},{"id":"t__1__0","name":"t__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}},{"type":"Left","data":{"px":144}},{"type":"Width","data":{"type":"length","px":160}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Top","data":{"px":5}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0}}}],"slot":{"parent":"t__1"}}]}
        """#

    @MainActor
    func testTheBoxBehindStandsInsideTheBorder() throws {
        let document = try JSONDecoder().decode(IRDocument.self, from: Data(Self.m002.utf8))
        let img = try CaptureCanvasMirror.raster(
            ComponentHost(component: try XCTUnwrap(document.components.first))
                .frame(width: 390, height: 300, alignment: .topLeading)
                .background(Color.white)
                .environment(\.styleViewport, CaptureCanvasMirror.viewport)
                .environment(\.wptCaptureMode, true))
        // 8px + 144px from the left, 5px + 5px from the top; 160 x 100 in size.
        XCTAssertEqual(CaptureCanvasMirror.count(img, (255, 0, 0), tol: 2), 160 * 100)
        XCTAssertTrue(CaptureCanvasMirror.rgb(img, 152, 10) == (255, 0, 0))
        XCTAssertTrue(CaptureCanvasMirror.rgb(img, 311, 109) == (255, 0, 0))
    }
}
