//
//  TableContentsFixupTests.swift
//  Wave 58 lane L7 (U6) — TableContentsFixup on wave57-final documents, verbatim.
//  The Compose twin is TableContentsFixupTest.
//

import XCTest
@testable import StyleConverterRuntime

final class TableContentsFixupTests: XCTestCase {

    /// css-display/display-contents-tr-001 — two rows without a box.
    private let contentsRows = #"""
        {"id":"wpt__css-display__display-contents-tr-001__1-246","name":"wpt__css-display__display-contents-tr-001__1","properties":[{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},
        {"id":"display-contents-tr-001__1__0-247","name":"display-contents-tr-001__1__0","properties":[{"type":"Display","data":"CONTENTS"}],"slot":{"parent":"wpt__css-display__display-contents-tr-001__1-246"},"meta":{"sourceTag":"tr","role":"ws-after"}},
        {"id":"display-contents-tr-001__1__0__0-248","name":"display-contents-tr-001__1__0__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"display-contents-tr-001__1__0-247"},"text":"PA","meta":{"sourceTag":"td"}},
        {"id":"display-contents-tr-001__1__1-249","name":"display-contents-tr-001__1__1","properties":[{"type":"Display","data":"CONTENTS"}],"slot":{"parent":"wpt__css-display__display-contents-tr-001__1-246"},"meta":{"sourceTag":"tr"}},
        {"id":"display-contents-tr-001__1__1__0-250","name":"display-contents-tr-001__1__1__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"display-contents-tr-001__1__1-249"},"text":"SS","meta":{"sourceTag":"td"}}
    """#

    /// css-display/display-contents-td-001 — four cells without a box.
    private let contentsCells = #"""
        {"id":"wpt__css-display__display-contents-td-001__2-231","name":"wpt__css-display__display-contents-td-001__2","properties":[{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},
        {"id":"display-contents-td-001__1__0-232","name":"display-contents-td-001__1__0","properties":[],"slot":{"parent":"wpt__css-display__display-contents-td-001__2-231"},"meta":{"sourceTag":"tr"}},
        {"id":"display-contents-td-001__1__0__0-233","name":"display-contents-td-001__1__0__0","properties":[{"type":"Display","data":"CONTENTS"},{"type":"PaddingRight","data":{"original":{"v":3,"u":"EM"}}}],"slot":{"parent":"display-contents-td-001__1__0-232"},"text":"P","meta":{"sourceTag":"td"}},
        {"id":"display-contents-td-001__1__0__1-234","name":"display-contents-td-001__1__0__1","properties":[{"type":"Display","data":"CONTENTS"},{"type":"PaddingRight","data":{"original":{"v":3,"u":"EM"}}}],"slot":{"parent":"display-contents-td-001__1__0-232"},"text":"A","meta":{"sourceTag":"td"}},
        {"id":"display-contents-td-001__1__0__2-235","name":"display-contents-td-001__1__0__2","properties":[{"type":"Display","data":"CONTENTS"},{"type":"PaddingRight","data":{"original":{"v":3,"u":"EM"}}}],"slot":{"parent":"display-contents-td-001__1__0-232"},"text":"S","meta":{"sourceTag":"td"}},
        {"id":"display-contents-td-001__1__0__3-236","name":"display-contents-td-001__1__0__3","properties":[{"type":"Display","data":"CONTENTS"},{"type":"PaddingRight","data":{"original":{"v":3,"u":"EM"}}}],"slot":{"parent":"display-contents-td-001__1__0-232"},"text":"S","meta":{"sourceTag":"td"}}
    """#

    /// css-tables/anonymous-table-ws-001 — text directly in a table.
    private let looseText = #"""
        {"id":"wpt__css-tables__anonymous-table-ws-001__1-066","name":"wpt__css-tables__anonymous-table-ws-001__1","properties":[{"type":"Display","data":"TABLE"},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["monospace"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}}],"text":"a b"}
    """#

    /// css-tables/anonymous-table-cell-margin-collapsing — blocks directly in rows.
    private let looseBlocks = #"""
        {"id":"wpt__css-tables__anonymous-table-cell-margin-collapsing__1-057","name":"wpt__css-tables__anonymous-table-cell-margin-collapsing__1","properties":[{"type":"Display","data":"TABLE"},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},
        {"id":"anonymous-table-cell-margin-collapsing__1__0-058","name":"anonymous-table-cell-margin-collapsing__1__0","properties":[{"type":"Display","data":"TABLE_ROW"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-tables__anonymous-table-cell-margin-collapsing__1-057"},"meta":{"role":"ws-after"}},
        {"id":"anonymous-table-cell-margin-collapsing__1__0__0-059","name":"anonymous-table-cell-margin-collapsing__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"MarginTop","data":{"px":50}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":50}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"anonymous-table-cell-margin-collapsing__1__0-058"},"meta":{"role":"ws-after"}},
        {"id":"anonymous-table-cell-margin-collapsing__1__0__0__0-060","name":"anonymous-table-cell-margin-collapsing__1__0__0__0","properties":[{"type":"MarginTop","data":{"px":50}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":50}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"anonymous-table-cell-margin-collapsing__1__0__0-059"}},
        {"id":"anonymous-table-cell-margin-collapsing__1__0__1-061","name":"anonymous-table-cell-margin-collapsing__1__0__1","properties":[{"type":"MarginTop","data":{"px":50}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":50}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"anonymous-table-cell-margin-collapsing__1__0-058"}},
        {"id":"anonymous-table-cell-margin-collapsing__1__1-062","name":"anonymous-table-cell-margin-collapsing__1__1","properties":[{"type":"Display","data":"TABLE_ROW"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-tables__anonymous-table-cell-margin-collapsing__1-057"},"meta":{"role":"ws-after"}},
        {"id":"anonymous-table-cell-margin-collapsing__1__1__0-063","name":"anonymous-table-cell-margin-collapsing__1__1__0","properties":[{"type":"MarginTop","data":{"px":50}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":50}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"anonymous-table-cell-margin-collapsing__1__1-062"}},
        {"id":"anonymous-table-cell-margin-collapsing__1__2-064","name":"anonymous-table-cell-margin-collapsing__1__2","properties":[{"type":"Display","data":"TABLE_ROW"}],"slot":{"parent":"wpt__css-tables__anonymous-table-cell-margin-collapsing__1-057"}}
    """#

    /// css-tables/height-distribution/percentage-sizing-of-table-cell-children-006 — two cells directly in a table.
    private let looseCells = #"""
        {"id":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-006__2-297","name":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-006__2","properties":[{"type":"Display","data":"TABLE"}]},
        {"id":"height-distribution__percentage-sizing-of-table-cell-children-006__2__0-298","name":"height-distribution__percentage-sizing-of-table-cell-children-006__2__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Height","data":{"type":"percentage","value":100}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-006__2-297"},"meta":{"role":"ws-after"}},
        {"id":"height-distribution__percentage-sizing-of-table-cell-children-006__2__0__0-299","name":"height-distribution__percentage-sizing-of-table-cell-children-006__2__0__0","properties":[{"type":"OverflowY","data":"AUTO"},{"type":"Height","data":{"type":"percentage","value":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"MinHeight","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"height-distribution__percentage-sizing-of-table-cell-children-006__2__0-298"}},
        {"id":"height-distribution__percentage-sizing-of-table-cell-children-006__2__1-300","name":"height-distribution__percentage-sizing-of-table-cell-children-006__2__1","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Height","data":{"type":"length","px":150}}],"slot":{"parent":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-006__2-297"}}
    """#

    /// CSS2/css21-errata/s-11-1-1b-003 — `overflow: auto` on a table.
    private let scroller = #"""
        {"id":"wpt__css2__css21-errata__s-11-1-1b-003__1-141","name":"wpt__CSS2__css21-errata__s-11-1-1b-003__1","properties":[{"type":"OverflowX","data":"AUTO"},{"type":"OverflowY","data":"AUTO"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},
        {"id":"css21-errata__s-11-1-1b-003__1__0-142","name":"css21-errata__s-11-1-1b-003__1__0","properties":[],"slot":{"parent":"wpt__css2__css21-errata__s-11-1-1b-003__1-141"},"meta":{"sourceTag":"tr"}},
        {"id":"css21-errata__s-11-1-1b-003__1__0__0-143","name":"css21-errata__s-11-1-1b-003__1__0__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"css21-errata__s-11-1-1b-003__1__0-142"},"meta":{"sourceTag":"td"}},
        {"id":"css21-errata__s-11-1-1b-003__1__0__0__0-144","name":"css21-errata__s-11-1-1b-003__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":20}},{"type":"MarginTop","data":{"px":-15}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}],"slot":{"parent":"css21-errata__s-11-1-1b-003__1__0__0-143"}}
    """#

    /// css-position/position-relative-008 — a row with `top: 100%`.
    private let moved = #"""
        {"id":"wpt__css-position__position-relative-008__1-216","name":"wpt__css-position__position-relative-008__1","properties":[{"type":"BorderSpacing","data":{"type":"single","px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"meta":{"sourceTag":"table"}},
        {"id":"position-relative-008__1__0-217","name":"position-relative-008__1__0","properties":[],"slot":{"parent":"wpt__css-position__position-relative-008__1-216"},"meta":{"sourceTag":"tbody"}},
        {"id":"position-relative-008__1__0__0-218","name":"position-relative-008__1__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":100}],"slot":{"parent":"position-relative-008__1__0-217"},"meta":{"sourceTag":"tr"}},
        {"id":"position-relative-008__1__0__0__0-219","name":"position-relative-008__1__0__0__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"position-relative-008__1__0__0-218"},"meta":{"sourceTag":"td"}},
        {"id":"position-relative-008__1__0__0__0__0-220","name":"position-relative-008__1__0__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"position-relative-008__1__0__0__0-219"}}
    """#

    /// css-backgrounds/animations/background-color-animation-with-table4 — `columns: 2` on a table.
    private let columns = #"""
        {"id":"wpt__css-backgrounds__animations__background-color-animation-with-table4__0-023","name":"wpt__css-backgrounds__animations__background-color-animation-with-table4__0","properties":[{"type":"Width","data":{"type":"length","px":160}},{"type":"ColumnCount","data":2}],"meta":{"sourceTag":"table"}},
        {"id":"animations__background-color-animation-with-table4__0__0-024","name":"animations__background-color-animation-with-table4__0__0","properties":[{"type":"AnimationName","data":[{"type":"identifier","name":"bgcolor"}]},{"type":"AnimationDuration","data":{"type":"app.irmodels.properties.animations.AnimationDurationProperty.AnimationDurationValue.Durations","durations":[{"ms":100,"original":{"v":0.1,"u":"S"}}]}},{"type":"AnimationTimingFunction","data":[{"cb":[0.25,0.1,0.25,1],"original":"ease"}]},{"type":"AnimationDelay","data":[{"ms":0,"original":{"v":0,"u":"S"}}]},{"type":"AnimationIterationCount","data":[1]},{"type":"AnimationDirection","data":["NORMAL"]},{"type":"AnimationFillMode","data":["NONE"]},{"type":"AnimationPlayState","data":["RUNNING"]}],"slot":{"parent":"wpt__css-backgrounds__animations__background-color-animation-with-table4__0-023"},"meta":{"sourceTag":"tr"}},
        {"id":"animations__background-color-animation-with-table4__0__0__0-025","name":"animations__background-color-animation-with-table4__0__0__0","properties":[{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"animations__background-color-animation-with-table4__0__0-024"},"text":"1","meta":{"sourceTag":"td"}},
        {"id":"animations__background-color-animation-with-table4__0__1-026","name":"animations__background-color-animation-with-table4__0__1","properties":[{"type":"AnimationName","data":[{"type":"identifier","name":"bgcolor"}]},{"type":"AnimationDuration","data":{"type":"app.irmodels.properties.animations.AnimationDurationProperty.AnimationDurationValue.Durations","durations":[{"ms":100,"original":{"v":0.1,"u":"S"}}]}},{"type":"AnimationTimingFunction","data":[{"cb":[0.25,0.1,0.25,1],"original":"ease"}]},{"type":"AnimationDelay","data":[{"ms":0,"original":{"v":0,"u":"S"}}]},{"type":"AnimationIterationCount","data":[1]},{"type":"AnimationDirection","data":["NORMAL"]},{"type":"AnimationFillMode","data":["NONE"]},{"type":"AnimationPlayState","data":["RUNNING"]}],"slot":{"parent":"wpt__css-backgrounds__animations__background-color-animation-with-table4__0-023"},"meta":{"sourceTag":"tr"}},
        {"id":"animations__background-color-animation-with-table4__0__1__0-027","name":"animations__background-color-animation-with-table4__0__1__0","properties":[{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"animations__background-color-animation-with-table4__0__1-026"},"text":"2","meta":{"sourceTag":"td"}}
    """#

    private func table(_ components: String) throws -> IRComponent {
        let doc = #"{"irVersion":2,"minReaderVersion":2,"components":["# + components + "]}"
        return try XCTUnwrap(JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components.first)
    }

    /// "row(cell,cell) row(cell)" with every cell's text.
    private func shape(_ table: IRComponent?) -> String {
        let rows = (table?.children ?? []).map { row -> String in
            let cells = (row.children ?? []).map { $0.text ?? "\($0.children?.count ?? 0) boxes" }
            return "row(" + cells.joined(separator: ",") + ")"
        }
        return rows.joined(separator: " ")
    }

    func testTheMissingPartsAreAdded() throws {
        // Two cells: their row is there from composition on (ComposedTreeRules T3), as on Compose.
        let rows = try table(contentsRows)
        XCTAssertEqual(shape(TableContentsFixup.resolve(rows) ?? rows), "row(PA,SS)")
        XCTAssertEqual(shape(TableContentsFixup.resolve(try table(contentsCells))), "row(PASS)")
        XCTAssertEqual(shape(TableContentsFixup.resolve(try table(looseText))), "row(a b)")
        XCTAssertEqual(shape(TableContentsFixup.resolve(try table(looseBlocks))), "row(1 boxes) row(1 boxes) row()")
        XCTAssertEqual(TableContentsFixup.resolve(try table(columns))?.properties.map(\.type), ["Width"])
        XCTAssertEqual(TableContentsFixup.resolve(try table(scroller))?.properties.map(\.type), ["BorderSpacing"])
    }

    @MainActor func testTheRowStaysInItsTable() throws {
        VerticalDocRaster.inter(true); defer { VerticalDocRaster.inter(false) }
        XCTAssertEqual(try VerticalDocRaster.box(moved, VerticalDocRaster.isGreen), CGRect(x: 0, y: 0, width: 100, height: 100))
    }

    func testACompleteTableIsLeftAlone() throws {
        XCTAssertNil(TableContentsFixup.resolve(try table(contentsRows)))
        let fixed = try XCTUnwrap(TableContentsFixup.resolve(try table(contentsCells)))
        XCTAssertNil(TableContentsFixup.resolve(fixed))
        // Cells by `display` alone keep their path.
        XCTAssertNil(TableContentsFixup.resolve(try table(looseCells)))
    }

    @MainActor func testTheWordStandsOnOneLine() throws {
        VerticalDocRaster.inter(true); defer { VerticalDocRaster.inter(false) }
        // Two lines were 20 px wide and 32 px high.
        let ink = try VerticalDocRaster.box(contentsRows, VerticalDocRaster.isBlack)
        XCTAssertLessThan(ink.height, 16, "\(ink)")
        XCTAssertGreaterThan(ink.width, 36, "\(ink)")
    }

    @MainActor func testTheRowsAreAsHighAsTheirCollapsedMargins() throws {
        XCTAssertEqual(try VerticalDocRaster.box(looseBlocks, VerticalDocRaster.isGreen),
                       CGRect(x: 0, y: 0, width: 100, height: 100))
    }
}
