//
//  TableOverflowTests.swift
//  Wave 58 — `overflow: auto` and `scroll` mean `visible` on a table (CSS 2.1
//  errata s.11.1.1b). The table is CSS2/css21-errata/s-11-1-1b-003's, verbatim:
//  a 20 px square lifted 15 px out of the table by its negative margin, of which
//  a 5 px strip was left. Kotlin twin: TableOverflowTest.
//

import XCTest
@testable import StyleConverterRuntime

final class TableOverflowTests: XCTestCase {

    private let table003 = ##"""
        {"id":"wpt__css2__css21-errata__s-11-1-1b-003__1-141","name":"wpt__CSS2__css21-errata__s-11-1-1b-003__1","properties":[{"type":"OverflowX","data":"AUTO"},{"type":"OverflowY","data":"AUTO"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},
        {"id":"css21-errata__s-11-1-1b-003__1__0-142","name":"css21-errata__s-11-1-1b-003__1__0","properties":[],"slot":{"parent":"wpt__css2__css21-errata__s-11-1-1b-003__1-141"},"meta":{"sourceTag":"tr"}},
        {"id":"css21-errata__s-11-1-1b-003__1__0__0-143","name":"css21-errata__s-11-1-1b-003__1__0__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"css21-errata__s-11-1-1b-003__1__0-142"},"meta":{"sourceTag":"td"}},
        {"id":"css21-errata__s-11-1-1b-003__1__0__0__0-144","name":"css21-errata__s-11-1-1b-003__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":20}},{"type":"MarginTop","data":{"px":-15}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}],"slot":{"parent":"css21-errata__s-11-1-1b-003__1__0__0-143"}}
    """##

    /// s-11-1-1b-008's table: `hidden` does apply.
    private let table008 = ##"""
        {"id":"wpt__css2__css21-errata__s-11-1-1b-008__1-162","name":"wpt__CSS2__css21-errata__s-11-1-1b-008__1","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderSpacing","data":{"type":"single","px":0}},{"type":"TableLayout","data":"FIXED"}],"meta":{"sourceTag":"table"}}
    """##

    @MainActor
    func testTheSquareIsNotCut() throws {
        // Room above the stage's edge, so that the lifted part is on the picture.
        let lowered = table003.replacingOccurrences(
            of: ##"{"type":"BorderSpacing","data":{"type":"single","px":0}}"##,
            with: ##"{"type":"BorderSpacing","data":{"type":"single","px":0}},{"type":"MarginTop","data":{"px":40}}"##)
        XCTAssertEqual(try VerticalDocRaster.box(lowered, VerticalDocRaster.isBlack),
                       CGRect(x: 0, y: 25, width: 20, height: 20))
    }

    /// Wave 63: `tbody { overflow: auto }`, the usual try at a scrolling body, left the table with one column.
    func testATableWhoseRowsOrGroupsSayItKeepsItsColumns() throws {
        let line = ["Top", "Right", "Bottom", "Left"].map { #"{"type":"Border\#($0)Width","data":{"px":1}},{"type":"Border\#($0)Style","data":"SOLID"}"# }.joined(separator: ",")
        func box(_ id: String, _ tag: String, _ parent: String, _ properties: String = "", _ text: String = "") -> String {
            #"{"id":"\#(id)","name":"\#(id)","properties":[\#(properties)],"slot":{"parent":"\#(parent)"},\#(text)"meta":{"sourceTag":"\#(tag)"}}"#
        }
        func cell(_ id: String, _ row: String) -> String { box(id, "td", row, line, #""text":"\#(id)","#) }
        func cols(_ overflow: String, _ collapse: String) throws -> Int? {
            let scroll = #"{"type":"OverflowX","data":"\#(overflow)"},{"type":"OverflowY","data":"\#(overflow)"}"#
            let boxes = [box("g", "tbody", "t", scroll), box("r", "tr", "g", scroll), cell("a", "r"), cell("b", "r"), box("s", "tr", "g"), cell("c", "s"), cell("d", "s")]
            let flat = #"[{"id":"t","name":"t","properties":[{"type":"BorderCollapse","data":"\#(collapse)"}],"meta":{"sourceTag":"table"}},\#(boxes.joined(separator: ","))]"#
            let table = try XCTUnwrap(IRComposer.compose(try JSONDecoder().decode([IRComponent].self, from: Data(flat.utf8))).first)
            return TableSpanGrid.of(CollapsedBorderConflict.resolve(table) ?? table)?.cols
        }
        for collapse in ["SEPARATE", "COLLAPSE"] {
            XCTAssertEqual(try ["VISIBLE", "AUTO", "SCROLL"].map { try cols($0, collapse) }, [2, 2, 2], collapse)
        }
        // Browsers cut at a group with `hidden`, which the tracks do not.
        XCTAssertNil(try cols("HIDDEN", "SEPARATE"))
    }

    func testOnlyScrollingOnTablePartsIsDropped() throws {
        func kept(_ json: String) throws -> [String] {
            let c = try JSONDecoder().decode(IRComponent.self, from: Data(json.utf8))
            return TableOverflow.resolve(c).properties.map(\.type).filter { $0.hasPrefix("Overflow") }
        }
        let table = String(table003.split(separator: "\n")[0].dropLast())
        XCTAssertEqual(try kept(table), [])
        XCTAssertEqual(try kept(table008), ["OverflowX", "OverflowY"])
        XCTAssertEqual(try kept(table.replacingOccurrences(of: ##""table""##, with: ##""div""##)), ["OverflowX", "OverflowY"])
    }
}
