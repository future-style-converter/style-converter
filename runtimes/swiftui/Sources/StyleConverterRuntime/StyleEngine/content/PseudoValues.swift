//
//  PseudoValues.swift
//  StyleEngine/content — wave 60. The value readers of PseudoDeclarations: CSS text
//  to the shapes the converter writes for an element (schema/spec/02).
//
//  Twin: content/PseudoValues.kt on Compose.
//

import Foundation

enum PseudoValues {

    static func keyword(_ word: String) -> String { word.uppercased().replacingOccurrences(of: "-", with: "_") }

    static func percent(_ word: String) -> Double? { word.hasSuffix("%") ? Double(word.dropLast()) : nil }

    /// A length in pixels; `em` is the box's own font size, `rem` the root's.
    static func px(_ word: String, _ em: Double) -> Double? {
        if word.hasSuffix("rem") { return Double(word.dropLast(3)).map { $0 * ComputedLengths.rootPx } }
        if word.hasSuffix("em") { return Double(word.dropLast(2)).map { $0 * em } }
        // Only zero may stand without a unit (css-values-4 §6).
        if let number = Double(word) { return number == 0 ? 0 : nil }
        guard case .px(let px)? = CSSTokenParser.length(word) else { return nil }
        return px
    }

    /// `text` cut at `mark` outside of brackets.
    static func parts(_ text: String, at mark: Character) -> [String] {
        var out: [String] = [], piece = "", depth = 0
        for c in text {
            if c == "(" { depth += 1 } else if c == ")" { depth -= 1 }
            if c == mark, depth == 0 { out.append(piece); piece = "" } else { piece.append(c) }
        }
        return (out + [piece]).map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
    }

    /// One to four values for top, right, bottom, left (css-box-4 §3.2).
    static func four(_ text: String) -> [String]? {
        let p = parts(text, at: " ")
        guard let top = p.first, p.count <= 4 else { return nil }
        let right = p.count > 1 ? p[1] : top
        return [top, right, p.count > 2 ? p[2] : top, p.count > 3 ? p[3] : right]
    }

    static func color(_ raw: String) -> IRValue? {
        guard let c = CSSTokenParser.color(raw) else { return nil }
        return .object(["srgb": .object(["r": .double(c.r), "g": .double(c.g), "b": .double(c.b), "a": .double(c.a)]),
                        "original": .string(raw)])
    }

    static func radius(_ word: String, _ em: Double) -> IRValue? {
        if let percent = percent(word) { return .object(["original": .object(["v": .double(percent), "u": .string("PERCENT")])]) }
        return px(word, em).map { .object(["px": .double($0)]) }
    }

    // MARK: - Shorthands

    private static let sides = ["Top", "Right", "Bottom", "Left"]
    private static let styles: Set<String> = ["none", "hidden", "solid", "dashed", "dotted", "double", "groove", "ridge", "inset", "outset"]

    static func border(_ name: String, _ raw: String, _ em: Double) -> [IRProperty]? {
        if name == "border-radius" {
            // One radius for both axes; the elliptic form stays out.
            guard !raw.contains("/"), let four = four(raw.lowercased()) else { return nil }
            let corners = ["BorderTopLeftRadius", "BorderTopRightRadius", "BorderBottomRightRadius", "BorderBottomLeftRadius"]
            let typed = zip(corners, four).compactMap { corner, word in radius(word, em).map { IRProperty(type: corner, data: $0) } }
            return typed.count == 4 ? typed : nil
        }
        if ["border-width", "border-style", "border-color"].contains(name) {
            guard let four = four(raw) else { return nil }
            let typed = zip(sides, four).compactMap { side, word in part(word, em).map { IRProperty(type: "Border\(side)\($0.0)", data: $0.1) } }
            return typed.count == 4 ? typed : nil
        }
        let read = parts(raw, at: " ").compactMap { part($0, em) }
        guard read.count == parts(raw, at: " ").count, !read.isEmpty else { return nil }
        var values = Dictionary(read, uniquingKeysWith: { $1 })
        // The shorthand sets what it leaves out: no style, medium (css-backgrounds-3 §4.4).
        if values["Style"] == nil { values["Style"] = .string("NONE") }
        if values["Width"] == nil { values["Width"] = .object(["px": .double(3)]) }
        let on = name == "border" ? sides : sides.filter { name == "border-\($0.lowercased())" }
        return on.flatMap { side in values.sorted { $0.key < $1.key }.map { IRProperty(type: "Border\(side)\($0.key)", data: $0.value) } }
    }

