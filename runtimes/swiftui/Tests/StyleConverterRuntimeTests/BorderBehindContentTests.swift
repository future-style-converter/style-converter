//
//  BorderBehindContentTests.swift
//  StyleConverterRuntimeTests — wave 58 (lane L26).
//
//  CSS 2.1 Appendix E: a box's border is painted before its descendants. The
//  grid is the first of css-grid/abspos/descendant-static-position-001: content
//  20 px wide, a 40-px column, so the grey box runs over the right border.
//  Fails with `StyleBuilder.borderBehindContent` always false.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class BorderBehindContentTests: XCTestCase {

    private let grid = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-grid__abspos__descendant-static-position-001__1-002","name":"wpt__css-grid__abspos__descendant-static-position-001__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Display","data":"GRID"},{"type":"GridTemplateRows","data":[{"px":40}]},{"type":"GridTemplateColumns","data":[{"px":40}]},{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":3}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"Width","data":{"type":"length","px":20}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":4}},{"type":"PaddingBottom","data":{"px":6}},{"type":"PaddingLeft","data":{"px":1}}],"meta":{"role":"ws-after"}},
        {"id":"abspos__descendant-static-position-001__0__0-003","name":"abspos__descendant-static-position-001__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BackgroundClip","data":["CONTENT_BOX"]}],"slot":{"parent":"wpt__css-grid__abspos__descendant-static-position-001__1-002"}},
        {"id":"abspos__descendant-static-position-001__0__0__0-004","name":"abspos__descendant-static-position-001__0__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"GridColumnStart","data":{"type":"number","number":1}},{"type":"GridColumnEnd","data":{"type":"number","number":2}}],"slot":{"parent":"abspos__descendant-static-position-001__0__0-003"}},
        {"id":"abspos__descendant-static-position-001__0__0__0__0-005","name":"abspos__descendant-static-position-001__0__0__0__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"abspos__descendant-static-position-001__0__0__0-004"},"meta":{"role":"ws-after"}},
        {"id":"abspos__descendant-static-position-001__0__0__0__1-006","name":"abspos__descendant-static-position-001__0__0__0__1","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"grey"}}],"slot":{"parent":"abspos__descendant-static-position-001__0__0__0-004"}}
        ]}
        """#

    @MainActor func testContentThatOverflowsCoversTheBorder() throws {
        let page = try ComposedRaster(try ComposedRaster.roots(grid)[0], height: 80)
        // Border 3 + padding 1: green 4...23, grey 24...43; the border-right is 28...29.
        XCTAssertEqual(page.span(ComposedRaster.green, row: 20), 4...23)
        XCTAssertEqual(page.span([128, 128, 128], row: 20), 24...43)
        // A span does not see a line inside it: the pixel where they cross.
        XCTAssertEqual(page.rgb(28, 20), [128, 128, 128])
        // The left border still shows, and the right one below the boxes.
        XCTAssertEqual(page.rgb(1, 20), [0, 0, 0])
        XCTAssertEqual(page.rgb(28, 50), [0, 0, 0])
    }

    /// One side of another colour: the ring painter draws this border, not the
    /// canvas. Fails when that path lays the ring over the content.
    @MainActor func testARingBorderLiesBehindTheContentToo() throws {
        let blue = #"{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"Width","data":{"type":"length","px":20}},{"type":"PaddingTop""#
        let plain = #"{"type":"Width","data":{"type":"length","px":20}},{"type":"PaddingTop""#
        XCTAssertEqual(grid.components(separatedBy: plain).count, 2)
        let page = try ComposedRaster(
            try ComposedRaster.roots(grid.replacingOccurrences(of: plain, with: blue))[0], height: 80)
        XCTAssertEqual(page.rgb(28, 20), [128, 128, 128])   // the grey box, over the border
        XCTAssertEqual(page.rgb(28, 50), [0, 0, 255])       // the border itself, below the boxes
    }

    private func behind(_ extra: String) throws -> Bool {
        let props = """
            [{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"}\(extra)]
            """
        let list = try JSONDecoder().decode([IRProperty].self, from: Data(props.utf8))
        return StyleBuilder.borderBehindContent(StyleBuilder.build(from: list))
    }

    func testABoxThatClipsAtTheBorderEdgeKeepsTheBorderOnTop() throws {
        XCTAssertTrue(try behind(""))
        // CSS keeps the clipped content off the band; this clip does not.
        XCTAssertFalse(try behind(#",{"type":"OverflowX","data":"HIDDEN"}"#))
        // One solid side beside a radius follows the curve by itself (L28 U8), so nothing clips the content.
        let radius = #",{"type":"BorderTopLeftRadius","data":{"px":9}}"#
        XCTAssertTrue(try behind(radius))
        // Dashed beside solid is still drawn straight and cut round by the subtree clip.
        let dashed = #",{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderLeftStyle","data":"DASHED"}"#
        XCTAssertFalse(try behind(radius + dashed))
    }

    // css-tables/collapsed-border-paint-phase-001 (border-right 50 red, a 100-px
    // green inline-block over it) and -002 (border-right 100 green over a red block).
    private let inlineOver = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-tables__collapsed-border-paint-phase-001__1-164","name":"wpt__css-tables__collapsed-border-paint-phase-001__1","properties":[{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},
        {"id":"collapsed-border-paint-phase-001__1__0-165","name":"collapsed-border-paint-phase-001__1__0","properties":[{"type":"BorderRightWidth","data":{"px":50}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-tables__collapsed-border-paint-phase-001__1-164"},"meta":{"sourceTag":"td"}},
        {"id":"collapsed-border-paint-phase-001__1__0__0-166","name":"collapsed-border-paint-phase-001__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"LineHeight","data":{"multiplier":0,"original":{"type":"number","value":0}}}],"slot":{"parent":"collapsed-border-paint-phase-001__1__0-165"}},
        {"id":"collapsed-border-paint-phase-001__1__0__0__0-167","name":"collapsed-border-paint-phase-001__1__0__0__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"collapsed-border-paint-phase-001__1__0__0-166"}}
        ]}
        """#

    private let blockUnder = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-tables__collapsed-border-paint-phase-002__1-169","name":"wpt__css-tables__collapsed-border-paint-phase-002__1","properties":[{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},
        {"id":"collapsed-border-paint-phase-002__1__0-170","name":"collapsed-border-paint-phase-002__1__0","properties":[{"type":"BorderRightWidth","data":{"px":100}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-tables__collapsed-border-paint-phase-002__1-169"},"meta":{"sourceTag":"td"}},
        {"id":"collapsed-border-paint-phase-002__1__0__0-171","name":"collapsed-border-paint-phase-002__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}}],"slot":{"parent":"collapsed-border-paint-phase-002__1__0-170"}},
        {"id":"collapsed-border-paint-phase-002__1__0__0__0-172","name":"collapsed-border-paint-phase-002__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"collapsed-border-paint-phase-002__1__0__0-171"}}
        ]}
        """#

    /// Tables whose borders CollapsedBorderConflict resolves are drawn in layers:
    /// fails with `TableCellLayers.isBackgroundOnly` always false.
    @MainActor func testACollapsedBorderLiesBetweenBlocksAndInlines() throws {
        let first = try ComposedRaster(try ComposedRaster.roots(inlineOver)[0], height: 120)
        XCTAssertEqual(first.span(ComposedRaster.green, row: 50), 0...99)
        XCTAssertNil(first.span(ComposedRaster.red, row: 50))
        let second = try ComposedRaster(try ComposedRaster.roots(blockUnder)[0], height: 120)
        XCTAssertEqual(second.span(ComposedRaster.green, row: 50), 0...99)
        XCTAssertNil(second.span(ComposedRaster.red, row: 50))
    }

    /// The rule for a cell that draws its own border: over a painted block, under an inline-block.
    /// The picture above does not reach it. Fails with `holdsPaintedBlock` always false.
    func testOnlyAPaintedBlockGoesUnderTheBorderOfItsCell() throws {
        func staysOnTop(_ page: String) throws -> Bool {
            let table = try ComposedRaster.roots(page)[0]
            let cell = try XCTUnwrap(table.children?.first)
            let inherited = table.properties.filter { $0.type == "BorderCollapse" }
            // Without the table's `collapse` the border is an ordinary one.
            XCTAssertFalse(CollapsedBorderPaint.staysOnTop(cell, effective: cell.properties))
            return CollapsedBorderPaint.staysOnTop(cell, effective: cell.properties + inherited)
        }
        XCTAssertTrue(try staysOnTop(blockUnder))
        XCTAssertFalse(try staysOnTop(inlineOver))
    }
}
