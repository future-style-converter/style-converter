//
//  PulledItemsTests.swift
//  Wave 60, round 9. The places are those of Chrome, in CSS px from the corner of the row: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class PulledItemsTests: XCTestCase {

    @MainActor
    func testRow() throws {
        // flex items with z-index (no position) and negative margins
        let row = CGRect(x: 0, y: 0, width: 342, height: 36)
        try assertRow(PulledItemsExcerpts.rowV7z6, (0, 102, 204), (70, 0, 120, 22), in: row)
        try assertRow(PulledItemsExcerpts.rowV7z6, (0, 136, 0), (120, 0, 170, 22), in: row)
        // cards of a stack: the third shows beside the second
        try assertRow(PulledItemsExcerpts.rowV8probe26, (0, 136, 0), (140, 1, 195, 23), in: row, within: 5)
    }

    @MainActor
    func testFacesOverlap() throws {
        let faces = try PageExcerpts.root(PulledItemsExcerpts.faces).children ?? []
        XCTAssertEqual(faces.map(BoxLine.pull), [10, 10, 10])
        // The same boxes with a ground instead of the picture, which the tests do not have.
        let plain = PulledItemsExcerpts.faces.replacingOccurrences(of: #""meta":{"sourceTag":"img","attrs":{"src":"css/ordinary-pages/support/avatar.png"},"lang":"en"}"#,
                                                                   with: #""meta":{"sourceTag":"span"}"#)
            .replacingOccurrences(of: #"{"type":"VerticalAlign""#, with: ##"{"type":"Display","data":"INLINE_BLOCK"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"#00f"}},{"type":"VerticalAlign""##)
        // Three faces of 24 px inside a border of 2, 18 px apart.
        let row = CGRect(x: 0, y: 0, width: 342, height: 36)
        try assertRow(plain, (0, 0, 255), (2, 2, 62, 26), in: row, within: 3)
    }

    @MainActor
    func testNumberInTheHoleOfARing() throws {
        // The hole is 46 px, 9 px from the edge of the ring; its number is centred in it.
        try assertRow(PulledItemsExcerpts.ring, (0, 0, 0), (164, 27, 178, 36), in: CGRect(x: 0, y: 0, width: 342, height: 64))
    }

    @MainActor
    func testAGroundWithHardPixels() throws {
        let hard = PulledItemsExcerpts.hardPixels
        let soft = hard.replacingOccurrences(of: #","data":"PIXELATED""#, with: #","data":"AUTO""#)
        XCTAssertNotEqual(hard, soft)
        let drawn = try PageDrawing.of(hard, width: 342), smooth = try PageDrawing.of(soft, width: 342)
        XCTAssertNotEqual(drawn.colours, smooth.colours)
    }

    @MainActor
    func testMarkerSize() throws {
        // marker: ::marker colour and size on numbers
        try assertRow(PulledItemsExcerpts.markerSizeX8paint16, nil, (30, 3, 81, 28),
                      in: CGRect(x: 0, y: 0, width: 342, height: 36))
    }
}
