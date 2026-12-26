//
//  StaticAfterInlineStartTests.swift
//  Wave 58 (lane L1): a block box after the start edge of an inline box stands one line lower.
//  Twin: Compose StaticAfterInlineStartTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class StaticAfterInlineStartTests: XCTestCase {

    private let inline002 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"wpt__css2__abspos__static-inside-inline-002__0-024","name":"wpt__CSS2__abspos__static-inside-inline-002__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},
    {"id":"wpt__css2__abspos__static-inside-inline-002__1-025","name":"wpt__CSS2__abspos__static-inside-inline-002__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"meta":{"role":"ws-after"}},
    {"id":"wpt__css2__abspos__static-inside-inline-002__2-026","name":"wpt__CSS2__abspos__static-inside-inline-002__2","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"MarginTop","data":{"px":-100}}]},
    {"id":"abspos__static-inside-inline-002__2__0-027","name":"abspos__static-inside-inline-002__2__0","properties":[{"type":"LineHeight","data":{"original":{"type":"length","px":100}}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"BorderLeftWidth","data":{"px":100}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"MarginLeft","data":{"px":-100}}],"slot":{"parent":"wpt__css2__abspos__static-inside-inline-002__2-026"},"text":"X","meta":{"sourceTag":"span","runs":[{"child":"abspos__static-inside-inline-002__2__0__0"},{"text":" X"}]}},
    {"id":"abspos__static-inside-inline-002__2__0__0-028","name":"abspos__static-inside-inline-002__2__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"abspos__static-inside-inline-002__2__0-027"}}
    ]}
    """#

    private let inline001 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"wpt__css2__abspos__static-inside-inline-001__0-019","name":"wpt__CSS2__abspos__static-inside-inline-001__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},
    {"id":"wpt__css2__abspos__static-inside-inline-001__1-020","name":"wpt__CSS2__abspos__static-inside-inline-001__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"meta":{"role":"ws-after"}},
    {"id":"wpt__css2__abspos__static-inside-inline-001__2-021","name":"wpt__CSS2__abspos__static-inside-inline-001__2","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}]},
    {"id":"abspos__static-inside-inline-001__2__0-022","name":"abspos__static-inside-inline-001__2__0","properties":[{"type":"LineHeight","data":{"original":{"type":"length","px":100}}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}}],"slot":{"parent":"wpt__css2__abspos__static-inside-inline-001__2-021"},"text":"X","meta":{"sourceTag":"span","runs":[{"child":"abspos__static-inside-inline-001__2__0__0"},{"text":" X"}]}},
    {"id":"abspos__static-inside-inline-001__2__0__0-023","name":"abspos__static-inside-inline-001__2__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"abspos__static-inside-inline-001__2__0-022"}}
    ]}
    """#

    private func px(_ c: IRComponent, _ type: String) -> CGFloat? {
        ValueExtractors.extractPx(c.properties.last { $0.type == type }?.data)
    }

    func testBehindTheBorderOfTheInlineBoxTheBoxStandsOneLineLower() throws {
        let before = try ComposedRaster.roots(inline002)
        let after = PagePlacement.rewrite(before)
        XCTAssertEqual(after.count, before.count + 1)
        // The block's -100 and the 100 px line; in front of the block, so outside its clip.
        XCTAssertEqual(px(after[2], "MarginTop"), 0)
        XCTAssertEqual(px(after[2], "MarginLeft"), 0)
        XCTAssertEqual(after[3].id, before[2].id)
        // The text stays, the run of the moved box is gone with it.
        let span = try XCTUnwrap(after[3].children?.first)
        XCTAssertNil(span.children)
        XCTAssertEqual(span.meta?.runs?.map(\.child), [nil])
    }

    func testAnInlineBoxWithNoStartEdgeHasNoLineBeforeTheBox() throws {
        let before = try ComposedRaster.roots(inline001)
        XCTAssertEqual(StaticAfterInlineStart.rewrite(before).map(\.id), before.map(\.id))
    }
}
