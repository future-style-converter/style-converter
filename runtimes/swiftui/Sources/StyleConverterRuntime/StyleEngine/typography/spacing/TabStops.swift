//
//  TabStops.swift
//  StyleEngine/typography/spacing — wave 60 (highlighted code).
//
//  css-text-3 §4.1.2 and §4.2: where white space is kept, a tab moves the next glyph to
//  the next multiple of `tab-size` (a number counts advances of the space), counted from
//  the start of the line; a stop nearer than half a digit is skipped. TextKit has tab
//  stops of its own, 28pt apart. Here a tab becomes one space, so every offset into the text
//  stays, and the rest of its way is tracking on that space.
//
//  Twin: typography/spacing/TabStops.kt on Compose.
//

import Foundation

enum TabStops {

    /// `tab-size` as the wire has it: a count of spaces, or a length.
    enum Size: Equatable {
        case spaces(CGFloat)
        case px(CGFloat)

        /// The initial value (css-text-3 §4.2).
        static let initial = Size.spaces(8)
    }

    /// The last `tab-size` among `properties`.
    static func size(from properties: [IRProperty]) -> Size {
        guard let data = properties.last(where: { $0.type == "TabSize" })?.data else { return .initial }
        if let px = data["px"]?.doubleValue { return .px(CGFloat(px)) }
        for value in [data, data["value"] ?? data, data["number"] ?? data] {
            if let n = value.doubleValue { return .spaces(CGFloat(n)) }
        }
        _ = PropertyTracker.logOnce(key: "tab-size", message: "tab-size: value not read, eight spaces are used")
        return .initial
    }

    struct Expanded {
        /// The text with a space for every tab.
        let text: String
        /// The way of each tab beyond its space, by character.
        let gaps: [Int: CGFloat]
    }

    /// nil when `text` has no tab. `marked` is the text as the measurer wants it (FaceMarks), of the same length.
    static func expanded(_ text: String, marked: String? = nil, size: Size, measure: (String) -> CGFloat) -> Expanded? {
        guard text.contains("\t") else { return nil }
        var chars = Array(text)
        var read = Array(marked ?? text)
        if read.count != chars.count { read = chars }
        let space = measure(" ")
        let stop: CGFloat
        switch size {
        case .spaces(let n): stop = n * space
        case .px(let px): stop = px
        }
        var gaps: [Int: CGFloat] = [:]
        // The pen on the line, and where the letters begin that it does not count yet.
        var x: CGFloat = 0
        var from = 0
        for i in chars.indices {
            if chars[i] == "\n" { (x, from) = (0, i + 1); continue }
            guard chars[i] == "\t" else { continue }
            if i > from { x += measure(String(read[from..<i])) }
            from = i + 1
            chars[i] = " "
            let next = target(x, stop: stop, digit: measure("0"))
            // `tab-size: 0`: no width at all.
            gaps[i] = next - x - space
            x = next
        }
        return Expanded(text: String(chars), gaps: gaps)
    }

    static func target(_ x: CGFloat, stop: CGFloat, digit: CGFloat) -> CGFloat {
        guard stop > 0 else { return x }
        let next = (floor(x / stop + 0.0001) + 1) * stop
        return next - x < digit / 2 ? next + stop : next
    }
}
