//
//  ListMarkerSymbolMetricsTests.swift
//  StyleConverterRuntimeTests — wave 56, lane L4 (U5): symbol-marker geometry
//  against the reference PNGs. TWIN of Compose's ListMarkerSymbolMetricsTest.kt:
//  same cases, same numbers. The raster test covers the SwiftUI-only half.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class ListMarkerSymbolMetricsTests: XCTestCase {

    func test16pxReproducesTheReferenceSquareOfChangeListStyleType001() {
        let m = ListMarkerSymbolMetrics(fontSize: 16)
        // Ink x56-60, y41-45 in a line box that starts at y32: 9px down, i.e. 7px
        // above a baseline 16px down.
        XCTAssertEqual(m.side, 5)
        XCTAssertEqual(m.top, 9)
        XCTAssertEqual(m.topAboveBaseline, 7)
        // The text after an inside symbol starts 22px from the marker's origin.
        XCTAssertEqual(m.boxWidth(hangsOutside: false) + ListMarkerRow.gapPt, 22)
        // An outside symbol's ink starts at x39 for a content edge at x56.
        XCTAssertEqual(m.boxWidth(hangsOutside: true) + ListMarkerRow.gapPt, 17)
    }

    func test12pxReproducesTheReferenceDiscOfFirstLetterExcludeBlockChildMarker() {
        let m = ListMarkerSymbolMetrics(fontSize: 12)
        // Ink y136-139 in the 15px line box that starts at y130.
        XCTAssertEqual(m.side, 4)
        XCTAssertEqual(m.top, 6)
    }

    /// change-list-style-type-001's first row as markerPlacement builds it: an inside
    /// `square` beside a run of item text, on a white 60pt stage at 1x. Returns the
    /// dark ink's columns and rows inside a column range.
    @MainActor
    private func insideSquareRow(_ direction: LayoutDirection) throws
        -> (Range<Int>) -> (x: [Int], y: [Int]) {
        // A black bar stands in for the text: its left edge is the text origin and its
        // bottom edge is the baseline.
        let row = HStack(alignment: .firstTextBaseline,
                         spacing: ListMarkerSuffixGap.points(forMarker: "\u{25A0}")) {
            Text("\u{25A0}")
                .fixedSize(horizontal: true, vertical: true)
                .listMarkerSymbol(type: .square, markerText: "\u{25A0}",
                                  fontSizePx: 16, hangsOutside: false)
            Rectangle().frame(width: 10, height: 12)
                .alignmentGuide(.firstTextBaseline) { $0[.bottom] }
        }
        .foregroundColor(.black)
        .frame(width: 60, height: 40, alignment: .topLeading)
        .background(Color.white)
        // What the renderer installs for a list's `direction`.
        .environment(\.layoutDirection, direction)
        let renderer = ImageRenderer(content: row)
        renderer.scale = 1
        let cg = try XCTUnwrap(renderer.cgImage)
        let w = cg.width, h = cg.height
        var buf = [UInt8](repeating: 0, count: w * h * 4)
        let ctx = try XCTUnwrap(CGContext(
            data: &buf, width: w, height: h, bitsPerComponent: 8,
            bytesPerRow: w * 4, space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        ctx.draw(cg, in: CGRect(x: 0, y: 0, width: w, height: h))
        return { cols in
            var xs = Set<Int>(), ys = Set<Int>()
            for y in 0..<h {
                for x in cols where buf[(y * w + x) * 4] < 128 { xs.insert(x); ys.insert(y) }
            }
            return (xs.sorted(), ys.sorted())
        }
    }

    @MainActor
    func testAnInsideSquareRowPaintsAndSpacesLikeTheReference() throws {
        let ink = try insideSquareRow(.leftToRight)
        let square = ink(0..<18), bar = ink(18..<60)
        // 5x5, flush with the marker's origin; the text starts 22px from it.
        XCTAssertEqual(square.x, Array(0..<5))
        XCTAssertEqual(square.y.count, 5)
        XCTAssertEqual(bar.x.first, 22)
        // Its top edge is 7px above the baseline (the bar's bottom edge).
        let baseline = try XCTUnwrap(bar.y.last) + 1
        XCTAssertEqual(baseline - (try XCTUnwrap(square.y.first)), 7)
    }

    /// The same row in an rtl list is the mirror image: the ink is flush with the right
    /// edge and the text ends 22px before it. Compose spells this flip by hand
    /// (ListMarkerSymbolPaintTest); here `.leading` must keep doing it.
    @MainActor
    func testAnInsideSquareRowMirrorsInAnRtlList() throws {
        let ink = try insideSquareRow(.rightToLeft)
        XCTAssertEqual(ink(42..<60).x, Array(55..<60))
        XCTAssertEqual(ink(0..<42).x.last, 60 - 22 - 1)
    }
}
