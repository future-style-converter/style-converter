//
//  UAItemMarginsTests.swift
//  Wave 60, round 8. The browser gives a paragraph its margins as a flex item too.
//

import XCTest
@testable import StyleConverterRuntime

final class UAItemMarginsTests: XCTestCase {

    /// two paragraphs in a flex column
    private let column = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__t6-p__6-712","name":"wpt__ordinary-pages__t6-p__6","properties":[{"type":"Display","data":"FLEX"},{"type":"FlexDirection","data":"COLUMN"},{"type":"RowGap","data":{"type":"length","px":10}},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9333333333333333,"g":0.9333333333333333,"b":1},"original":"#eef"}},{"type":"FontSize","data":{"px":14,"original":{"type":"length","px":14}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"LineHeight","data":{"original":{"type":"length","px":20}}}],"meta":{"role":"ws-after","lang":"en"}},
{"id":"t6-p__5__0-713","name":"t6-p__5__0","properties":[],"slot":{"parent":"wpt__ordinary-pages__t6-p__6-712"},"text":"one","meta":{"sourceTag":"p","lang":"en"}},
{"id":"t6-p__5__1-714","name":"t6-p__5__1","properties":[],"slot":{"parent":"wpt__ordinary-pages__t6-p__6-712"},"text":"two","meta":{"lang":"en"}},
{"id":"t6-p__5__2-715","name":"t6-p__5__2","properties":[],"slot":{"parent":"wpt__ordinary-pages__t6-p__6-712"},"meta":{"sourceTag":"p","lang":"en"}},
{"id":"t6-p__5__3-716","name":"t6-p__5__3","properties":[],"slot":{"parent":"wpt__ordinary-pages__t6-p__6-712"},"text":"three","meta":{"lang":"en"}}]}
"""##

    /// 14 px stand above and below each paragraph: no margin of an item collapses, and none is lost.
    @MainActor
    func testParagraphsOfAFlexColumnKeepTheirMargins() throws {
        let kids = try XCTUnwrap(UAItemMargins.applied(PageExcerpts.root(column)).children).filter { $0.meta?.sourceTag == "p" }
        XCTAssertFalse(kids.isEmpty)
        for kid in kids {
            for side in ["MarginTop", "MarginBottom"] {
                XCTAssertEqual(ValueExtractors.extractPx(kid.properties.last { $0.type == side }?.data), 14, side)
            }
        }
    }
}
