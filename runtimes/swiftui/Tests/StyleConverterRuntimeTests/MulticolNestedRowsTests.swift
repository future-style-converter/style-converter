//
//  MulticolNestedRowsTests.swift
//  Wave 58 lane L3 (U1-nested-rows) — a multicol container inside the column
//  of another one makes ROWS of columns where an outer edge cuts it. The N
//  and P rows are shared with the Compose twin (MulticolNestedRowsTest.kt).
//
//  Documents: per-test IR of run wave57-final without the prose line, with the
//  test's name in ids and names shortened to "t". `clipped` is verbatim;
//  `nested001` leaves out what the plan never reads (the declarations at
//  their initial values, colours, overflow, and the green pieces inside the
//  absolute boxes).
//

import XCTest
@testable import StyleConverterRuntime

final class MulticolNestedRowsTests: XCTestCase {

    /// css-anchor-position anchor-position-multicol-nested-001: 4 columns of
    /// 100px; the inner 200px container starts 116px down the outer strip.
    private static let nested001 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1-771","name":"t__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":110}},{"type":"Display","data":"BLOCK"}]},{"id":"t__1__0-772","name":"t__1__0","properties":[{"type":"Height","data":{"type":"length","px":10}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1-771"}},{"id":"t__1__1-773","name":"t__1__1","properties":[{"type":"ColumnCount","data":4},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":630}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1-771"}},{"id":"t__1__1__0-774","name":"t__1__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":144}},{"type":"Height","data":{"type":"length","px":310}},{"type":"PaddingTop","data":{"px":3}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":4}},{"type":"PaddingLeft","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":3}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":4}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1-773"}},{"id":"t__1__1__0__0-775","name":"t__1__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":110}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":144}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1__0-774"}},{"id":"t__1__1__0__1-776","name":"t__1__1__0__1","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":130}},{"type":"Height","data":{"type":"length","px":200}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1__0-774"}},{"id":"t__1__1__0__1__0-777","name":"t__1__1__0__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":54}},{"type":"Height","data":{"type":"length","px":290}},{"type":"PaddingTop","data":{"px":3}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":4}},{"type":"PaddingLeft","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":3}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":4}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1__0__1-776"}},{"id":"t__1__1__0__1__0__0-778","name":"t__1__1__0__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":60}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":54}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1__0__1__0-777"}},{"id":"t__1__1__0__1__0__1-779","name":"t__1__1__0__1__0__1","properties":[{"type":"AnchorName","data":{"type":"single","name":"--a1"}},{"type":"MarginLeft","data":{"px":10}},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":150}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1__0__1__0-777"}},{"id":"t__1__1__0__1__0__2-780","name":"t__1__1__0__1__0__2","properties":[{"type":"Height","data":{"type":"length","px":80}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":54}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1__0__1__0-777"}},{"id":"t__1__1__0__1__0__3-781","name":"t__1__1__0__1__0__3","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":11}},{"type":"Top","data":{"px":66}},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":150}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1__0__1__0-777"}},{"id":"t__1__1__0__2-790","name":"t__1__1__0__2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":13}},{"type":"Top","data":{"px":116}},{"type":"Width","data":{"type":"length","px":90}},{"type":"Height","data":{"type":"length","px":132}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1__0-774"}},{"id":"t__1__2-795","name":"t__1__2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":174}},{"type":"Top","data":{"px":10}},{"type":"Width","data":{"type":"length","px":180}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1-771"}}]}
        """#
    /// css-multicol abspos-multicol-in-second-outer-clipped: 2 columns of
    /// 100px; the inner container is absolute, at its static place (the top).
    private static let clipped = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1-038","name":"t__1","properties":[{"type":"ColumnCount","data":2},{"type":"RowGap","data":{"type":"length","px":0}},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"ColumnFill","data":"AUTO"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"t__1__0-039","name":"t__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"OverflowY","data":"CLIP"},{"type":"Height","data":{"type":"length","px":200}}],"slot":{"parent":"t__1-038"}},{"id":"t__1__0__0-040","name":"t__1__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"ColumnCount","data":2},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"RowGap","data":{"type":"length","px":0}},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":200}},{"type":"ColumnFill","data":"AUTO"}],"slot":{"parent":"t__1__0-039"},"meta":{"role":"ws-after"}},{"id":"t__1__0__0__0-041","name":"t__1__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":300}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"t__1__0__0-040"}},{"id":"t__1__0__1-042","name":"t__1__0__1","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__0-039"},"meta":{"role":"ws-after"}},{"id":"t__1__0__2-043","name":"t__1__0__2","properties":[{"type":"MarginLeft","data":"auto"},{"type":"Width","data":{"type":"percentage","value":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"t__1__0-039"},"meta":{"role":"ws-after"}},{"id":"t__1__0__3-044","name":"t__1__0__3","properties":[{"type":"MarginLeft","data":"auto"},{"type":"Width","data":{"type":"percentage","value":50}},{"type":"Height","data":{"type":"length","px":1000}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"t__1__0-039"}}]}
        """#

    /// Hand-made (not corpus: no document of the run has these shapes): outer
    /// columns of 100px, a strip with 10px of padding, a wrapper with the
    /// given declarations that holds `before` and then the inner container
    /// "-in" (200px high).
    private static func wrapped(_ wrapper: String, before: String = "") -> String {
        let strip = #"{"id":"v-strip","name":"s","properties":[{"type":"Height","data":{"type":"length","px":390}},{"type":"PaddingTop","data":{"px":10}}]}"#
        let wrap = #"{"id":"v-wrap","name":"w","properties":["# + wrapper + #"],"slot":{"parent":"v-strip"}}"#
        let inner = #"{"id":"v-in","name":"i","properties":[{"type":"ColumnCount","data":2},{"type":"Width","data":{"type":"length","px":80}},{"type":"Height","data":{"type":"length","px":200}}],"slot":{"parent":"v-wrap"}}"#
        let list = [strip, wrap, before, inner].filter { !$0.isEmpty }
        return #"{"irVersion":2,"minReaderVersion":2,"components":["# + list.joined(separator: ",") + "]}"
    }
    /// A 60px-high box in the wrapper, before the inner container.
    private static let item60 = #"{"id":"v-item","name":"b","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":60}}],"slot":{"parent":"v-wrap"}}"#

    private typealias Rows = MulticolNestedRows

    /// The component with the id that ends in `suffix`, searched in the tree.
    private func box(_ json: String, _ suffix: String) throws -> IRComponent {
        let document = try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8))
        func find(_ list: [IRComponent]) -> IRComponent? {
            for c in list {
                if c.id.hasSuffix(suffix) { return c }
                if let hit = find(c.children ?? []) { return hit }
            }
            return nil
        }
        return try XCTUnwrap(find(document.components))
    }

    // MARK: - Where the outer edges fall (N rows)

    func testN1AnInnerContainerDownTheStripGetsTheRestOfItsOuterColumn() throws {
        // 3px border + 3px padding + the 110px spacer = 116: 84px are left.
        let cuts = Rows.cuts(in: try box(Self.nested001, "-774"), columnHeightPx: 100)
        XCTAssertEqual(cuts, ["t__1__1__0__1-776": .init(firstRowPx: 84, rowPx: 100)])
    }

    func testN2AnAbsoluteContainerWithoutTopSitsAtItsStaticPlace() throws {
        let cuts = Rows.cuts(in: try box(Self.clipped, "-039"), columnHeightPx: 100)
        XCTAssertEqual(cuts, ["t__1__0__0-040": .init(firstRowPx: 100, rowPx: 100)])
    }

    func testN3AContainerThatFitsInItsOuterColumnIsNotCut() throws {
        // Outer columns of 400px: the inner box ends at 316.
        XCTAssertEqual(Rows.cuts(in: try box(Self.nested001, "-774"), columnHeightPx: 400), [:])
    }

    func testN4TheContentHeightIsTheBorderBox() throws {
        // 290px of content, 3 + 4 of border and 3 + 4 of padding.
        XCTAssertEqual(Rows.flowHeightPx(try box(Self.nested001, "-777")), 304)
        // A declared height wins over what the children add up to.
        XCTAssertEqual(Rows.flowHeightPx(try box(Self.clipped, "-039")), 200)
    }

    // MARK: - Places that are not proven get no entry (P rows)

    func testP1APlainWrapperIsWalkedThrough() throws {
        // The control of the P rows: 10px of padding, then the 60px box.
        let json = Self.wrapped("", before: Self.item60)
        let cuts = Rows.cuts(in: try box(json, "-strip"), columnHeightPx: 100)
        XCTAssertEqual(cuts, ["v-in": .init(firstRowPx: 30, rowPx: 100)])
    }

    func testP2AWrapperWithAVerticalMarginHidesWhatIsInside() throws {
        // The margin moves the inner container down (Chrome: rows of 60).
        let json = Self.wrapped(#"{"type":"MarginTop","data":{"px":30}}"#)
        XCTAssertEqual(Rows.cuts(in: try box(json, "-strip"), columnHeightPx: 100), [:])
    }

    func testP3TheItemsOfAFlexRowOrAGridDoNotStack() throws {
        // Beside the 60px item, not below it (Chrome: first row of 90).
        let flex = Self.wrapped(#"{"type":"Display","data":"FLEX"}"#, before: Self.item60)
        XCTAssertEqual(Rows.cuts(in: try box(flex, "-strip"), columnHeightPx: 100), [:])
        let grid = Self.wrapped(#"{"type":"Display","data":"GRID"}"#, before: Self.item60)
        XCTAssertEqual(Rows.cuts(in: try box(grid, "-strip"), columnHeightPx: 100), [:])
    }

    func testP4ARefusedPropertyOnTheWrapperHidesWhatIsInside() throws {
        // A float leaves the flow; a transform is not at its flow place.
        let float = Self.wrapped(#"{"type":"Float","data":"LEFT"}"#)
        XCTAssertEqual(Rows.cuts(in: try box(float, "-strip"), columnHeightPx: 100), [:])
    }

    func testP5ALogicalMarginOrPaddingIsRefusedLikeAPhysicalOne() throws {
        // margin-block-start is margin-top here: same answer as P2.
        let margin = Self.wrapped(#"{"type":"MarginBlockStart","data":{"px":30}}"#)
        XCTAssertEqual(Rows.cuts(in: try box(margin, "-strip"), columnHeightPx: 100), [:])
        // The inline spellings are refused too: the side is not resolved.
        let inline = Self.wrapped(#"{"type":"MarginInlineStart","data":{"px":30}}"#)
        XCTAssertEqual(Rows.cuts(in: try box(inline, "-strip"), columnHeightPx: 100), [:])
        // padding-block-start moves the inner container down by 30px.
        let padding = Self.wrapped(#"{"type":"PaddingBlockStart","data":{"px":30}}"#)
        XCTAssertEqual(Rows.cuts(in: try box(padding, "-strip"), columnHeightPx: 100), [:])
        // A logical border side IS resolved (BorderSideExtractor): 10 + 5 of
        // bands, so 85px are left of the first outer column.
        let border = Self.wrapped(
            #"{"type":"BorderBlockStartWidth","data":{"px":5}},{"type":"BorderBlockStartStyle","data":"SOLID"}"#)
        let cuts = Rows.cuts(in: try box(border, "-strip"), columnHeightPx: 100)
        XCTAssertEqual(cuts, ["v-in": .init(firstRowPx: 85, rowPx: 100)])
    }

    func testP6AFirstChildMarginLeavesADeclaredHeightBoxWithoutATopBand() throws {
        // The 20px margin of the kid collapses through the top of the 60px
        // box and moves it down (CSS 2.1 §8.3.1): the inner container stands
        // 20px lower than the heights add up to, so nothing is proven.
        let kid = #"{"id":"v-kid","name":"k","properties":[{"type":"MarginTop","data":{"px":20}},{"type":"Height","data":{"type":"length","px":10}}],"slot":{"parent":"v-item"}}"#
        let json = Self.wrapped("", before: Self.item60 + "," + kid)
        XCTAssertNil(Rows.flowHeightPx(try box(json, "-item")))
        XCTAssertEqual(Rows.cuts(in: try box(json, "-strip"), columnHeightPx: 100), [:])
        // With a top padding on the box the margin stays inside: proven.
        let padded = #"{"id":"v-item","name":"b","properties":[{"type":"PaddingTop","data":{"px":1}},{"type":"Height","data":{"type":"length","px":59}}],"slot":{"parent":"v-wrap"}}"#
        let kept = Self.wrapped("", before: padded + "," + kid)
        XCTAssertEqual(Rows.flowHeightPx(try box(kept, "-item")), 60)
        let cuts = Rows.cuts(in: try box(kept, "-strip"), columnHeightPx: 100)
        XCTAssertEqual(cuts, ["v-in": .init(firstRowPx: 30, rowPx: 100)])
    }

    // MARK: - The rows (N rows)

    func testN5RowsFollowTheOuterEdges() {
        // nested-001: 304px of content in 2 columns, rows of 84 and 100.
        let rows = Rows.rows(cuts: .init(firstRowPx: 84, rowPx: 100), innerHeightPx: 200,
                             contentPx: 304, columnCount: 2)
        XCTAssertEqual(rows, [
            .init(index: 0, heightPx: 84, windows: [.init(column: 0, consumedPx: 0),
                                                    .init(column: 1, consumedPx: 84)]),
            .init(index: 1, heightPx: 100, windows: [.init(column: 0, consumedPx: 168),
                                                     .init(column: 1, consumedPx: 268)]),
        ])
    }

    func testN6TheLastRowStopsWithTheContent() {
        // clipped: 300px of content, two rows of 100; the fourth column is empty.
        let rows = Rows.rows(cuts: .init(firstRowPx: 100, rowPx: 100), innerHeightPx: 200,
                             contentPx: 300, columnCount: 2)
        XCTAssertEqual(rows.map(\.windows.count), [2, 1])
        XCTAssertEqual(rows.last?.windows.first?.consumedPx, 200)
    }

    func testN7WhatIsLeftAtTheEndOfTheBoxOverflowsInItsLastRow() {
        // 500px of content in a 150px box cut after 100: 2 columns of 100,
        // then columns of 50 until the content ends (css-multicol-1 §8.2).
        let rows = Rows.rows(cuts: .init(firstRowPx: 100, rowPx: 100), innerHeightPx: 150,
                             contentPx: 500, columnCount: 2)
        XCTAssertEqual(rows.map(\.heightPx), [100, 50])
        XCTAssertEqual(rows.last?.windows.count, 6)
    }
}
