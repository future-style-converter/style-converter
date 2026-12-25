//
//  ListMarkerStringTests.swift
//  StyleConverterRuntimeTests — wave 56, lane L4 (U4): `<string>` list markers
//  (ListMarkerString + the config fold, the marker table and the gap). TWIN of
//  Compose's ListMarkerStringTest.kt: same cases.
//
//  The payloads are the converted css-pseudo/first-letter-skip-marker and
//  first-line-and-marker documents' own values.
//

import XCTest
@testable import StyleConverterRuntime

final class ListMarkerStringTests: XCTestCase {

    /// One `list-style-type` declaration as the converter writes it.
    private func type(_ value: String) -> [IRProperty] {
        [IRProperty(type: "ListStyleType", data: .string(value))]
    }

    /// The marker an item paints at `index` under `tag`.
    private func marker(_ tag: String, _ own: [IRProperty], index: Int = 0,
                        parent: [IRProperty] = []) -> String? {
        ListMarkerResolver.resolve(parentTag: tag, parentProperties: parent, childProperties: own)
            .map { ListMarkerText.marker(index: index, config: $0) }
    }

    func testAStringMarkerPaintsItsOwnTextOnEveryItem() {
        // first-letter-skip-marker: '::marker ' under both containers, any ordinal.
        XCTAssertEqual(marker("ol", type("\"::marker \"")), "::marker\u{00A0}")
        XCTAssertEqual(marker("ul", type("\"::marker \""), index: 1), "::marker\u{00A0}")
        // first-line-and-marker: the string names a number, not a counter.
        XCTAssertEqual(marker("ol", type("\"2. \""), index: 0), "2.\u{00A0}")
    }

    func testAQuotedStyleNameIsAStringAndTheBareOneIsTheStyle() {
        XCTAssertEqual(marker("ul", type("\"disc\"")), "disc")
        XCTAssertEqual(marker("ul", type("disc")), "\u{2022}")
        // The empty string generates no marker content, so no gap is reserved.
        XCTAssertEqual(marker("ul", type("\"\"")), "")
    }

    func testAnItemKeywordClearsAStringInheritedFromTheContainer() {
        XCTAssertEqual(marker("ol", [], parent: type("\"X\"")), "X")
        XCTAssertEqual(marker("ol", type("decimal"), index: 2, parent: type("\"X\"")), "3.")
        // The shorthand resets the type as well.
        XCTAssertEqual(marker("ol", [IRProperty(type: "ListStyle", data: .string("square"))],
                              parent: type("\"X\"")), "\u{25A0}")
    }

    func testTheConvertersThreeEscapesAreUndone() {
        XCTAssertEqual(ListMarkerString.decode("\"a\\\"b\""), "a\"b")
        XCTAssertEqual(ListMarkerString.decode("\"a\\\\A b\""), "a\\A b")
        XCTAssertEqual(ListMarkerString.decode("\"a\\A b\""), "a\nb")
        // Not a string token: read as a keyword by the caller.
        for raw in [nil, "", "\"", "disc", "'x'", "\"x"] as [String?] {
            XCTAssertNil(ListMarkerString.decode(raw), raw ?? "nil")
        }
    }

    func testAStringMarkerHasNoSuffixGap() {
        XCTAssertEqual(ListMarkerSuffixGap.points(forMarker: "2.\u{00A0}", isString: true), 0)
        // The same characters as a counter keep the stand-in.
        XCTAssertEqual(ListMarkerSuffixGap.points(forMarker: "2."), 4)
    }

    func testASelfMarkingItemUsesTheStringToo() {
        // first-letter-exclude-inline-child-marker: `span { display: inline list-item }`.
        let span = [IRProperty(type: "Display", data: .string("LIST_ITEM")),
                    IRProperty(type: "ListStylePosition", data: .string("INSIDE"))] + type("\"marker \"")
        XCTAssertEqual(ListItemMarkerGate.ownMarkerText(span), "marker\u{00A0}")
    }
}
