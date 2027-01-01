//
//  StickyPageJson.swift
//  Wave 63 — boxes of a page for the sticky tests, as the converter writes them.
//

import Foundation
@testable import StyleConverterRuntime

enum StickyPageJson {
    private static let colours = ["red": "1,0,0", "blue": "0,0,1", "green": "0,0.63,0", "": "0.9,0.9,0.9", "none": "0,0,0"]

    static func box(_ id: String, _ height: Int?, _ colour: String = "", text: String? = nil, _ more: String = "", tag: String? = nil, span: Int? = nil,
                    inside: [String] = []) -> String {
        let rgb = colours[colour]!.split(separator: ",")
        var all = colour == "none" ? [] : [#"{"type":"BackgroundColor","data":{"srgb":{"r":\#(rgb[0]),"g":\#(rgb[1]),"b":\#(rgb[2])}}}"#]
        if let height { all.append(#"{"type":"Height","data":{"type":"length","px":\#(height)}}"#) }
        if !more.isEmpty { all.append(more) }
        let text = text.map { #","text":"\#($0)""# } ?? ""
        let rows = span.map { #","attrs":{"rowspan":"\#($0)"}"# } ?? ""
        let meta = tag.map { #","meta":{"sourceTag":"\#($0)"\#(rows)}"# } ?? ""
        let own = #"{"id":"\#(id)","name":"\#(id)"\#(text)\#(meta),"properties":[\#(all.joined(separator: ","))]}"#
        return ([own] + Self.inside(inside, id)).joined(separator: ",")
    }

    static func position(_ side: String, _ px: Double) -> String {
        #"{"type":"Position","data":"STICKY"},{"type":"\#(side)","data":{"px":\#(px)}}"#
    }

    static func sticky(_ id: String, _ height: Int?, _ side: String, _ px: Double, inside: [String] = []) -> String {
        box(id, height, "red", position(side, px), inside: inside)
    }

    static func px(_ type: String, _ px: Int) -> String { #"{"type":"\#(type)","data":{"type":"length","px":\#(px)}}"# }
    static func border(_ side: String, _ px: Int) -> String { #"{"type":"Border\#(side)Width","data":{"px":\#(px)}}"# }
    static func word(_ type: String, _ word: String) -> String { #"{"type":"\#(type)","data":"\#(word)"}"# }
    static func z(_ level: Int) -> String { #"{"type":"ZIndex","data":{"value":\#(level)}}"# }
    static func turn(_ function: String) -> String { #"{"type":"Transform","data":{"type":"functions","list":[\#(function)]}}"# }

    static func margin(_ side: String, _ px: Int) -> String { #"{"type":"Margin\#(side)","data":{"px":\#(px)}}"# }
    static func pad(_ side: String, _ px: Int) -> String { #"{"type":"Padding\#(side)","data":{"px":\#(px)}}"# }
    /// 14px letters in lines of 22.4px.
    static let lines = #"{"type":"FontSize","data":{"px":14}},{"type":"LineHeight","data":{"multiplier":1.6,"original":{"type":"number","value":1.6}}}"#

    /// `body`: more of its style. The converter puts the blocks beside the body, and into one with a height.
    static func document(_ boxes: [String], body: String = "") throws -> StylePageDocument {
        let margins = ["Top", "Right", "Bottom", "Left"].map { margin($0, 0) }.joined(separator: ",") + (body.isEmpty ? "" : "," + body)
        let root = #"{"id":"body","name":"body","properties":[\#(margins)],"meta":{"role":"body-root"}}"#
        let all = body.contains("Height") ? [root] + inside(boxes, "body") : [root] + boxes
        return try .parse(Data(#"{"irVersion":2,"minReaderVersion":2,"components":[\#(all.joined(separator: ","))]}"#.utf8))
    }

    /// The wire is a flat list: a child names its parent.
    private static func inside(_ boxes: [String], _ parent: String) -> [String] {
        boxes.map { child in
            let end = child.range(of: #""properties""#)!
            return child.replacingCharacters(in: end, with: #""slot":{"parent":"\#(parent)"},"properties""#)
        }
    }
}
