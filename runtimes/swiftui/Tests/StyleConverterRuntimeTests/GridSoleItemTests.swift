//
//  GridSoleItemTests.swift
//  Wave 57 lane L10 (U4) — pins for GridSoleItem on verbatim wave57-open
//  documents, and the grids drawn. Kotlin twin: GridSoleItemTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class GridSoleItemTests: XCTestCase {

    /// The reference of all three pages: one green 100x100 square.
    @MainActor
    func testTheThreeGridsAreAGreenSquare() throws {
        for (name, doc) in [("auto-fit", Self.AUTO_FIT), ("auto row", Self.AUTO_ROWS), ("1fr row", Self.FLEX_ROW)] {
            let img = try ComposedRaster(try XCTUnwrap(GridSoleItem.rewrite(ComposedRaster.roots(doc)).last))
            XCTAssertEqual(img.span(ComposedRaster.green, column: 50), 0...99, name)
            // Rows of both halves: the item at the end and the box over the start.
            XCTAssertEqual(img.span(ComposedRaster.green, row: 20), 0...99, name)
            XCTAssertEqual(img.span(ComposedRaster.green, row: 80), 0...99, name)
        }
    }

    func testAFilledRowUnknownContentAndASecondItemKeepTheDocument() throws {
        func rows(_ c: IRComponent) -> [String] {
            c.properties.filter { ["GridTemplateRows", "Display"].contains($0.type) }.map { "\($0.data)" }
                + (c.children ?? []).flatMap(rows)
        }
        for doc in [Self.ABSOLUTE_006, Self.ALIGNMENT_002] {
            let before = try ComposedRaster.roots(doc)
            XCTAssertEqual(GridSoleItem.rewrite(before).flatMap(rows), before.flatMap(rows))
        }
        let grid = try XCTUnwrap(ComposedRaster.roots(Self.AUTO_ROWS).last)
        let kids = try XCTUnwrap(grid.children)
        let two = grid.withChildren(kids + [kids[1]])
        XCTAssertEqual(rows(GridSoleItem.resolve(two)), rows(two))
    }

    /// Chrome: the orange frame fills the 150 px of the vertical grid; it was 100 px high.
    @MainActor
    func testTheLoneColumnOfAVerticalGridGivesItsItemItsHeight() throws {
        let root = try XCTUnwrap(GridSoleItem.rewrite(ComposedRaster.roots(Self.UPRIGHT)).first)
        let img = try ComposedRaster(root)
        XCTAssertEqual(img.span([255, 165, 0], column: 1), 1...150)
        XCTAssertEqual(img.span(ComposedRaster.blue, column: 0), 0...151)
        // Not when the author places the item.
        let start = try verticalWire(#"{"type":"JustifySelf","data":"START"}"#)
        let grid = try XCTUnwrap(ComposedRaster.roots(Self.UPRIGHT).first)
        let kid = try XCTUnwrap(grid.children?.first)
        let placed = GridSoleItem.rewrite([grid.withChildren([kid.withProperties(kid.properties + start)])])
        XCTAssertFalse(try XCTUnwrap(placed[0].children?.first).properties.contains { $0.type == "MinHeight" })
    }

    /// css-writing-modes/img-intrinsic-size-contribution-001, its grid.
    static let UPRIGHT = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"n0","name":"n0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"Display","data":"GRID"},{"type":"Height","data":{"type":"length","px":150}},{"type":"WritingMode","data":"VERTICAL_LR"}]},{"id":"n1","name":"n1","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}}],"slot":{"parent":"n0"}},{"id":"n2","name":"n2","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"n1"},"meta":{"sourceTag":"img","attrs":{"src":"css/css-writing-modes/support/blue-200x100.png"}}}]}
"""#

    /// css-contain/contain-inline-size-grid-auto-fit.
    static let AUTO_FIT = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-inline-size-grid-auto-fit__0-128","name":"wpt__css-contain__contain-inline-size-grid-auto-fit__0","properties":[],"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-contain__contain-inline-size-grid-auto-fit__1-129","name":"wpt__css-contain__contain-inline-size-grid-auto-fit__1","properties":[{"type":"Width","data":{"type":"length","px":100}}]},{"id":"contain-inline-size-grid-auto-fit__1__0-130","name":"contain-inline-size-grid-auto-fit__1__0","properties":[{"type":"Display","data":"GRID"},{"type":"Height","data":{"type":"length","px":100}},{"type":"GridTemplateColumns","data":{"expr":"repeat(auto-fit, minmax(0, 1fr))"}},{"type":"Contain","data":["INLINE_SIZE"]}],"slot":{"parent":"wpt__css-contain__contain-inline-size-grid-auto-fit__1-129"}},{"id":"contain-inline-size-grid-auto-fit__1__0__0-131","name":"contain-inline-size-grid-auto-fit__1__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"contain-inline-size-grid-auto-fit__1__0-130"}}]}
"""#

    /// css-contain/contain-inline-size-grid-stretches-auto-rows.
    static let AUTO_ROWS = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-inline-size-grid-stretches-auto-rows__0-136","name":"wpt__css-contain__contain-inline-size-grid-stretches-auto-rows__0","properties":[],"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-contain__contain-inline-size-grid-stretches-auto-rows__1-137","name":"wpt__css-contain__contain-inline-size-grid-stretches-auto-rows__1","properties":[{"type":"Display","data":"GRID"},{"type":"MinHeight","data":{"type":"length","px":100}},{"type":"GridTemplateRows","data":"auto"},{"type":"Contain","data":["INLINE_SIZE"]}],"meta":{"sourceTag":"grid"}},{"id":"contain-inline-size-grid-stretches-auto-rows__1__0-138","name":"contain-inline-size-grid-stretches-auto-rows__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-grid-stretches-auto-rows__1-137"},"meta":{"role":"ws-after"}},{"id":"contain-inline-size-grid-stretches-auto-rows__1__1-139","name":"contain-inline-size-grid-stretches-auto-rows__1__1","properties":[{"type":"AlignSelf","data":"END"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-grid-stretches-auto-rows__1-137"}}]}
