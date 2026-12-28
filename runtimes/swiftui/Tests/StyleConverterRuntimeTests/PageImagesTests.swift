//
//  PageImagesTests.swift
//  Wave 60 (lane ios, third round) — images of ordinary pages.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageImagesTests: XCTestCase {

    /// `max-width: 100%` counts from the containing block (CSS 2.1 §10.4) and takes the height along.
    func testAPictureFitsItsBox() throws {
        let image = try PageExcerpts.root(PageLayoutExcerpts.widePicture).children?.first
        let style = StyleBuilder.build(from: try XCTUnwrap(image).properties)
        let used = ReplacedUsedSize.resolved(style.size, width: 320, height: 200, ratio: 1.6, containing: 100, band: (0, 0))
        XCTAssertEqual(used.width, .exact(px: 100))
        XCTAssertEqual(used.height, .exact(px: 62.5))
    }

    /// `object-position: 10px 5px` and `right 10px bottom 5px` (css-images-3 §4.6).
    func testAPositionInPixels() throws {
        let start = try XCTUnwrap(ObjectOffset.of(PageExcerpts.root(PageLayoutExcerpts.offsetPicture).properties))
        XCTAssertEqual([start.x.place(free: 100), start.y.place(free: 100)], [10, 5])
        let end = try XCTUnwrap(ObjectOffset.of(PageExcerpts.root(PageLayoutExcerpts.offsetFromTheEnd).properties))
        XCTAssertEqual([end.x.place(free: 100), end.y.place(free: 100)], [90, 95])
        XCTAssertNil(ObjectOffset.of([IRProperty(type: "ObjectPosition", data: .object(["x": .string("CENTER"), "y": .string("TOP")]))]))
    }
}