    private static func part(_ raw: String, _ em: Double) -> (String, IRValue)? {
        let word = raw.lowercased()
        if styles.contains(word) { return ("Style", .string(keyword(word))) }
        let named: [String: Double] = ["thin": 1, "medium": 3, "thick": 5]
        if let width = px(word, em) ?? named[word] { return ("Width", .object(["px": .double(width)])) }
        return color(raw).map { ("Color", $0) }
    }

    /// A colour, a picture or a linear gradient; with a picture also its size and repeat.
    static func background(_ raw: String) -> [IRProperty]? {
        if let color = color(raw) { return [IRProperty(type: "BackgroundColor", data: color)] }
        if raw.lowercased() == "none" { return [] }
        var out: [IRProperty] = []
        let words = parts(raw.replacingOccurrences(of: "/", with: " / ", options: [], range: tail(raw)), at: " ")
        for (i, word) in words.enumerated() {
            let low = word.lowercased()
            if low.hasPrefix("url(") {
                out.append(IRProperty(type: "BackgroundImage", data: .array([.object(["url": .string(url(word))])])))
            } else if low.hasPrefix("linear-gradient(") || low.hasPrefix("repeating-linear-gradient("), let gradient = gradient(word) {
                out.append(IRProperty(type: "BackgroundImage", data: .array([gradient])))
            } else if ["no-repeat", "repeat", "repeat-x", "repeat-y"].contains(low) {
                out.append(IRProperty(type: "BackgroundRepeat", data: .array([.string(low)])))
            } else if ["cover", "contain"].contains(low), i > 0, words[i - 1] == "/" {
                out.append(IRProperty(type: "BackgroundSize", data: .array([.string(low)])))
            } else if low == "center" {
                out.append(IRProperty(type: "BackgroundPosition", data: .array([.object(["type": .string("center")])])))
            } else if let color = color(word) {
                out.append(IRProperty(type: "BackgroundColor", data: color))
            } else if low != "/", low != "0" {
                return nil
            }
        }
        return out.isEmpty ? nil : out
    }

    /// Behind the last bracket: a slash inside `url()` is no separator.
    private static func tail(_ raw: String) -> Range<String.Index> {
        (raw.lastIndex(of: ")").map { raw.index(after: $0) } ?? raw.startIndex)..<raw.endIndex
    }

    /// The address in `url(…)`.
    static func url(_ word: String) -> String {
        guard let open = word.firstIndex(of: "("), let close = word.lastIndex(of: ")") else { return word }
        return word[word.index(after: open)..<close].trimmingCharacters(in: CharacterSet(charactersIn: "\"' "))
    }

    static func gradient(_ word: String) -> IRValue? {
        var list = parts(url(word), at: ",")
        guard let first = list.first?.lowercased() else { return nil }
        // css-images-3 §3.1.1: downwards without a direction.
        var degrees = 180.0
        let named: [String: Double] = ["to top": 0, "to right": 90, "to bottom": 180, "to left": 270]
        let written: Double? = first.hasSuffix("deg") ? Double(first.dropLast(3)) : nil
        if let turned = named[first] ?? written {
            degrees = turned
            list.removeFirst()
        }
        let stops = list.compactMap { stop -> IRValue? in
            let p = parts(stop, at: " ")
            guard let name = p.first, let color = color(name), p.count <= 2 else { return nil }
            let place = p.count == 2 ? percent(p[1]) : nil
            // Wave 64: `#fff 20px` of a striped bar. The font size is not known here, so `em` stays unread.
            let word = p.count == 2 ? p[1].lowercased() : ""
            let length = place == nil && !(word.hasSuffix("em") && !word.hasSuffix("rem")) ? px(word, 0) : nil
            if p.count == 2, place == nil, length == nil { return nil }
            var out: [String: IRValue] = ["color": color, "position": place.map { .double($0) } ?? .null]
            if let length { out["positionLength"] = .object(["px": .double(length)]) }
            return .object(out)
        }
        guard stops.count == list.count, stops.count > 1 else { return nil }
        let name = word.lowercased().hasPrefix("repeating-") ? "repeating-linear-gradient" : "linear-gradient"
        return .object(["type": .string(name), "angle": .object(["deg": .double(degrees)]), "stops": .array(stops)])
    }

