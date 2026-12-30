//
//  WrittenImages.swift
//  Renderer — wave 61. The layers of `background-image` for WrittenValue: gradients
//  whose lengths are pixels by now (css-images-3 §3), beside pictures and `none`, in
//  the shape of the converter's BackgroundImagePropertyParser.
//
//  Refused: an interpolation space and colours of css-color-4 that mix in another
//  one; their stops need the converter's colour arithmetic.
//
//  Twin: core/renderer/WrittenImages.kt on Compose.
//

import Foundation

enum WrittenImages {

    private typealias Tokens = WrittenTokens

    static func layers(_ text: String) -> IRValue? {
        let parts = Tokens.split(text, comma: true)
        let list = parts.compactMap(layer)
        return list.count == parts.count ? .array(list) : nil
    }

    private static func layer(_ text: String) -> IRValue? {
        if text.lowercased() == "none" { return .string("none") }
        guard let (name, inside) = Tokens.functions(text)?.first else { return nil }
        if name == "url" {
            let address = inside.trimmingCharacters(in: CharacterSet(charactersIn: "\"' "))
            guard address.lowercased().hasPrefix("data:") else { return .string(address) }
            return .object(["url": .string(address), "data": .bool(true)])
        }
        let parts = Tokens.split(inside.lowercased(), comma: true)
        guard name.hasSuffix("-gradient"), let first = parts.first, !Tokens.split(first).contains("in") else { return nil }
        var fields: [String: IRValue] = ["type": .string(name)]
        var radius: Double?
        // The first part is a colour stop, or it says where the gradient goes.
        let hasStart = Tokens.color(Tokens.split(first)[0]) == nil
        if hasStart {
            switch name.replacingOccurrences(of: "repeating-", with: "") {
            case "linear-gradient":
                guard let angle = Tokens.degrees(first) ?? towards(first) else { return nil }
                fields["angle"] = .object(["deg": .double(angle)])
            case "radial-gradient":
                guard let start = radial(first) else { return nil }
                fields.merge(start.fields) { $1 }
                radius = start.radius
            case "conic-gradient":
                guard let start = conic(first) else { return nil }
                fields.merge(start) { $1 }
            default: return nil
            }
        }
        // The converter loses the place of a stop at a bare angle, so without math the list is as it is in px.
        let turns = name.contains("conic") && LengthScan.math.contains { inside.contains("\($0)(") }
        var stops: [[String: IRValue]] = []
        for part in parts.dropFirst(hasStart ? 1 : 0) {
            guard let stop = stop(part, turns: turns) else { return nil }
            stops += stop
        }
        guard !stops.isEmpty else { return nil }
        if let radius { stops = onRadius(stops, radius) }
        fields["stops"] = .array(stops.map { .object($0) })
        return .object(fields)
    }

    private static let sides: [Set<String>: Double] = [
        ["top"]: 0, ["top", "right"]: 45, ["right"]: 90, ["bottom", "right"]: 135,
        ["bottom"]: 180, ["bottom", "left"]: 225, ["left"]: 270, ["top", "left"]: 315,
    ]

    private static func towards(_ text: String) -> Double? {
        let words = Tokens.split(text)
        return words.first == "to" ? sides[Set(words.dropFirst())] : nil
    }

    // MARK: - Where the gradient starts

    private static func radial(_ text: String) -> (fields: [String: IRValue], radius: Double?)? {
        var fields: [String: IRValue] = [:], sizes: [Double] = []
        let words = Tokens.split(text)
        let at = words.firstIndex(of: "at") ?? words.count
        for word in words[..<at] {
            if word == "circle" || word == "ellipse" { fields["shape"] = .string(word)
            } else if word.hasPrefix("closest-") || word.hasPrefix("farthest-") { fields["size"] = .string(word)
            } else if let px = Tokens.pixels(word) { sizes.append(px)
            } else { return nil }
        }
        if at < words.count {
            guard let position = position(Array(words[(at + 1)...])) else { return nil }
            fields["pos"] = position
        }
        // An ellipse with two radii has no form on the wire: the default size is drawn, as in px.
        guard let radius = sizes.first, radius > 0, sizes.last == radius else { return (fields, nil) }
        fields["shape"] = .string("circle")
        return (fields, radius)
    }

