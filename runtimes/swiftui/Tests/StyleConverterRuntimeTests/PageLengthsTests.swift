//
//  PageLengthsTests.swift
//  Wave 60 (lane ios) — lengths in em and rem have their pixels before any reader asks.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageLengthsTests: XCTestCase {

    /// A picture of 1rem was drawn at its own 48px over the text beside it.
    func testPictureSizeInRemIsDefinite() throws {
        let picture = try XCTUnwrap(PageExcerpts.root(PageExcerpts.feature).children?.first { $0.meta?.sourceTag == "img" })
        let width = extractLength(picture.properties.last { $0.type == "Width" }?.data)
        XCTAssertEqual(width, .exact(px: 16))
        XCTAssertTrue(ReplacedBoxSizing.isDefinite(width))
    }

    /// Margins of 0.75rem collapse and hoist only when their pixels are known.
    func testMarginsAndPaddingInRem() throws {
        let answer = try PageExcerpts.root(PageExcerpts.answer)
        func px(_ box: IRComponent?, _ type: String) -> Double? { box?.properties.last { $0.type == type }?.data["px"]?.doubleValue }
        XCTAssertEqual(px(answer, "PaddingLeft"), 16)
        XCTAssertEqual(px(answer.children?.first, "MarginBottom"), 12)
        XCTAssertEqual(px(answer.children?.last, "PaddingLeft"), 20)
    }

    /// em counts from the box's own size, and not at all where that size is unknown.
    func testEmCountsFromTheOwnFontSize() {
        func box(_ size: IRValue) -> IRComponent {
            IRComponent(id: "a", name: "a", properties: [
                IRProperty(type: "FontSize", data: size),
                IRProperty(type: "MarginTop", data: .object(["original": .object(["v": .double(1.5), "u": .string("EM")])]))],
                        selectors: nil, media: nil, children: nil, slot: nil, text: "x", pseudos: nil, meta: nil)
        }
        func margin(_ c: IRComponent) -> Double? { ComputedLengths.resolved(c).properties[1].data["px"]?.doubleValue }
        XCTAssertEqual(margin(box(.object(["px": .double(20)]))), 30)
        XCTAssertNil(margin(box(.object(["original": .object(["type": .string("keyword")])]))))
    }
}
