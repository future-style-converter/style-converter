//
//  OutOfFlowAfterLineTests.swift
//  Wave 59 (lane L8, U1): out-of-flow boxes after the text of a page-level box.
//  Twin: Compose OutOfFlowAfterLineTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class OutOfFlowAfterLineTests: XCTestCase {

    private func px(_ c: IRComponent, _ type: String) -> CGFloat? {
        ValueExtractors.extractPx(c.properties.last { $0.type == type }?.data)
    }

    private let floatAndText = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"wpt__css2__abspos__between-float-and-text__0-001","name":"wpt__CSS2__abspos__between-float-and-text__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after","textStyles":[{"start":50,"end":56,"fontWeight":"bolder"}]}},
    {"id":"wpt__css2__abspos__between-float-and-text__1-002","name":"wpt__CSS2__abspos__between-float-and-text__1","properties":[{"type":"LineHeight","data":{"original":{"type":"length","px":20}}},{"type":"MarginTop","data":{"px":-20}}],"text":"\u00a0","meta":{"runs":[{"text":"\u00a0 "},{"child":"abspos__between-float-and-text__1__0"},{"text":" "},{"child":"abspos__between-float-and-text__1__1"}]}},
    {"id":"abspos__between-float-and-text__1__0-003","name":"abspos__between-float-and-text__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css2__abspos__between-float-and-text__1-002"},"meta":{"role":"ws-after"}},
    {"id":"abspos__between-float-and-text__1__1-004","name":"abspos__between-float-and-text__1__1","properties":[{"type":"Float","data":"LEFT"},{"type":"MarginTop","data":{"px":20}},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css2__abspos__between-float-and-text__1-002"}}
    ]}
    """#

    private let secondLine = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"wpt__css2__abspos__hypothetical-inline-alone-on-second-line__0-005","name":"wpt__CSS2__abspos__hypothetical-inline-alone-on-second-line__0","properties":[],"text":"The second line should be just below the first line.","meta":{"sourceTag":"p","role":"ws-after"}},
    {"id":"wpt__css2__abspos__hypothetical-inline-alone-on-second-line__1-006","name":"wpt__CSS2__abspos__hypothetical-inline-alone-on-second-line__1","properties":[{"type":"PaddingLeft","data":{"px":100}}],"text":"Line 1","meta":{"sourceTag":"span","runs":[{"text":"Line 1"},{"child":"abspos__hypothetical-inline-alone-on-second-line__1__0"},{"text":" "},{"child":"abspos__hypothetical-inline-alone-on-second-line__1__1"}]}},
    {"id":"abspos__hypothetical-inline-alone-on-second-line__1__0-007","name":"abspos__hypothetical-inline-alone-on-second-line__1__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css2__abspos__hypothetical-inline-alone-on-second-line__1-006"},"meta":{"sourceTag":"br","role":"line-break"}},
    {"id":"abspos__hypothetical-inline-alone-on-second-line__1__1-008","name":"abspos__hypothetical-inline-alone-on-second-line__1__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"PaddingLeft","data":{"px":100}}],"slot":{"parent":"wpt__css2__abspos__hypothetical-inline-alone-on-second-line__1-006"},"text":"Line 2","meta":{"sourceTag":"span"}}
    ]}
    """#

    func testTheFloatStartsAtTheTopOfTheLineAndTheAbsoluteBoxBelowIt() throws {
        let after = PagePlacement.rewrite(try ComposedRaster.roots(floatAndText))
        XCTAssertEqual(after.map { String($0.id.suffix(5)) }, ["0-001", "1-004", "1-002", "0-003"])
        guard after.count == 4 else { return }
        // The -20 of the block and the 20 of the float itself: on the green box, which is painted later.
        XCTAssertEqual(px(after[1], "MarginTop"), 0)
        XCTAssertEqual(px(after[3], "MarginTop"), 0)
        XCTAssertEqual(after[2].text, "\u{00A0}")
        XCTAssertNil(after[2].children)
        XCTAssertNil(after[2].meta?.runs)
        // The line is shortened by the float.
        XCTAssertEqual(px(after[2], "TextIndent"), 200)
    }

    func testAnInlineBoxAfterABreakStartsTheNextLineWithoutThePaddingOfTheFirst() throws {
        let before = try ComposedRaster.roots(secondLine)
        let after = PagePlacement.rewrite(before)
        XCTAssertEqual(after.count, before.count + 1)
        guard after.count == 3 else { return }
        XCTAssertEqual(after[1].text, "Line 1")
        XCTAssertNil(after[1].children)
        XCTAssertEqual(px(after[1], "PaddingLeft"), 100)
        XCTAssertEqual(after[2].text, "Line 2")
        XCTAssertEqual(px(after[2], "MarginLeft"), 0)
        XCTAssertEqual(px(after[2], "PaddingLeft"), 100)
    }

    func testWithoutTheBreakThePlaceOfAnInlineBoxIsNotKnownAndNothingMoves() throws {
        let broken = secondLine.split(separator: "\n").filter { !$0.contains(#""sourceTag":"br""#) }.joined(separator: "\n")
            .replacingOccurrences(of: #"{"child":"abspos__hypothetical-inline-alone-on-second-line__1__0"},"#, with: "")
        let before = try ComposedRaster.roots(broken)
        XCTAssertEqual(OutOfFlowAfterLine.rewrite(before).count, before.count)
    }

    func testAFloatThatDoesNotFitBesideTheTextOnEveryPageStays() throws {
        let wide = floatAndText.replacingOccurrences(of: #""px":200"#, with: #""px":310"#)
        let before = try ComposedRaster.roots(wide)
        XCTAssertEqual(OutOfFlowAfterLine.rewrite(before).count, before.count)
    }
}
