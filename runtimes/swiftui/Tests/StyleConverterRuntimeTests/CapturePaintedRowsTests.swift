//
//  CapturePaintedRowsTests.swift
//  Wave 60, round 9 — the test app finds the end of a picture, also of one that stayed empty.
//

import UIKit
import XCTest
@testable import StyleConverterRuntime

final class CapturePaintedRowsTests: XCTestCase {

    private func picture(height: Int, painted: Int) throws -> CGImage {
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let size = CGSize(width: 390, height: height)
        let image = UIGraphicsImageRenderer(size: size, format: format).image { context in
            UIColor.red.setFill()
            // One pixel of the last row is enough.
            if painted > 0 { context.fill(CGRect(x: 389, y: painted - 1, width: 1, height: 1)) }
        }
        return try XCTUnwrap(image.cgImage)
    }

    func testTheLastRowWithAPixel() throws {
        for painted in [0, 1, 43, 44, 299, 300, 555, 598, 599, 600] {
            XCTAssertEqual(CapturePaintedRows.count(try picture(height: 600, painted: painted)), painted)
        }
    }

    /// A page of 18470 px comes back empty from the renderer; row by row this took minutes.
    func testAnEmptyPictureIsFoundAtOnce() throws {
        let empty = try picture(height: 18470, painted: 0)
        let start = Date()
        XCTAssertEqual(CapturePaintedRows.count(empty), 0)
        XCTAssertLessThan(Date().timeIntervalSince(start), 20)
    }
}
