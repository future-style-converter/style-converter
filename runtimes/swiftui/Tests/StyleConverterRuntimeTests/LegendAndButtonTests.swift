//
//  LegendAndButtonTests.swift
//  Wave 60 (lane ios, sixth round) — legends that are not at the left, one-word buttons in a sentence,
//  headings on a line, cell lines in the colour of the text, a picture in a low box.
//  The numbers are Chrome's for the same row of the page.
//

import UIKit
import XCTest
@testable import StyleConverterRuntime

final class LegendAndButtonTests: XCTestCase {

    override func tearDown() {
        DocumentImageRegistry.shared.clear()
        super.tearDown()
    }

    /// `legend { margin: 0 auto }` and a legend that inherits `text-align: center`: both stood at the left.
    /// The padding of the browser's sheet is in em of the text, 13px here.
    @MainActor
    func testALegendGoesWhereItsMarginsAndItsAlignmentSay() throws {
        try assertDrawn(LegendExcerpts.autoMargins, height: 72, (255, 204, 153), (157, 0, 185, 16))
        try assertDrawn(LegendExcerpts.inherited, height: 72, (0, 102, 204), (0, 8, 342, 46))
        let title = try PageDrawing.of(LegendExcerpts.inherited, width: 342, height: 72)
        XCTAssertGreaterThan(try XCTUnwrap(title.ink(in: CGRect(x: 0, y: 0, width: 342, height: 16))).minX, 150)
    }

    /// A button of one word was drawn over the lines around it: they stood 16px apart, not 24.
    @MainActor
    func testAButtonMakesItsLineHigher() throws {
        try assertDrawn(LegendExcerpts.button, height: 108, (0, 102, 204), (97, 16, 158, 48))
    }

    /// `h3 { display: inline }` was plain text of the line's size.
    func testAHeadingOnALineIsBold() {
        let own = PhraseMember.declared("h3", own: [], host: [])
        XCTAssertEqual(FontWeightExtractor.extract(from: own.filter { $0.type == "FontWeight" })?.numeric, 700)
        XCTAssertTrue(own.contains { $0.type == "FontSize" })
        // One without `display: inline` is a block: the tag alone puts nothing on a line.
        XCTAssertFalse(InlineSpanRing.styledMemberTags.contains("h3"))
    }

    /// `td { border: 1px solid }` takes the colour that the table gives the text; it was black.
    @MainActor
    func testACellLineHasTheColourOfTheText() throws {
        try assertDrawn(LegendExcerpts.cells, height: 36, (204, 0, 0), (2, 2, 54, 22), within: 3)
    }

    /// A figure in a box of 107px: the picture was fitted into the height the caption left, and came out narrow.
    @MainActor
    func testAPictureKeepsItsWidthInALowBox() throws {
        try withGreenPicture {
            try assertDrawn(LegendExcerpts.figure, height: 108, (0, 255, 0), (0, 0, 140, 79))
        }
    }

    /// `img { width: 100% }` counts from its cell (css-grid-1 §9); it was as wide as the grid, 342px.
    @MainActor
    func testAPictureIsAsWideAsItsCell() throws {
        try withGreenPicture {
            try assertDrawn(LegendExcerpts.gallery, height: 144, (0, 255, 0), (0, 0, 342, 126))
        }
    }

    /// `img { display: block }` in a text stands on a line of its own; the words after it stood beside it.
    @MainActor
    func testABlockPictureEndsTheLine() throws {
        try withGreenPicture {
            let drawing = try PageDrawing.of(LegendExcerpts.between, width: 342, height: 108)
            XCTAssertEqual(try XCTUnwrap(drawing.bounds((0, 255, 0))).minY, 16, accuracy: 1)
            XCTAssertNil(drawing.ink(in: CGRect(x: 101, y: 0, width: 241, height: 108)))
            XCTAssertNotNil(drawing.ink(in: CGRect(x: 0, y: 73, width: 100, height: 16)))
        }
    }

    /// The support picture of the pages, 160 by 90, in one colour.
    @MainActor
    private func withGreenPicture(_ draw: () throws -> Void) throws {
        let folder = FileManager.default.temporaryDirectory.appendingPathComponent("legend-\(UUID().uuidString)")
        let file = folder.appendingPathComponent("css/ordinary-pages/support/landscape.png")
        try FileManager.default.createDirectory(at: file.deletingLastPathComponent(), withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: folder) }
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let picture = UIGraphicsImageRenderer(size: CGSize(width: 160, height: 90), format: format).pngData {
            UIColor(red: 0, green: 1, blue: 0, alpha: 1).setFill()
            $0.fill(CGRect(x: 0, y: 0, width: 160, height: 90))
        }
        try picture.write(to: file)
        DocumentImageRegistry.shared.configure(baseDirectory: folder)
        try draw()
    }
}
