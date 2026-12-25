//
//  VerticalRtlFlowTests.swift
//  Wave 56 — rtl lines and lists in vertical boxes, on the wire of
//  css-counter-styles/counter-style-at-rule/disclosure-styles.
//

import XCTest
@testable import StyleConverterRuntime

final class VerticalRtlFlowTests: XCTestCase {

    override func setUp() { VerticalDocRaster.inter(true) }
    override func tearDown() { VerticalDocRaster.inter(false); super.tearDown() }

    // MARK: - rtl in a vertical box

    /// One vertical box of disclosure-styles around `children`; the items are
    /// coloured here so the raster can tell them apart.
    private func box(_ mode: String, _ children: String) -> String {
        #"""
        {"id":"d","name":"d","properties":[{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}},{"type":"WritingMode","data":"\#(mode)"},{"type":"Height","data":{"type":"length","original":{"v":10,"u":"EM"}}}],"meta":{"role":"ws-after"}},
        \#(children)
        """#
    }
    private let green = #"{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}"#
    private let blue = #"{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}"#

    @MainActor
    func testRtlLineEndsAtTheBottomAndReadsDown() throws {
        // The last `<p dir=rtl>` of the box, 160 px high, after its list.
        let p = { (dir: String) in self.box("VERTICAL_LR", #"""
            {"id":"u","name":"u","properties":[{"type":"ListStylePosition","data":"INSIDE"}],"slot":{"parent":"d"},"meta":{"sourceTag":"ul","role":"ws-after"}},
            {"id":"a","name":"a","properties":[{"type":"ListStyleType","data":"disclosure-closed2"}],"slot":{"parent":"u"},"text":"closed ltr","meta":{"sourceTag":"li"}},
            {"id":"p","name":"p","properties":[{"type":"Direction","data":"\#(dir)"},\#(self.green)],"slot":{"parent":"d"},"text":"closed rtl","meta":{"sourceTag":"p"}}
            """#) }
        let rtl = try VerticalDocRaster.box(p("RTL"), VerticalDocRaster.isGreen)
        let ltr = try VerticalDocRaster.box(p("LTR"), VerticalDocRaster.isGreen)
        XCTAssertLessThan(ltr.minY, 6)
        // Turned the other way round it stood on its head at the top.
        XCTAssertEqual(rtl.maxY, 160, accuracy: 6)
        XCTAssertGreaterThan(rtl.minY, 70)
        // Same quarter turn: ascenders lean to the same side of the line.
        XCTAssertEqual(rtl.minX, ltr.minX, accuracy: 1)
        XCTAssertEqual(rtl.maxX, ltr.maxX, accuracy: 1)
    }

    @MainActor
    func testListItemsStandSideBySideInBlockOrder() throws {
        func list(_ mode: String, _ dir: String) -> String {
            box(mode, #"""
            {"id":"u","name":"u","properties":[{"type":"PaddingLeft","data":{"px":0}},{"type":"ListStylePosition","data":"INSIDE"},{"type":"Direction","data":"\#(dir)"}],"slot":{"parent":"d"},"meta":{"sourceTag":"ul","role":"ws-after"}},
            {"id":"a","name":"a","properties":[{"type":"ListStyleType","data":"disclosure-closed2"},\#(green)],"slot":{"parent":"u"},"text":"closed","meta":{"sourceTag":"li"}},
            {"id":"b","name":"b","properties":[{"type":"ListStyleType","data":"disclosure-open2"},\#(blue)],"slot":{"parent":"u"},"text":"open","meta":{"sourceTag":"li"}}
            """#)
        }
        for dir in ["LTR", "RTL"] {
            for mode in ["VERTICAL_LR", "VERTICAL_RL"] {
                let closed = try VerticalDocRaster.box(list(mode, dir), VerticalDocRaster.isGreen)
                let open = try VerticalDocRaster.box(list(mode, dir), VerticalDocRaster.isBlue)
                XCTAssertGreaterThan(closed.width, 0)
                // Both inside the 160-px box; "open" used to start below it.
                XCTAssertLessThanOrEqual(max(closed.maxY, open.maxY), 162, "\(mode) \(dir)")
                // The writing mode alone sets the order (§6.4), not `direction`.
                if mode == "VERTICAL_LR" { XCTAssertLessThan(closed.maxX, open.minX, dir) }
                else { XCTAssertGreaterThan(closed.minX, open.maxX, dir) }
            }
        }
    }

    // MARK: - Which children are one inline line

    func testListItemsAreBlocksAndBareTextIsNot() throws {
        func child(_ tag: String, _ properties: String = "") throws -> IRComponent {
            try JSONDecoder().decode(IRComponent.self, from: Data(
                #"{"id":"c","name":"c","properties":[\#(properties)],"text":"x","meta":{"sourceTag":"\#(tag)"}}"#.utf8))
        }
        XCTAssertFalse(VerticalInlineLeaf.isInline(try child("li")))
        // select-appearance-none-vertical-lr/-rl: must keep their one line.
        XCTAssertTrue(VerticalInlineLeaf.isInline(try child("option")))
        XCTAssertFalse(VerticalInlineLeaf.isInline(try child("p", #"{"type":"Display","data":"BLOCK"}"#)))
    }
}
