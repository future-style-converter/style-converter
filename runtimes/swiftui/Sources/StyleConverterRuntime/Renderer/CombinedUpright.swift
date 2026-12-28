//
//  CombinedUpright.swift
//  Renderer — wave 60, round 8.
//
//  css-writing-modes-4 §9.1 `text-combine-upright: all`: a few letters of a vertical line, the day of a date, stand side by
//  side in the square of one ideograph. The square is one box of the line (VerticalBoxLine): 1em long, its letters pressed
//  together when they are wider. The ideographs around it stand upright.
//
//  Twin: core/renderer/CombinedUpright.kt on Compose.
//

import UIKit

enum CombinedUpright {

    private static let type = "TextCombineUpright"

    /// A member of a line whose text is one square.
    static func isMember(_ c: IRComponent) -> Bool {
        let text = (c.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        guard c.children?.isEmpty != false, c.pseudos == nil, (1...4).contains(text.count),
              let data = c.properties.last(where: { $0.type == type })?.data else { return false }
        return (data["type"]?.stringValue ?? ValueExtractors.extractKeyword(data))?.lowercased() == "all"
    }

    /// `c` as a box of the line; `line`: the properties of the paragraph around it.
    static func square(_ c: IRComponent, line: [IRProperty]) -> IRComponent {
        let used = StyleBuilder.build(from: InheritedText.merge(own: c.properties, inherited: InheritedText.inheritable(from: line))).text
        let em = used.fontSize ?? 16
        let text = (c.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        let font = UIFont(name: used.fontFaceName ?? "Inter", size: em) ?? UIFont.systemFont(ofSize: em)
        let width = (text as NSString).size(withAttributes: [.font: font]).width
        func length(_ type: String, _ px: CGFloat) -> IRProperty {
            IRProperty(type: type, data: .object(["type": .string("length"), "px": .double(Double(px))]))
        }
        var more = [IRProperty(type: "Display", data: .string("INLINE_BLOCK")), IRProperty(type: "WritingMode", data: .string("HORIZONTAL_TB")),
                    IRProperty(type: "WhiteSpace", data: .string("NOWRAP")), length("LineHeight", em), length("Height", em)]
        if width > em {
            let scale: IRValue = .object(["fn": .string("scale"), "x": .double(Double(em / width)), "y": .double(1)])
            more.append(IRProperty(type: "Transform", data: .object(["type": .string("functions"), "list": .array([scale])])))
        }
        let kept = c.properties.filter { $0.type != type && $0.type != "Display" }
        return c.withContent(text: text, children: nil, runs: nil).withProperties(kept + more)
    }
}
