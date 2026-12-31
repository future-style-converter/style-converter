//
//  InheritedInkTests.swift
//  Wave 57 lane L5 (U4) — a text leaf paints the colour it inherited. Wire:
//  css-tables/absolute-tables-008 (a `color: transparent` table, the text in a
//  `td` without a colour) and css-writing-modes/available-size-001's dark blue.
//  Compose twin: InheritedInkTest.kt; the web half is wptInk.test.tsx.
//

import XCTest
@testable import StyleConverterRuntime

final class InheritedInkTests: XCTestCase {

    /// One leaf under a parent with `color`; `tag` is the leaf's HTML tag.
    private func leaf(_ color: String, tag: String = "td") -> String {
        #"{"id":"p","name":"p","properties":[{"type":"Color","data":\#(color)}]},"#
            + #"{"id":"c","name":"c","slot":{"parent":"p"},"properties":[],"text":"X X X","meta":{"sourceTag":"\#(tag)"}}"#
    }
    private let transparent = #"{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}"#
    private let blue = #"{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}"#

    @MainActor
    func testATransparentParentLeavesNoInk() throws {
        XCTAssertEqual(try VerticalDocRaster.box(leaf(transparent), VerticalDocRaster.isBlack), .zero)
    }

    @MainActor
    func testTheInheritedColourIsPainted() throws {
        XCTAssertGreaterThan(try VerticalDocRaster.box(leaf(blue), VerticalDocRaster.isBlue).width, 20)
        XCTAssertEqual(try VerticalDocRaster.box(leaf(blue), VerticalDocRaster.isBlack), .zero)
    }

    @MainActor
    func testAnchorsInheritToo() throws {
        // Wave 62: the document writes the colour of a link (HTML §15.3.4). An `a` without one has no `href`.
        XCTAssertGreaterThan(try VerticalDocRaster.box(leaf(blue, tag: "a"), VerticalDocRaster.isBlue).width, 20)
        XCTAssertEqual(try VerticalDocRaster.box(leaf(blue, tag: "a"), VerticalDocRaster.isBlack), .zero)
    }

    func testTheRule() {
        XCTAssertFalse(InheritedInk.withheld(inheritedOnly: true, wptCapture: true, sourceTag: "td"))
        XCTAssertFalse(InheritedInk.withheld(inheritedOnly: true, wptCapture: true, sourceTag: nil))
        XCTAssertFalse(InheritedInk.withheld(inheritedOnly: true, wptCapture: true, sourceTag: "a"))
        // The fixture stage keeps its contrast colour.
        XCTAssertTrue(InheritedInk.withheld(inheritedOnly: true, wptCapture: false, sourceTag: "td"))
        // An own or absent colour is never withheld.
        XCTAssertFalse(InheritedInk.withheld(inheritedOnly: false, wptCapture: true, sourceTag: "a"))
        XCTAssertFalse(InheritedInk.withheld(inheritedOnly: false, wptCapture: false, sourceTag: nil))
        for tag in ["mark", "MARK", "button", "input", "select", "option", "textarea"] {
            XCTAssertTrue(InheritedInk.withheld(inheritedOnly: true, wptCapture: true, sourceTag: tag), tag)
        }
    }
}