    private static func conic(_ text: String) -> [String: IRValue]? {
        var words = Tokens.split(text), fields: [String: IRValue] = [:]
        if words.first == "from", words.count > 1 {
            guard let angle = Tokens.angle(words[1]) else { return nil }
            fields["angle"] = angle
            words.removeFirst(2)
        }
        guard words.first == "at" else { return words.isEmpty ? fields : nil }
        guard let position = position(Array(words.dropFirst())) else { return nil }
        fields["pos"] = position
        return fields
    }

    private static let shares: [String: Double] = ["left": 0, "top": 0, "center": 50, "right": 100, "bottom": 100]

    /// Shares are bare numbers here, words are shares.
    private static func position(_ words: [String]) -> IRValue? {
        guard (1...2).contains(words.count) else { return nil }
        var words = words.count == 1 ? words + ["center"] : words
        if ["top", "bottom"].contains(words[0]) || ["left", "right"].contains(words[1]) { words.swapAt(0, 1) }
        let place = { (word: String) -> IRValue? in
            if let share = shares[word] ?? Tokens.percent(word) { return .double(share) }
            return word == "0" ? .double(0) : Tokens.length(word)
        }
        guard let x = place(words[0]), let y = place(words[1]) else { return nil }
        return .object(["x": x, "y": y])
    }

    // MARK: - Stops

    /// `red 10px 20px` is two stops of one colour (css-images-4 §3.5.1).
    private static func stop(_ text: String, turns: Bool) -> [[String: IRValue]]? {
        let parts = Tokens.split(text)
        guard (1...3).contains(parts.count) else { return nil }
        guard let color = Tokens.color(parts[0]) else {
            guard parts.count == 1, Tokens.percent(text) != nil || Tokens.lengthOrShare(text) != nil else { return nil }
            PropertyTracker.logOnce(key: "gradient-hint", message: "[gradient] the colour hint '\(text)' (css-images-4 §3.5.3) is not drawn; the colours mix evenly")
            return []
        }
        if parts.count == 1 { return [["color": color, "position": .null]] }
        var out: [[String: IRValue]] = []
        for part in parts.dropFirst() {
            var share = part == "0" ? 0 : Tokens.percent(part)
            if share == nil, turns { share = turn(part) }
            if let share {
                out.append(["color": color, "position": .double(share)])
            } else if let length = Tokens.lengthOrShare(part) {
                out.append(["color": color, "position": .null, "positionLength": length])
            } else {
                // A number is no place, and `calc(5)` is `5` by now.
                guard !part.contains("("), Double(part) == nil else { return nil }
                out.append(["color": color, "position": .null])
            }
        }
        return out
    }

    /// `90deg` and `calc(25% + 10deg)` in percent of a turn.
    private static func turn(_ text: String) -> Double? {
        var rest = text[...], shares = ""
        while let angle = rest.range(of: "[0-9]*\\.?[0-9]+(deg|grad|rad|turn)", options: .regularExpression) {
            shares += rest[..<angle.lowerBound]
            shares += String(format: "%.9f%%", (Tokens.degrees(String(rest[angle])) ?? 0) / 3.6)
            rest = rest[angle.upperBound...]
        }
        return LengthShare.px(shares + rest, of: 100).map { Double($0) }
    }

    /// Of a circle with a radius the stops are lengths (the converter's RadialRadius).
    private static func onRadius(_ stops: [[String: IRValue]], _ radius: Double) -> [[String: IRValue]] {
        stops.enumerated().map { i, stop in
            if let text = LengthShare.readable(stop["positionLength"]), let px = LengthShare.px(text, of: CGFloat(radius)) {
                return stop.merging(["positionLength": .object(["px": LengthText.value(Double(px))])]) { $1 }
            }
            var share = stop["position"]?.doubleValue
            if share == nil, stop["positionLength"] == nil { share = i == 0 ? 0 : i == stops.count - 1 ? 100 : nil }
            guard let share else { return stop }
            var out = stop
            out["position"] = .null
            out["positionLength"] = .object(["px": LengthText.value(share * radius / 100)])
            return out
        }
    }
}