    static func flex(_ name: String, _ word: String, _ em: Double) -> [IRProperty]? {
        func number(_ type: String, _ v: Double) -> IRProperty { IRProperty(type: type, data: .object(["normalizedValue": .double(v)])) }
        func basis(_ v: IRValue) -> IRProperty { IRProperty(type: "FlexBasis", data: v) }
        if name != "flex" { return Double(word).map { [number(name == "flex-grow" ? "FlexGrow" : "FlexShrink", $0)] } }
        // css-flexbox-1 §7.1.1: `none`, `auto` and `<number>`.
        if word == "none" { return [number("FlexGrow", 0), number("FlexShrink", 0), basis(.string("auto"))] }
        if word == "auto" { return [number("FlexGrow", 1), number("FlexShrink", 1), basis(.string("auto"))] }
        let p = parts(word, at: " ")
        guard let grow = p.first.flatMap(Double.init) else { return nil }
        let shrink = p.count > 1 ? Double(p[1]) : 1
        guard let shrink, p.count < 4 else { return nil }
        guard p.count == 3 else { return [number("FlexGrow", grow), number("FlexShrink", shrink), basis(.int(0))] }
        if p[2] == "auto" { return [number("FlexGrow", grow), number("FlexShrink", shrink), basis(.string("auto"))] }
        guard let px = px(p[2], em) else { return nil }
        return [number("FlexGrow", grow), number("FlexShrink", shrink), basis(px == 0 ? .int(0) : .object(["normalizedPixels": .double(px)]))]
    }

    static func shadow(_ raw: String, _ em: Double) -> IRValue? {
        if raw.lowercased() == "none" { return nil }
        var layers: [IRValue] = []
        for layer in parts(raw, at: ",") {
            var lengths: [Double] = [], ink: IRValue?, inset = false
            for word in parts(layer, at: " ") {
                if word.lowercased() == "inset" { inset = true } else if let v = px(word.lowercased(), em) { lengths.append(v) }
                else if let c = color(word) { ink = c } else { return nil }
            }
            guard (2...4).contains(lengths.count) else { return nil }
            var out: [String: IRValue] = [:]
            for (key, v) in zip(["x", "y", "blur", "spread"], lengths) { out[key] = .object(["px": .double(v)]) }
            if let ink { out["c"] = ink }
            if inset { out["inset"] = .bool(true) }
            layers.append(.object(out))
        }
        return layers.isEmpty ? nil : .array(layers)
    }

    /// The functions a decoration is moved and turned with.
    static func transform(_ word: String, _ em: Double) -> IRValue? {
        var list: [IRValue] = []
        for call in parts(word, at: " ") {
            guard let open = call.firstIndex(of: "(") else { return nil }
            let args = parts(url(call), at: ",")
            var fn: [String: IRValue] = [:]
            func length(_ axis: String, _ arg: String) -> Bool {
                if let p = percent(arg) { fn[axis] = .object(["original": .object(["v": .double(p), "u": .string("PERCENT")])]); return true }
                guard let v = px(arg, em) else { return false }
                fn[axis] = .object(["px": .double(v)])
                return true
            }
            switch String(call[..<open]) {
            case "translatex": fn["fn"] = .string("translateX"); guard args.count == 1, length("x", args[0]) else { return nil }
            case "translatey": fn["fn"] = .string("translateY"); guard args.count == 1, length("y", args[0]) else { return nil }
            case "translate":
                fn["fn"] = .string("translate")
                guard (1...2).contains(args.count), length("x", args[0]), length("y", args.count == 2 ? args[1] : "0") else { return nil }
            case "rotate":
                guard args.count == 1, args[0].hasSuffix("deg"), let deg = Double(args[0].dropLast(3)) else { return nil }
                fn = ["fn": .string("rotate"), "a": .object(["deg": .double(deg)])]
            case "scale":
                let v = args.compactMap(Double.init)
                guard v.count == args.count, let x = v.first, v.count <= 2 else { return nil }
                fn = ["fn": .string("scale"), "x": .double(x), "y": .double(v.count == 2 ? v[1] : x)]
            default: return nil
            }
            list.append(.object(fn))
        }
        return list.isEmpty ? nil : .object(["type": .string("functions"), "list": .array(list)])
    }
}
