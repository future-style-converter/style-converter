//
//  VerticalStartCornerTableTests.swift
//  Wave 57 lane L5 (U5) — css-writing-modes/abs-pos-border-offset-001 (36
//  boxes) and -002 (its first 24): a bordered relative box, inside it one
//  sized orange box with its own writing mode, inside that one absolute pink
//  box without insets. The table holds where Chrome paints orange and pink,
//  measured in the two reference pictures from the border box's corner.
//  Compose twin: VerticalStartCornerTableTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class VerticalStartCornerTableTests: XCTestCase {

    /// "<container><child> <orange x,y> <pink x,y>"; `-` marks direction: rtl.
    private let chrome = """
        htb+htb+ 4,1 4,1; htb+htb- 4,1 19,1; htb+vlr+ 4,1 4,1; htb+vlr- 4,1 4,16
        htb+vrl+ 4,1 19,1; htb+vrl- 4,1 19,16; htb-htb+ 14,1 14,1; htb-htb- 14,1 29,1
        htb-vlr+ 19,1 19,1; htb-vlr- 19,1 19,16; htb-vrl+ 19,1 34,1; htb-vrl- 19,1 34,16
        vlr+htb+ 4,1 4,1; vlr+htb- 4,1 19,1; vlr+vlr+ 4,1 4,1; vlr+vlr- 4,1 4,16
        vlr+vrl+ 4,1 19,1; vlr+vrl- 4,1 19,16; vlr-htb+ 4,16 4,16; vlr-htb- 4,16 19,16
        vlr-vlr+ 4,11 4,11; vlr-vlr- 4,11 4,26; vlr-vrl+ 4,11 19,11; vlr-vrl- 4,11 19,26
        vrl+htb+ 9,1 9,1; vrl+htb- 9,1 24,1; vrl+vlr+ 14,1 14,1; vrl+vlr- 14,1 14,16
        vrl+vrl+ 14,1 29,1; vrl+vrl- 14,1 29,16; vrl-htb+ 9,16 9,16; vrl-htb- 9,16 24,16
        vrl-vlr+ 14,11 14,11; vrl-vlr- 14,11 14,26; vrl-vrl+ 14,11 29,11; vrl-vrl- 14,11 29,26
        htb+slr+ 4,1 4,16; htb+slr- 4,1 4,1; htb+srl+ 4,1 19,1; htb+srl- 4,1 19,16
        htb-slr+ 19,1 19,16; htb-slr- 19,1 19,1; htb-srl+ 19,1 34,1; htb-srl- 19,1 34,16
        vlr+slr+ 4,1 4,16; vlr+slr- 4,1 4,1; vlr+srl+ 4,1 19,1; vlr+srl- 4,1 19,16
        vlr-slr+ 4,11 4,26; vlr-slr- 4,11 4,11; vlr-srl+ 4,11 19,11; vlr-srl- 4,11 19,26
        vrl+slr+ 14,1 14,16; vrl+slr- 14,1 14,1; vrl+srl+ 14,1 29,1; vrl+srl- 14,1 29,16
        vrl-slr+ 14,11 14,26; vrl-slr- 14,11 14,11; vrl-srl+ 14,11 29,11; vrl-srl- 14,11 29,26
        """

    private let modes = ["htb": "HORIZONTAL_TB", "vlr": "VERTICAL_LR", "vrl": "VERTICAL_RL",
                         "slr": "SIDEWAYS_LR", "srl": "SIDEWAYS_RL"]

    /// Mode and direction of one box, as the per-test IR spells them.
    private func flow(_ key: Substring) throws -> String {
        let mode = try XCTUnwrap(modes[String(key.prefix(3))])
        let direction = key.hasSuffix("-") ? "RTL" : "LTR"
        return #"{"type":"WritingMode","data":"\#(mode)"},{"type":"Direction","data":"\#(direction)"}"#
    }

    private func size(_ inline: Int, _ block: Int) -> String {
        #"{"type":"InlineSize","data":{"px":\#(inline)}},{"type":"BlockSize","data":{"px":\#(block)}},"#
    }

    private func paint(_ r: Double, _ g: Double, _ b: Double) -> String {
        #"{"type":"BackgroundColor","data":{"srgb":{"r":\#(r),"g":\#(g),"b":\#(b)}}}"#
    }

    /// The 1 / 2 / 3 / 4 px gray border of the test's `.cb`.
    private var border: String {
        let gray = #"{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}"#
        let sides = [("Top", 1), ("Right", 2), ("Bottom", 3), ("Left", 4)]
        return sides.map { side, width in
            #"{"type":"Border\#(side)Style","data":"SOLID"},{"type":"Border\#(side)Color","data":\#(gray)},{"type":"Border\#(side)Width","data":{"px":\#(width)}}"#
        }.joined(separator: ",")
    }

    /// One `.cb` with its `.parent` and `.abspos`.
    private func document(_ keys: Substring) throws -> String {
        let host = try size(45, 40) + #"{"type":"Position","data":"RELATIVE"},"# + flow(keys.prefix(4))
        let orange = try size(35, 30) + paint(1, 0.6470588235294118, 0) + "," + flow(keys.dropFirst(4))
        let pink = size(20, 15) + #"{"type":"Position","data":"ABSOLUTE"},"# + paint(1, 0.7529411764705882, 0.796078431372549)
        return #"""
        {"id":"h","name":"h","properties":[\#(border),\#(host)]},
        {"id":"o","name":"o","properties":[\#(orange)],"slot":{"parent":"h"}},
        {"id":"p","name":"p","properties":[\#(pink)],"slot":{"parent":"o"}}
        """#
    }

    @MainActor
    func testEveryBoxStandsWhereChromePaintsIt() throws {
        let rows = chrome.split(whereSeparator: { ";\n".contains($0) })
            .map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
        XCTAssertEqual(rows.count, 60)
        for row in rows {
            let part = row.split(separator: " ")
            let doc = try document(part[0])
            // Orange and pink together are the orange box; both have r = 255.
            let orange = try VerticalDocRaster.box(doc) { r, g, b in r > 240 && g < 200 && b < 215 }
            let pink = try VerticalDocRaster.box(doc) { r, g, b in r > 240 && g < 200 && b > 190 && b < 215 }
            XCTAssertEqual("\(Int(orange.minX)),\(Int(orange.minY))", String(part[1]), "orange in \(row)")
            XCTAssertEqual("\(Int(pink.minX)),\(Int(pink.minY))", String(part[2]), "pink in \(row)")
        }
    }

    func testAnEmptySizedBoxGivesItsCorner() throws {
        let box = try verticalWire(size(35, 30) + flow("vrl+"))
        let corner = VerticalFlowStart.Corner(right: true, bottom: false)
        XCTAssertEqual(VerticalFlowStart.staticCorner(box, inFlowChildren: 0, hasText: false), corner)
        // In-flow content or text moves the static position off the corner.
        XCTAssertNil(VerticalFlowStart.staticCorner(box, inFlowChildren: 1, hasText: false))
        XCTAssertNil(VerticalFlowStart.staticCorner(box, inFlowChildren: 0, hasText: true))
        // One axis open, a positioned container, a flex container: other lanes.
        XCTAssertNil(VerticalFlowStart.staticCorner(box.filter { $0.type != "BlockSize" }, inFlowChildren: 0, hasText: false))
        for other in [#"{"type":"Position","data":"ABSOLUTE"}"#, #"{"type":"Display","data":"FLEX"}"#] {
            XCTAssertNil(VerticalFlowStart.staticCorner(box + (try verticalWire(other)), inFlowChildren: 0, hasText: false))
        }
    }
}
