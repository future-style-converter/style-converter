//
//  VerticalWrapLimitTests.swift
//  Wave 57 lane L5 (U6) — vertical lines wrap at the parent's `max-height`.
//  Wire: css-writing-modes/available-size-011, the `main` and its word.
//

import XCTest
@testable import StyleConverterRuntime

final class VerticalWrapLimitTests: XCTestCase {

    override func setUp() { VerticalDocRaster.inter(true) }
    override func tearDown() { VerticalDocRaster.inter(false); super.tearDown() }

    /// The word of available-size-011 in a parent with `size` declarations.
    private func word(_ size: String) -> String {
        #"{"id":"m","name":"m","properties":[\#(size),{"type":"LineHeight","data":{"original":{"type":"length","original":{"v":1,"u":"EM"}}}}]},"#
            + #"{"id":"w","name":"w","slot":{"parent":"m"},"properties":[{"type":"WritingMode","data":"VERTICAL_RL"}],"text":"Ｓ Ｓ Ａ Ｐ"}"#
    }
    private let oneEm = #"{"type":"MaxHeight","data":{"type":"length","original":{"v":1,"u":"EM"}}}"#

    @MainActor
    func testTheWordStandsInFourColumns() throws {
        // Reads "PASS" across the page: 4 glyphs wide, one line high. It was
        // one column, about 100 px high.
        let box = try VerticalDocRaster.box(word(oneEm), VerticalDocRaster.isBlack)
        XCTAssertLessThan(box.height, 20)
        XCTAssertGreaterThan(box.width, 45)
    }

    @MainActor
    func testWithoutALimitItIsOneColumn() throws {
        let box = try VerticalDocRaster.box(word(#"{"type":"OverflowX","data":"VISIBLE"}"#), VerticalDocRaster.isBlack)
        XCTAssertGreaterThan(box.height, 45)
        XCTAssertLessThan(box.width, 20)
    }

    /// The limit wins over the containing block's height, so a place that writes
    /// only the height hands its children a limit from further out.
    func testTheLimitIsWrittenWhereverTheHeightIs() throws {
        let sources = URL(fileURLWithPath: #filePath).deletingLastPathComponent().deletingLastPathComponent()
            .deletingLastPathComponent().appendingPathComponent("Sources/StyleConverterRuntime")
        for file in ["Renderer/ComponentRenderer.swift", "Renderer/FixedHoist.swift"] {
            let text = try String(contentsOf: sources.appendingPathComponent(file), encoding: .utf8)
            let writes = { (key: String) in text.components(separatedBy: ".environment(\\.\(key),").count - 1 }
            XCTAssertGreaterThan(writes("containingBlockHeight"), 0, file)
            XCTAssertEqual(writes("containingBlockHeight"), writes("verticalWrapLimit"), file)
        }
    }

    func testTheLimit() throws {
        func limit(_ wire: String) throws -> CGFloat? {
            VerticalWrapLimit.of(StyleBuilder.build(from: try verticalWire(wire)))
        }
        func px(_ type: String, _ v: Int) -> String { #"{"type":"\#(type)","data":{"type":"length","px":\#(v)}}"# }
        XCTAssertNil(try limit(px("Width", 50)))
        XCTAssertNil(try limit(px("MinHeight", 50)))
        XCTAssertEqual(try limit(px("MaxHeight", 80)), 80)
        XCTAssertEqual(try limit(px("Height", 100) + "," + px("MaxHeight", 80)), 80)
        // available-size-012 and -013: `min-height` is the floor of both.
        XCTAssertEqual(try limit(px("MaxHeight", 40) + "," + px("MinHeight", 80)), 80)
        XCTAssertEqual(try limit(px("Height", 40) + "," + px("MinHeight", 80)), 80)
    }
}
