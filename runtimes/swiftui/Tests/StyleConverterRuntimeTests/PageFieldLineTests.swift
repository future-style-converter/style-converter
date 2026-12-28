//
//  PageFieldLineTests.swift
//  Wave 60 (lane ios, round seven) — boxes that share their lines, and a link alone in a cell.
//  The numbers are Chrome's for the same row of a page.
//

import XCTest
@testable import StyleConverterRuntime

final class PageFieldLineTests: XCTestCase {

    /// `<input type="number" style="width: 50px">` stood on a line of its own, and so did the field behind it.
    @MainActor
    func testAFieldWithAWidthStaysOnTheLine() throws {
        try assertDrawn(FieldLineExcerpts.types, height: 36, (118, 118, 118), (0, 0, 234, 21))
    }

    private func in15pxGeorgia(_ box: IRComponent, _ more: [IRProperty] = []) -> IRComponent {
        box.withProperties([
            IRProperty(type: "FontSize", data: .object(["px": .double(15)])),
            IRProperty(type: "LineHeight", data: .object(["multiplier": .double(1.6)])),
            IRProperty(type: "FontFamily", data: .array([.string("Georgia"), .string("serif")])),
        ] + more + box.properties)
    }

    /// The line's own letters reach higher than a small tag: 30px a line, and not the tag's 28.
    @MainActor
    func testLinesOfTagsCountTheLettersOfTheirBlock() throws {
        let drawing = try PageDrawing.of(in15pxGeorgia(PageExcerpts.root(FieldLineExcerpts.tags)), width: 292, height: 70)
        let ground = try XCTUnwrap(drawing.bounds((241, 235, 224), near: 6))
        XCTAssertEqual(ground.minY, 2, accuracy: 1)
        XCTAssertEqual(ground.maxY, 54, accuracy: 1)
    }

    /// `transparent` is what a loaded page says of every box; it is no ground, and `text-align` holds for the link.
    @MainActor
    func testALinkAloneInACellIsCentred() throws {
        let center = [IRProperty(type: "TextAlign", data: .string("CENTER"))]
        let drawing = try PageDrawing.of(in15pxGeorgia(PageExcerpts.root(FieldLineExcerpts.day), center), width: 41, height: 23)
        let link = try XCTUnwrap(drawing.bounds((178, 58, 72), near: 60))
        XCTAssertEqual(link.midX, 20.5, accuracy: 1.5)
    }
}
