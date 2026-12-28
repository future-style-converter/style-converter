//
//  FieldsetBoxTests.swift
//  Wave 57 (lane L12, U2) — a fieldset is a frame with its legend cut into the
//  top border (HTML §15.3.13). The pages in FieldsetIR.swift are corpus data;
//  the expected numbers are Chrome's boxes in their reference pictures. The
//  Compose twin FieldsetBoxTest.kt pins the same strings; the raster tests
//  below are iOS only (Compose has no picture test on the JVM).
//
//  SEEN FAILING without the fix: with `resolve` returning nil for a fieldset,
//  the tests that read the rewritten boxes and the pictures fail.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class FieldsetBoxTests: XCTestCase {

    /// The composed roots of a page.
    private func roots(_ json: String) throws -> [IRComponent] {
        try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components
    }

    /// The first fieldset of a page, in document order.
    private func fieldset(_ json: String) throws -> IRComponent {
        func find(_ list: [IRComponent]) -> IRComponent? {
            for c in list {
                if c.meta?.sourceTag == "fieldset" { return c }
                if let hit = find(c.children ?? []) { return hit }
            }
            return nil
        }
        return try XCTUnwrap(find(roots(json)))
    }

    /// The rewrite as the renderer calls it.
    private func resolve(_ c: IRComponent) -> IRComponent? {
        FieldsetBox.resolve(ContentsUnboxing.resolve(c), hasBox: !ContentsUnboxing.isDisplayContents(c.properties))
    }

    /// Four significant digits, or "auto".
    private func num(_ v: Double?) -> String {
        guard let v else { return "auto" }
        return "\(Double(String(format: "%.4g", v)) ?? v)"
    }

    /// box | frame | legend | content, in numbers.
    private func outline(_ json: String) throws -> String {
        let box = try XCTUnwrap(resolve(fieldset(json)), "not drawn as a fieldset")
        let frame = try XCTUnwrap(box.children?.first)
        XCTAssertEqual(frame.meta?.role, FieldsetBox.frameRole)
        let m = FieldsetFrameMetrics(frame.properties)
        let legend = try XCTUnwrap(frame.children?.first)
        let content = try XCTUnwrap(frame.children?.last)
        let pads = FieldsetValues.sides.map { num(FieldsetValues.padding(content.properties, $0)) }.joined(separator: " ")
        let width = num(FieldsetValues.px(box.properties, "Width"))
        let height = num(FieldsetValues.px(box.properties, "Height"))
        let wide = num(FieldsetValues.staticWidth(legend))
        let bands = "\(num(m.top)) \(num(m.right)) \(num(m.bottom)) \(num(m.left))"
        let label = "legend at \(num(m.left + m.padLeft)) wide \(wide) '\(legend.text ?? "")'"
        return "box \(width)x\(height) | frame \(bands) | \(label) | content \(pads) kids \(content.children?.count ?? 0)"
    }

    func testAContainedFieldsetIsAsWideAsItsOwnBands() throws {
        XCTAssertEqual(try outline(FieldsetIR.containFieldset),
            "box 64.0xauto | frame 20.0 20.0 20.0 20.0 | legend at 32.0 wide 204.0 '' | content 5.6 12.0 10.0 12.0 kids 1")
    }

    func testOnlyAFrameWithALegendAndAContentIsDrawnAsOne() throws {
        let frame = try XCTUnwrap(resolve(fieldset(FieldsetIR.containFieldset))?.children?.first)
        XCTAssertTrue(FieldsetBox.isFrame(frame))
        // The word alone, as a document could carry it: FieldsetFrame would crash on it.
        let kids = try XCTUnwrap(frame.children)
        for list in [nil, [], [kids[0]], kids + kids] as [[IRComponent]?] {
            XCTAssertFalse(FieldsetBox.isFrame(frame.withChildren(list)), "\(list?.count ?? -1)")
        }
        // Any other role is not looked at any further.
        XCTAssertFalse(FieldsetBox.isFrame(kids[0]))
    }

    func testAContainedLegendDoesNotWidenTheFieldset() throws {
        XCTAssertEqual(try outline(FieldsetIR.containLegend),
            "box 128.0xauto | frame 2.0 2.0 2.0 2.0 | legend at 14.0 wide 100.0 '' | content 5.6 12.0 10.0 12.0 kids 1")
    }

    func testTheLegendIsFoundBehindADisplayContentsWrapper() throws {
        XCTAssertEqual(try outline(FieldsetIR.nestedLegend),
            "box autoxauto | frame 2.0 2.0 2.0 2.0 | legend at 14.0 wide auto 'legend' | content 5.6 12.0 10.0 12.0 kids 1")
        // Auto width: the frame subtracts the side margins, the box around it has none.
        let box = try XCTUnwrap(resolve(try fieldset(FieldsetIR.nestedLegend)))
        let m = FieldsetFrameMetrics(try XCTUnwrap(box.children?.first).properties)
        XCTAssertEqual([m.marginLeft, m.marginRight], [2, 2])
        XCTAssertNil(FieldsetValues.px(box.properties, "MarginLeft"))
    }

    func testAMeasuredPageKeepsItsOuterSize() throws {
        XCTAssertEqual(try outline(FieldsetIR.anchored),
            "box 244.0x45.6 | frame 10.0 10.0 10.0 10.0 | legend at 22.0 wide 60.77 'Legend' | content 5.6 12.0 10.0 12.0 kids 1")  // the absolute ::before (PseudoChild, wave 60)
    }

    func testAPageWithoutAFieldsetBoxIsLeftAlone() throws {
        XCTAssertNil(resolve(try fieldset(FieldsetIR.noBox)), "display: contents generates no frame")
    }

    /// display-contents-fieldset-002: `legend { display: contents }` with an ::after.
    func testALegendWithoutABoxIsNoRenderedLegend() throws {
        let drawn = try XCTUnwrap(resolve(try fieldset(FieldsetIR.contentsLegend)))
        XCTAssertEqual(drawn.children?.first?.meta?.sourceTag, "legend")
    }

    /// position-absolute-fieldset passes today: its green square must keep its size.
    func testAStretchedFieldsetWithoutALegendGainsNoPadding() throws {
        let c = try fieldset(FieldsetIR.stretched)
        let drawn = try XCTUnwrap(resolve(c))
        XCTAssertEqual(c.properties.map(\.type), drawn.properties.map(\.type))
        XCTAssertEqual(c.children?.count, drawn.children?.count)
    }

    func testTheBorderRunsThroughTheMiddleOfTheLegend() {
        // border 2 and legend 100: Chrome's line is 49px below the legend's top.
        let thin = FieldsetFrameMetrics([FieldsetValues.length("BorderTopWidth", 2), IRProperty(type: "BorderTopStyle", data: .string("GROOVE"))])
        XCTAssertEqual([thin.rowHeight(100), thin.borderTop(100), thin.legendTop(100)], [100, 49, 0])
        // border 20 and legend 2: the legend moves instead.
        let thick = FieldsetFrameMetrics([FieldsetValues.length("BorderTopWidth", 20), IRProperty(type: "BorderTopStyle", data: .string("SOLID"))])
        XCTAssertEqual([thick.rowHeight(2), thick.borderTop(2), thick.legendTop(2)], [20, 0, 9])
    }

    /// One page's fieldset drawn at the canvas's content origin.
    @MainActor
    private func raster(_ json: String) throws -> (px: [UInt8], w: Int, h: Int) {
        let root = try XCTUnwrap(try roots(json).last)
        let view = ComponentHost(component: root)
            .frame(width: 358, height: 260, alignment: .topLeading)
            .background(Color.white)
            .environment(\.wptCaptureMode, true)
            .environment(\.wptBlockFlowFillWidth, 358)
        let img = try CaptureCanvasMirror.raster(view)
        return (img.px, img.w, img.h)
    }

    /// The red, green and blue of one pixel.
    private func at(_ img: (px: [UInt8], w: Int, h: Int), _ x: Int, _ y: Int) -> [Int] {
        let i = (y * img.w + x) * 4
        return [Int(img.px[i]), Int(img.px[i + 1]), Int(img.px[i + 2])]
    }

    /// contain-inline-size-fieldset, reference picture minus the page offset
    /// (16, 168): black bands, a gap from x 34 on, the blue line inside it.
    @MainActor
    func testTheTopBorderStopsAtTheLegend() throws {
        let img = try raster(FieldsetIR.containFieldset)
        XCTAssertEqual(at(img, 5, 5), [0, 0, 0], "left end of the top border")
        XCTAssertEqual(at(img, 60, 5), [255, 255, 255], "no border behind the legend")
        XCTAssertEqual(at(img, 200, 10), [0, 0, 255], "the legend overflows the narrow fieldset")
        XCTAssertEqual(at(img, 5, 100), [0, 0, 0], "left border")
        XCTAssertEqual(at(img, 100, 100), [255, 105, 180], "content over the right border")
        XCTAssertEqual(at(img, 60, 150), [0, 0, 0], "bottom border")
        XCTAssertEqual(at(img, 100, 150), [255, 255, 255], "nothing right of the 64px box")
    }

    /// A sign-up form: `border: 1px solid #cbd5e1; border-radius: 8px`. The line stops at the legend and the corner is cut.
    @MainActor
    func testARoundFrameStopsAtItsLegendToo() throws {
        let img = try raster(PageControlExcerpts.choices)
        let line = [203, 213, 225], ground = [255, 255, 255]
        // The line runs through the middle of the legend's first line.
        let top = try XCTUnwrap((0..<30).first { at(img, 300, $0) == line })
        XCTAssertGreaterThan(top, 5)
        XCTAssertEqual(at(img, 12, top), line, "left of the legend")
        XCTAssertEqual(at(img, 17, top), ground, "behind the legend's padding")
        XCTAssertEqual(at(img, 0, top), ground, "the corner is round")
        XCTAssertEqual(at(img, 0, top + 40), line, "left border")
    }

    /// display-contents-fieldset-nested-legend: the frame spans x 18…371 of the
    /// page, so 2…355 here.
    @MainActor
    func testAnAutoWidthFrameStopsBeforeItsMargins() throws {
        let img = try raster(FieldsetIR.nestedLegend)
        XCTAssertEqual(at(img, 1, 30), [255, 255, 255])
        XCTAssertNotEqual(at(img, 2, 30), [255, 255, 255], "left border")
        XCTAssertEqual(at(img, 353, 30), [255, 255, 255])
        XCTAssertNotEqual(at(img, 354, 30), [255, 255, 255], "right border")
        XCTAssertEqual(at(img, 356, 30), [255, 255, 255])
    }

    /// contain-inline-size-legend: a blue square on the border, a yellow one
    /// below, and no red (the legend's own background).
    @MainActor
    func testTheLegendIsASquareAboveTheContent() throws {
        let img = try raster(FieldsetIR.containLegend)
        XCTAssertEqual(at(img, 20, 50), [0, 0, 255])
        XCTAssertEqual(at(img, 110, 50), [0, 0, 255])
        XCTAssertEqual(at(img, 120, 20), [255, 255, 255], "the frame starts halfway down the legend")
        XCTAssertEqual(at(img, 20, 150), [255, 255, 0])
        XCTAssertEqual(at(img, 110, 150), [255, 255, 0])
        XCTAssertEqual(at(img, 122, 150), [255, 255, 255], "right padding")
        XCTAssertNotEqual(at(img, 128, 150), [255, 255, 255], "right border")
    }
}
