//
//  TableCaptionWrapperRasterTests.swift
//  Wave 57 lane L11 (U3) — a table with a caption is a wrapper around the
//  caption and the grid (CSS 2.1 §17.4). Four pages of wave57-open, verbatim,
//  drawn through ComponentRenderer; expected boxes are Chrome's reference
//  pictures. Compose twin: TableCaptionWrapperTest.
//

import XCTest
@testable import StyleConverterRuntime

final class TableCaptionWrapperRasterTests: XCTestCase {

    /// CSS2/css21-errata/s-11-1-1b-001 — a clipped table, an empty caption with a 10 px margin.
    private let topCaption = #"""
        {"id":"wpt__css2__css21-errata__s-11-1-1b-001__1-129","name":"wpt__CSS2__css21-errata__s-11-1-1b-001__1","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},
        {"id":"css21-errata__s-11-1-1b-001__1__0-130","name":"css21-errata__s-11-1-1b-001__1__0","properties":[{"type":"MarginBottom","data":{"px":10}}],"slot":{"parent":"wpt__css2__css21-errata__s-11-1-1b-001__1-129"},"meta":{"sourceTag":"caption","role":"ws-after"}},
        {"id":"css21-errata__s-11-1-1b-001__1__1-131","name":"css21-errata__s-11-1-1b-001__1__1","properties":[],"slot":{"parent":"wpt__css2__css21-errata__s-11-1-1b-001__1-129"},"meta":{"sourceTag":"tr"}},
        {"id":"css21-errata__s-11-1-1b-001__1__1__0-132","name":"css21-errata__s-11-1-1b-001__1__1__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"css21-errata__s-11-1-1b-001__1__1-131"},"meta":{"sourceTag":"td"}},
        {"id":"css21-errata__s-11-1-1b-001__1__1__0__0-133","name":"css21-errata__s-11-1-1b-001__1__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":25}},{"type":"BorderTopWidth","data":{"px":10}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"MarginTop","data":{"px":-15}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}],"slot":{"parent":"css21-errata__s-11-1-1b-001__1__1__0-132"}}
    """#

    /// CSS2/css21-errata/s-11-1-1b-002 — the caption stands below.
    private let bottomCaption = #"""
        {"id":"wpt__css2__css21-errata__s-11-1-1b-002__1-135","name":"wpt__CSS2__css21-errata__s-11-1-1b-002__1","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},
        {"id":"css21-errata__s-11-1-1b-002__1__0-136","name":"css21-errata__s-11-1-1b-002__1__0","properties":[{"type":"MarginTop","data":{"px":10}},{"type":"CaptionSide","data":{"type":"bottom"}}],"slot":{"parent":"wpt__css2__css21-errata__s-11-1-1b-002__1-135"},"meta":{"sourceTag":"caption","role":"ws-after"}},
        {"id":"css21-errata__s-11-1-1b-002__1__1-137","name":"css21-errata__s-11-1-1b-002__1__1","properties":[],"slot":{"parent":"wpt__css2__css21-errata__s-11-1-1b-002__1-135"},"meta":{"sourceTag":"tr"}},
        {"id":"css21-errata__s-11-1-1b-002__1__1__0-138","name":"css21-errata__s-11-1-1b-002__1__1__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"css21-errata__s-11-1-1b-002__1__1-137"},"meta":{"sourceTag":"td"}},
        {"id":"css21-errata__s-11-1-1b-002__1__1__0__0-139","name":"css21-errata__s-11-1-1b-002__1__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":25}},{"type":"BorderBottomWidth","data":{"px":10}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"MarginTop","data":{"px":-15}},{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":15}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}],"slot":{"parent":"css21-errata__s-11-1-1b-002__1__1__0-138"}}
    """#

    /// css-tables/caption-relative-positioning — two tables that hold only a caption.
    private let captionOnly = #"""
        {"id":"wpt__css-tables__caption-relative-positioning__1-150","name":"wpt__css-tables__caption-relative-positioning__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},
        {"id":"caption-relative-positioning__1__0-151","name":"caption-relative-positioning__1__0","properties":[],"slot":{"parent":"wpt__css-tables__caption-relative-positioning__1-150"},"meta":{"sourceTag":"table","role":"ws-after"}},
        {"id":"caption-relative-positioning__1__0__0-152","name":"caption-relative-positioning__1__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"MarginLeft","data":{"px":200}},{"type":"Left","data":{"px":-200}},{"type":"CaptionSide","data":{"type":"top"}}],"slot":{"parent":"caption-relative-positioning__1__0-151"},"meta":{"sourceTag":"caption"}},
        {"id":"caption-relative-positioning__1__1-153","name":"caption-relative-positioning__1__1","properties":[],"slot":{"parent":"wpt__css-tables__caption-relative-positioning__1-150"},"meta":{"sourceTag":"table"}},
        {"id":"caption-relative-positioning__1__1__0-154","name":"caption-relative-positioning__1__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"MarginLeft","data":{"px":200}},{"type":"Left","data":{"px":-200}},{"type":"CaptionSide","data":{"type":"bottom"}}],"slot":{"parent":"caption-relative-positioning__1__1-153"},"meta":{"sourceTag":"caption"}}
    """#

    /// CSS2/abspos/table-caption-passes-abspos-up-001 — the table is the containing block.
    private let positioned = #"""
        {"id":"wpt__css2__abspos__table-caption-passes-abspos-up-001__2-052","name":"wpt__CSS2__abspos__table-caption-passes-abspos-up-001__2","properties":[{"type":"Position","data":"RELATIVE"}],"meta":{"sourceTag":"table"}},
        {"id":"abspos__table-caption-passes-abspos-up-001__2__0-053","name":"abspos__table-caption-passes-abspos-up-001__2__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css2__abspos__table-caption-passes-abspos-up-001__2-052"},"meta":{"sourceTag":"caption"}},
        {"id":"abspos__table-caption-passes-abspos-up-001__2__0__0-054","name":"abspos__table-caption-passes-abspos-up-001__2__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":50}}],"slot":{"parent":"abspos__table-caption-passes-abspos-up-001__2__0-053"}}
    """#

    private func isRed(_ r: UInt8, _ g: UInt8, _ b: UInt8) -> Bool { r > 180 && g < 80 && b < 80 }

    @MainActor
    func testTheClipLeavesTheCaptionOut() throws {
        // The caption is 10 px of margin; the grid below it is 20 x 20 and cuts the red border.
        XCTAssertEqual(try VerticalDocRaster.box(topCaption, isRed), .zero)
        XCTAssertEqual(try VerticalDocRaster.box(topCaption, VerticalDocRaster.isBlack),
                       CGRect(x: 0, y: 10, width: 20, height: 20))
    }

    @MainActor
    func testABottomCaptionLeavesTheGridAtTheTop() throws {
        // The caption's 10 px margin stands below, not above, and the grid is
        // 20 px high: the 35 px box less its -15 px margin (NegativeTopInCell).
        XCTAssertEqual(try VerticalDocRaster.box(bottomCaption, VerticalDocRaster.isBlack),
                       CGRect(x: 0, y: 0, width: 20, height: 20))
        XCTAssertEqual(try VerticalDocRaster.box(bottomCaption, isRed), .zero)
    }

    @MainActor
    func testTheOtherNegativeMarginsOfTheFamilyLookTheSame() throws {
        // s-11-1-1b-003: no caption, `overflow: auto`, a 20 px box pulled up by
        // 15. Its cell shrinks to 5 px. Wave 58 (L7 U6): `auto` does not clip a
        // table, so all 15 px on the stage show, as in Chrome; 5 px did before.
        let scroller = topCaption
            .replacingOccurrences(of: "\"HIDDEN\"", with: "\"AUTO\"")
            .replacingOccurrences(of: "\"type\":\"BorderTopWidth\",\"data\":{\"px\":10}",
                                  with: "\"type\":\"BorderTopWidth\",\"data\":{\"px\":0}")
            .replacingOccurrences(of: "\"px\":25", with: "\"px\":20")
        XCTAssertEqual(try VerticalDocRaster.box(scroller, VerticalDocRaster.isBlack),
                       CGRect(x: 0, y: 0, width: 20, height: 15))
    }

    @MainActor
    func testATableWithOnlyACaptionHasNoSpacingBand() throws {
        // Two 100 x 50 captions cover their red parent exactly.
        XCTAssertEqual(try VerticalDocRaster.box(captionOnly, isRed), .zero)
        XCTAssertEqual(try VerticalDocRaster.box(captionOnly, VerticalDocRaster.isGreen),
                       CGRect(x: 0, y: 0, width: 100, height: 100))
    }

    @MainActor
    func testTheCaptionsAbsoluteChildResolvesAgainstTheTable() throws {
        // 50 px of caption plus the box at left: 50px.
        XCTAssertEqual(try VerticalDocRaster.box(positioned, VerticalDocRaster.isGreen),
                       CGRect(x: 0, y: 0, width: 100, height: 100))
    }

    func testATableWithoutACaptionIsLeftAlone() throws {
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(
            #"{"irVersion":2,"minReaderVersion":2,"components":[\#(topCaption)]}"#.utf8))
        let table = try XCTUnwrap(doc.components.first)
        let wrapper = try XCTUnwrap(TableCaptionWrapper.wrap(table))
        XCTAssertEqual(wrapper.id, table.id)
        let grid = try XCTUnwrap(wrapper.children?.last)
        XCTAssertNil(TableCaptionWrapper.wrap(grid))
    }
}
