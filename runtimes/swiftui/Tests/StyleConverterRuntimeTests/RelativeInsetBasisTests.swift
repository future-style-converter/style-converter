//
//  RelativeInsetBasisTests.swift
//  Wave 58 (lane L1): the box a relative box's percentage insets count from.
//

import XCTest
@testable import StyleConverterRuntime

final class RelativeInsetBasisTests: XCTestCase {

    private let row008 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"wpt__css-position__position-relative-008__0-215","name":"wpt__css-position__position-relative-008__0","properties":[],"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},
    {"id":"wpt__css-position__position-relative-008__1-216","name":"wpt__css-position__position-relative-008__1","properties":[{"type":"BorderSpacing","data":{"type":"single","px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"meta":{"sourceTag":"table"}},
    {"id":"position-relative-008__1__0-217","name":"position-relative-008__1__0","properties":[],"slot":{"parent":"wpt__css-position__position-relative-008__1-216"},"meta":{"sourceTag":"tbody"}},
    {"id":"position-relative-008__1__0__0-218","name":"position-relative-008__1__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":100}],"slot":{"parent":"position-relative-008__1__0-217"},"meta":{"sourceTag":"tr"}},
    {"id":"position-relative-008__1__0__0__0-219","name":"position-relative-008__1__0__0__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"position-relative-008__1__0__0-218"},"meta":{"sourceTag":"td"}},
    {"id":"position-relative-008__1__0__0__0__0-220","name":"position-relative-008__1__0__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"position-relative-008__1__0__0__0-219"}}
    ]}
    """#

    private let inline002 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"wpt__css-position__position-relative-002__0-193","name":"wpt__css-position__position-relative-002__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},
    {"id":"wpt__css-position__position-relative-002__1-194","name":"wpt__css-position__position-relative-002__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},
    {"id":"position-relative-002__1__0-195","name":"position-relative-002__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":100}},{"type":"Left","data":{"px":100}}],"slot":{"parent":"wpt__css-position__position-relative-002__1-194"},"meta":{"sourceTag":"span"}},
    {"id":"position-relative-002__1__0__0-196","name":"position-relative-002__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Position","data":"RELATIVE"},{"type":"Top","data":-100},{"type":"Left","data":-100}],"slot":{"parent":"position-relative-002__1__0-195"}}
    ]}
    """#

    private let block006 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"wpt__css-position__position-relative-006__0-212","name":"wpt__css-position__position-relative-006__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},
    {"id":"wpt__css-position__position-relative-006__1-213","name":"wpt__css-position__position-relative-006__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"MinHeight","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},
    {"id":"position-relative-006__1__0-214","name":"position-relative-006__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Top","data":-10000},{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"wpt__css-position__position-relative-006__1-213"}}
    ]}
    """#

    /// The rows and columns the green square covers; the red one below it must be gone.
    @MainActor
    private func assertGreenCoversRed(_ doc: String, line: UInt = #line) throws {
        let picture = try ComposedRaster(try ComposedRaster.roots(doc)[1])
        XCTAssertEqual(picture.span(ComposedRaster.green, column: 50), 0...99, line: line)
        XCTAssertEqual(picture.span(ComposedRaster.green, row: 50), 0...99, line: line)
        XCTAssertNil(picture.span(ComposedRaster.red, column: 50), line: line)
    }

    /// `top: 100%` of a table body with an auto height is 0, not 100 px.
    @MainActor
    func testAPercentageOfAnAutoHeightIsZero() throws { try assertGreenCoversRed(row008) }

    /// `top: -100%` inside a span counts from the 100 px block around the span.
    @MainActor
    func testAnInlineParentIsSkipped() throws { try assertGreenCoversRed(inline002) }

    /// The pair a block parent already gave, unchanged.
    @MainActor
    func testABlockParentAnswersAsBefore() throws { try assertGreenCoversRed(block006) }

    /// An out-of-flow box asks its own containing block: nothing known, the old number.
    func testNothingKnownKeepsTheOldValue() {
        let legacy = InsetRect(top: 100)
        let percents = InsetPercents(top: 100)
        XCTAssertEqual(PercentInsetResolve.resolve(legacy: legacy, percents: percents, cbWidth: nil, cbHeight: nil)?.top, 100)
        XCTAssertEqual(PercentInsetResolve.resolve(legacy: legacy, percents: percents, cbWidth: nil, cbHeight: nil,
                                                   heightIsAuto: true)?.top, 0)
    }
}
