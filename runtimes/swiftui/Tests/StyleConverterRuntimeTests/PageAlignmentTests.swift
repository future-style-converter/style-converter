//
//  PageAlignmentTests.swift
//  Wave 60 (lane ios) — text-align left and right are physical (css-text-3 §7.1).
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageAlignmentTests: XCTestCase {

    func testRightStaysRightInRightToLeftText() {
        func align(_ word: String, rtl: Bool) -> TextAlignment? {
            var list = [IRProperty(type: "TextAlign", data: .string(word))]
            if rtl { list.append(IRProperty(type: "Direction", data: .string("RTL"))) }
            return TextAlignExtractor.extract(from: list)?.alignment
        }
        XCTAssertEqual(align("RIGHT", rtl: false), .trailing)
        // SwiftUI's leading edge is the right one there.
        XCTAssertEqual(align("RIGHT", rtl: true), .leading)
        XCTAssertEqual(align("LEFT", rtl: true), .trailing)
    }
}