"""#

    /// css-contain/contain-inline-size-grid-indefinite-height-min-height-flex-row.
    static let FLEX_ROW = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-inline-size-grid-indefinite-height-min-height-flex-row__0-132","name":"wpt__css-contain__contain-inline-size-grid-indefinite-height-min-height-flex-row__0","properties":[],"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-contain__contain-inline-size-grid-indefinite-height-min-height-flex-row__1-133","name":"wpt__css-contain__contain-inline-size-grid-indefinite-height-min-height-flex-row__1","properties":[{"type":"Display","data":"GRID"},{"type":"MinHeight","data":{"type":"length","px":100}},{"type":"GridTemplateRows","data":[{"fr":1}]},{"type":"Contain","data":["INLINE_SIZE"]}],"meta":{"sourceTag":"grid"}},{"id":"contain-inline-size-grid-indefinite-height-min-height-flex-row__1__0-134","name":"contain-inline-size-grid-indefinite-height-min-height-flex-row__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-grid-indefinite-height-min-height-flex-row__1-133"},"meta":{"role":"ws-after"}},{"id":"contain-inline-size-grid-indefinite-height-min-height-flex-row__1__1-135","name":"contain-inline-size-grid-indefinite-height-min-height-flex-row__1__1","properties":[{"type":"AlignSelf","data":"LAST_BASELINE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-grid-indefinite-height-min-height-flex-row__1-133"}}]}
"""#

    /// css-flexbox/abspos/position-absolute-006: the item already fills the grid (passes today).
    static let ABSOLUTE_006 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-flexbox__abspos__position-absolute-006__0-325","name":"wpt__css-flexbox__abspos__position-absolute-006__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-flexbox__abspos__position-absolute-006__1-326","name":"wpt__css-flexbox__abspos__position-absolute-006__1","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Display","data":"GRID"},{"type":"Position","data":"RELATIVE"}]},{"id":"abspos__position-absolute-006__1__0-327","name":"abspos__position-absolute-006__1__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Display","data":"FLEX"},{"type":"AlignItems","data":"CENTER"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css-flexbox__abspos__position-absolute-006__1-326"}},{"id":"abspos__position-absolute-006__1__0__0-328","name":"abspos__position-absolute-006__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"abspos__position-absolute-006__1__0-327"}}]}
"""#

    /// css-display/display-contents-alignment-002: content of unknown height (passes today).
    static let ALIGNMENT_002 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-display__display-contents-alignment-002__0-005","name":"wpt__css-display__display-contents-alignment-002__0","properties":[],"text":"Test passes if there's a blue square horizontally centered inside the box.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-display__display-contents-alignment-002__1-006","name":"wpt__css-display__display-contents-alignment-002__1","properties":[{"type":"Display","data":"GRID"},{"type":"Width","data":{"type":"length","px":300}},{"type":"Height","data":{"type":"length","px":300}},{"type":"JustifyItems","data":"CENTER"},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}}]},{"id":"display-contents-alignment-002__1__0-007","name":"display-contents-alignment-002__1__0","properties":[{"type":"Display","data":"CONTENTS"},{"type":"JustifyItems","data":"START"}],"slot":{"parent":"wpt__css-display__display-contents-alignment-002__1-006"}},{"id":"display-contents-alignment-002__1__0__0-008","name":"display-contents-alignment-002__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"JustifySelf","data":{"type":"auto"}}],"slot":{"parent":"display-contents-alignment-002__1__0-007"}}]}
"""#
}
