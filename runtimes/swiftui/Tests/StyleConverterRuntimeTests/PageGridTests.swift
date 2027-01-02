//
//  PageGridTests.swift
//  Wave 60 (lane ios) — track forms and stretched items of the grids on ordinary pages.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageGridTests: XCTestCase {

    private func kinds(_ json: String) throws -> [GridTrack.Kind] {
        let data = try JSONDecoder().decode(IRValue.self, from: Data(json.utf8))
        var layout = LayoutAggregate()
        GridExtractor.contribute([IRProperty(type: "GridTemplateColumns", data: data)], into: &layout)
        return layout.gridTemplateColumns?.tracks.map(\.kind) ?? []
    }

    /// `36% 1fr` (curriculum-vitae), `max-content 1fr` (contact-corporate) and
    /// `repeat(2, minmax(0, 1fr))` (product-grid) all came out as one column.
    func testTrackForms() throws {
        XCTAssertEqual(try kinds(#"[36, {"fr": 1}]"#), [.percent(36), .flexible(weight: 1)])
        XCTAssertEqual(try kinds(#"["max-content", {"fr": 1}]"#), [.content, .flexible(weight: 1)])
        XCTAssertEqual(try kinds(#"[{"repeat": 2, "tracks": [{"min": {"px": 0}, "max": {"fr": 1}}]}]"#),
                       [.flexible(weight: 1), .flexible(weight: 1)])
    }

    /// Wave 64, css-grid-1 §11.8: columns that `justify-content` moves do not take the free room.
    func testAutomaticColumnsThatAreMovedStayNarrow() {
        func widths(_ justify: AlignmentKeyword?) -> [CGFloat] {
            GridTrackMath.columnWidths(tracks: [.automatic, .fixed(px: 20)], containerWidth: 100, columnGap: 0, maxContent: [30, 20],
                                       stretches: FlexWrapPlan.alignContentStretches(justify))
        }
        for word in [nil, AlignmentKeyword.normal, .stretch] { XCTAssertEqual(widths(word), [80, 20]) }
        for word in [AlignmentKeyword.center, .end, .start, .spaceAround] { XCTAssertEqual(widths(word), [30, 20], "\(word)") }
    }

    /// Wave 64, css-grid-1 §6.2: an item that is placed in its area is as wide as its content, and as the area when that is longer.
    func testAPlacedItemThatBreaksItsLinesIsAsWideAsItsArea() {
        let item = IRComponent(id: "x", name: "x", properties: [], selectors: nil, media: nil, children: nil, slot: nil, text: "a", pseudos: nil, meta: nil)
        var layout = LayoutAggregate()
        layout.gridTemplateColumns = GridTrackList(tracks: [GridTrack(kind: .automatic)])
        layout.justifyItems = .center
        func widths(_ line: CGFloat) -> [Int: CGFloat] {
            GridStretchWidth.plan(children: [item], cells: [GridCell(col: 0, row: 0, colSpan: 1, rowSpan: 1)], parent: layout, columnGap: 0,
                                  contentWidth: 100, extent: { _ in line }, least: { _ in 20 })
        }
        XCTAssertEqual(widths(300), [0: 100])
        XCTAssertEqual(widths(60), [:])
    }

    /// Wave 64, css-grid-1 §11.5, §11.6: a sentence does not make its automatic column wider than the grid.
    func testAutomaticColumnsFitTheGrid() {
        func widths(_ most: [CGFloat], _ least: [CGFloat], _ tracks: [GridTrack.Kind] = [.automatic, .automatic]) -> [CGFloat] {
            GridTrackMath.columnWidths(tracks: tracks, containerWidth: 110, columnGap: 10, maxContent: most, least: least)
        }
        XCTAssertEqual(widths([500, 20], [40, 20]), [80, 20])
        XCTAssertEqual(widths([500, 500], [70, 10]), [80, 20], "the longest word is the least")
        XCTAssertEqual(widths([500, 500], [90, 60]), [90, 60], "two words that do not fit stick out")
        XCTAssertEqual(widths([500, 500], [0, 0], [.content, .automatic]), [500, 0], "max-content keeps its line")
        XCTAssertEqual(widths([30, 20], [10, 10]), [55, 45], "room is left: shared out as before")
    }

    /// Wave 61, css-grid-1 §11.7.1: `minmax(40px, 2fr)` takes two parts, and never less than its 40px.
    func testAFlexibleTrackWithALeastSizeHasItsWeight() throws {
        func widths(_ json: String, _ room: CGFloat = 150) throws -> [CGFloat] {
            let tracks = try kinds(json)
            return GridTrackMath.columnWidths(tracks: tracks, containerWidth: room, columnGap: 0, maxContent: [CGFloat](repeating: 10, count: tracks.count))
        }
        func floored(_ px: Int, _ fr: Int) -> String { #"{"min":{"px":\#(px)},"max":{"fr":\#(fr)}}"# }
        XCTAssertEqual(try widths("[\(floored(40, 1)),\(floored(40, 2))]"), [50, 100])
        // The share of the first is below its 80px: it leaves the sharing, and nothing sticks out.
        XCTAssertEqual(try widths("[\(floored(80, 1)),\(floored(40, 2))]"), [80, 70])
        XCTAssertEqual(try widths(#"[{"px":30},\#(floored(20, 1)),{"fr":2}]"#), [30, 40, 80])
        XCTAssertEqual(try widths(#"[{"min":{"px":40},"max":{"fr":1}},{"min":{"expr":"calc(10% + 1px)"},"max":{"fr":2}}]"#), [50, 100])
        XCTAssertEqual(try kinds(#"{"expr":"minmax(40px, 2fr)"}"#), [.floored(min: 40, weight: 2)])
        // Less than one part together: the rest stays free.
        XCTAssertEqual(try widths(#"[{"fr":0.5}]"#), [75])
        // And rows, in a grid with a height; without one a row is as high as its content.
        let rows = try kinds("[\(floored(20, 1)),\(floored(20, 2))]")
        let item = (cell: GridCell(col: 0, row: 0, colSpan: 1, rowSpan: 1), height: CGFloat(25))
        let least = GridTrackMath.rowHeights(template: rows, autoRows: nil, rowCount: 2, items: [item], room: 90)
        XCTAssertEqual(GridFlexRows.grown(least, template: rows, gap: 0, height: 90), [30, 60])
        XCTAssertEqual(GridTrackMath.rowHeights(template: rows, autoRows: nil, rowCount: 2, items: [item]), [25, 20])
    }

    /// Wave 61: a word as the low bound is the least size its items ask for (css-grid-1 §7.2.4), beside the weight.
    func testAFlexibleTrackKeepsItsContent() throws {
        func item(_ text: String, _ properties: [IRProperty] = []) -> IRComponent {
            IRComponent(id: text, name: text, properties: properties, selectors: nil, media: nil, children: nil, slot: nil, text: text, pseudos: nil, meta: nil)
        }
        // Ten points a letter.
        func extent(_ box: IRComponent) -> FlexItemExtent.Want? {
            let words = (box.text ?? "").split(separator: " ").map(\.count)
            return box.text == "?" ? nil : FlexItemExtent.Want(least: Double((words.max() ?? 0) * 10), line: Double((box.text ?? "").count * 10))
        }
        func widths(_ columns: String, _ items: [IRComponent], room: CGFloat = 150) throws -> [CGFloat] {
            var layout: LayoutAggregate? = LayoutAggregate()
            GridExtractor.contribute([IRProperty(type: "GridTemplateColumns", data: try JSONDecoder().decode(IRValue.self, from: Data(columns.utf8)))], into: &layout!)
            GridContentFloors.writeOut(&layout, items: items, extent: extent)
            let kinds = try XCTUnwrap(layout?.gridTemplateColumns).tracks.map(\.kind)
            return GridTrackMath.columnWidths(tracks: kinds, containerWidth: room, columnGap: 0, maxContent: [CGFloat](repeating: 10, count: kinds.count))
        }
        func word(_ low: String, _ fr: Int = 1) -> String { #"{"min":"\#(low)","max":{"fr":\#(fr)}}"# }
        let second = #"{"min":{"px":40},"max":{"fr":2}}"#
        for low in ["min-content", "max-content", "auto"] {
            XCTAssertEqual(try widths("[\(word(low)),\(second)]", [item("Aaaaaaaa"), item("B")]), [80, 70], low)
            // A share above the content is the size.
            XCTAssertEqual(try widths("[\(word(low)),\(second)]", [item("Aa"), item("B")]), [50, 100], low)
        }
        // The longest word, or the line; the widest item of the column.
        let items = [item("Aaaaaa aaa"), item("B"), item("Cc"), item("D")]
        XCTAssertEqual(try widths("[\(word("min-content")),\(second)]", items), [60, 90])
        XCTAssertEqual(try widths("[\(word("max-content")),\(second)]", items), [100, 50])
        XCTAssertEqual(try widths(#"[{"repeat":2,"tracks":[\#(word("min-content"))]}]"#, items + [item("Eeeeeeeeeee")]), [110, 40])
        // What hides has no automatic least size (§6.6), and one nobody can measure gives none.
        let hidden = [item("Aaaaaaaa", [IRProperty(type: "OverflowX", data: .string("HIDDEN"))]), item("B")]
        XCTAssertEqual(try widths("[\(word("auto")),\(second)]", hidden), [50, 100])
        XCTAssertEqual(try widths("[\(word("min-content")),\(second)]", hidden), [80, 70])
        XCTAssertEqual(try widths("[\(word("auto")),\(second)]", [item("?"), item("B")]), [50, 100])
        // A written `min-width` stands in the place of the automatic one (§6.6), not of `min-content`.
        let shrinks = { (px: Double) in [item("Aaaaaaaa", [IRProperty(type: "MinWidth", data: .object(["px": .double(px)]))]), item("B")] }
        XCTAssertEqual(try widths("[\(word("auto")),\(second)]", shrinks(0)), [50, 100])
        XCTAssertEqual(try widths("[\(word("auto")),\(second)]", shrinks(60)), [60, 90])
        XCTAssertEqual(try widths("[\(word("min-content")),\(second)]", shrinks(0)), [80, 70])
        XCTAssertEqual(try widths("[\(word("min-content")),\(second)]", [item("Aaaaaaaa", [IRProperty(type: "MaxWidth", data: .object(["px": .double(60)]))]), item("B")]), [60, 90])
    }

    /// Drawn: the whole word is there, and the second column begins behind it.
    @MainActor func testTheRendererAsksForTheContent() throws {
        let color = { (r: Int, b: Int) in #"{"type":"BackgroundColor","data":{"srgb":{"r":\#(r),"g":0,"b":\#(b)}}}"# }
        let grid = try PageExcerpts.root(#"""
        {"irVersion":2,"minReaderVersion":2,"components":[
         {"id":"g","name":"g","properties":[{"type":"Display","data":"GRID"},{"type":"Width","data":{"type":"length","px":150}},
           {"type":"GridTemplateColumns","data":[{"min":"min-content","max":{"fr":1}},{"min":{"px":40},"max":{"fr":2}}]}]},
         {"id":"a","name":"a","slot":{"parent":"g"},"properties":[\#(color(0, 1)),{"type":"Height","data":{"type":"length","px":20}},{"type":"Width","data":{"type":"length","px":90}}]},
         {"id":"b","name":"b","slot":{"parent":"g"},"properties":[\#(color(1, 0)),{"type":"Height","data":{"type":"length","px":20}}]}]}
        """#)
        let view = ComponentRenderer(component: grid).environment(\.wptCaptureMode, true).frame(width: 200, height: 20, alignment: .topLeading)
        let image = try XCTUnwrap(ImageRenderer(content: view).cgImage)
        var bytes = [UInt8](repeating: 0, count: 200 * 20 * 4)
        let context = try XCTUnwrap(CGContext(data: &bytes, width: 200, height: 20, bitsPerComponent: 8, bytesPerRow: 800,
                                              space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        context.draw(image, in: CGRect(x: 0, y: 0, width: 200, height: 20))
        let red = (0..<200).filter { bytes[(10 * 200 + $0) * 4] > 200 }
        XCTAssertEqual(red.min(), 90)
        XCTAssertEqual(red.max(), 149)
    }

    /// Items with content are as wide as their area once the grid's width is known.
    func testItemsWithContentAreStretched() throws {
        let grid = try PageExcerpts.root(PageExcerpts.header)
        let children = try XCTUnwrap(grid.children)
        var layout = LayoutAggregate()
        GridExtractor.contribute(grid.properties, into: &layout)
        let cells = children.indices.map { GridCell(col: $0 % 2, row: $0 / 2, colSpan: 1, rowSpan: 1) }
        let widths = GridStretchWidth.plan(children: children, cells: cells, parent: layout, columnGap: 16,
                                           contentWidth: 300, extent: { _ in 60 })
        XCTAssertEqual(try XCTUnwrap(widths[0]), 60, accuracy: 0.01)
        XCTAssertEqual(try XCTUnwrap(widths[1]), 224, accuracy: 0.01)
    }

    /// Wave 61: a share inside an expression, and one of a padding or a margin, count from the area as well.
    func testSharesOfAnItemCountFromItsArea() {
        func item(_ type: String, _ data: IRValue) -> IRComponent {
            IRComponent(id: "x", name: "x", properties: [IRProperty(type: type, data: data)], selectors: nil, media: nil,
                        children: nil, slot: nil, text: "a", pseudos: nil, meta: nil)
        }
        func expr(_ text: String) -> IRValue { .object(["expr": .string(text)]) }
        let children = [item("Width", expr("calc(100% - 14px)")), item("PaddingLeft", .double(5)), item("MarginLeft", expr("calc(1% + 2px)")),
                        item("Width", expr("var(--w)")), item("Height", expr("calc(50% + 1px)")), item("PaddingLeft", .double(0))]
        var layout = LayoutAggregate()
        layout.gridTemplateColumns = GridTrackList(tracks: [GridTrack(kind: .fixed(px: 60)), GridTrack(kind: .flexible(weight: 1))])
        let cells = children.indices.map { GridCell(col: $0 % 2, row: $0 / 2, colSpan: 1, rowSpan: 1) }
        let areas = GridStretchWidth.areas(children: children, cells: cells, parent: layout, columnGap: 10, contentWidth: 150) { _ in nil }
        XCTAssertEqual(areas, [0: 60, 1: 80, 2: 60, 3: 80])
        // And the stretched width leaves the margins of that size.
        let shared = [item("MarginLeft", .double(20)), item("MarginRight", expr("calc(10% + 2px)"))]
        let widths = GridStretchWidth.plan(children: shared, cells: Array(cells.prefix(2)), parent: layout, columnGap: 10, contentWidth: 150)
        XCTAssertEqual(widths, [0: 48, 1: 70])
    }

    /// `repeat(auto-fit, minmax(240px, 1fr))` in 326px is one column, in 500px two.
    func testRepeatCountsFromTheWidth() {
        func count(_ width: CGFloat, items: Int) -> Int? {
            var layout: LayoutAggregate? = LayoutAggregate()
            layout?.gridTemplateColumns = GridTrackList(tracks: [GridTrack(kind: .adaptive(min: 240, max: nil), collapses: true)])
            GridRepeatCount.writeOut(&layout, contentWidth: width, gap: 16, items: items)
            return layout?.gridTemplateColumns?.tracks.count
        }
        XCTAssertEqual(count(326, items: 3), 1)
        XCTAssertEqual(count(500, items: 3), 2)
        XCTAssertEqual(count(900, items: 1), 1)
    }
}
