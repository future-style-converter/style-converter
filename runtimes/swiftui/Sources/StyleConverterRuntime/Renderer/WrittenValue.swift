//
//  WrittenValue.swift
//  Renderer — wave 61. Some properties come as the author's text as soon as ONE of
//  their lengths is a math function: `box-shadow: 0 calc(1em + 2px) 4px red`,
//  `transform: translate(calc(2em - 4px), 0)`. No reader takes that text. With the
//  lengths in px it is the text the converter knows, so it gets the shape the
//  converter gives to it (its parser and serializer for each property are the source).
//
//  Only text that ComputedLengths has just changed, and only when nothing is left
//  that the layout must find out: the same declaration in px has no other shape then.
//
//  Twin: core/renderer/WrittenValue.kt on Compose, same properties, same refusals.
//

import Foundation

enum WrittenValue {

    /// The typed value of `prop`, or nil when it has one or cannot be read.
    /// `isNew`: the text was made here (LengthVariables), so it counts also when its lengths were pixels already.
    static func typed(_ prop: IRProperty, _ bases: LengthText.Bases, isNew: Bool = false) -> IRValue? {
        guard let read = readers[prop.type], let text = written(prop.data) else { return nil }
        let inPixels = fromFarEdge(LengthText.inPixels(text, bases), of: prop.type)
        // `translateX(calc(50% + 10px))` is ready as it stands: TranslatePercent knows the size at draw time.
        // A stop of a gradient may be such a sum too; without one the text is the converter's to read, and it could not.
        let shares = prop.type == "BackgroundImage" ? isUnfinished(inPixels) : sharing.contains(prop.type) && inPixels.contains("%")
        let withShare = shares && inPixels.range(of: later, options: .regularExpression) == nil
        guard withShare || (isNew || inPixels != text) && !isUnfinished(inPixels) else { return nil }
        if let value = read(inPixels) { return value }
        if isNew { return nil }
        PropertyTracker.logOnce(key: "written-value-\(prop.type)", message: "[lengths] \(prop.type): no reader for '\(inPixels)'")
        return nil
    }

    /// `calc(100% - 10px)` is `right 10px`, or `bottom 10px`: the converter reads it that way too.
    private static func fromFarEdge(_ text: String, of type: String) -> String {
        guard let edge = ["BackgroundPositionX": "right", "BackgroundPositionY": "bottom"][type] else { return text }
        let far = "(?i)^\\s*calc\\(\\s*100%\\s+([+-])\\s+([0-9.]+px)\\s*\\)\\s*$"
        guard text.range(of: far, options: .regularExpression) != nil else { return text }
        let parts = Tokens.split(text.replacingOccurrences(of: far, with: "$1 $2", options: .regularExpression))
        return parts[0] == "-" ? "\(edge) \(parts[1])" : "\(edge) -\(parts[1])"
    }

    private static func written(_ data: IRValue) -> String? {
        // `background-image` packs its layers in one text, a position repeats it for both axes.
        if let layers = data.arrayValue { return layers.count == 1 ? layers[0]["raw"]?.stringValue : nil }
        if let text = data.stringValue ?? data["expr"]?.stringValue ?? data["raw"]?.stringValue { return text }
        // `animation-range` leaves both edges in the first.
        if let both = data["start"]?.stringValue { return data["end"] == .null ? both : nil }
        let holder = data["x"] ?? data["width"] ?? data
        return holder["type"]?.stringValue == "raw" ? holder["value"]?.stringValue : nil
    }

    /// `minmax(` holds a `max(` that is none.
    private static let unfinished = "(?i)(^|[^a-z-])(" + (LengthScan.math + ["var", "env"]).joined(separator: "|") + ")\\("
    private static let later = "(?i)(^|[^a-z-])(var|env)\\("
    private static func isUnfinished(_ text: String) -> Bool { text.range(of: unfinished, options: .regularExpression) != nil }

    /// What has a typed form with a share inside: the reader finds the size it counts from.
    private static let sharing: Set<String> = [
        "Transform", "GridTemplateColumns", "GridTemplateRows", "GridAutoColumns", "GridAutoRows",
    ]

    private typealias Tokens = WrittenTokens
    private static let readers: [String: (String) -> IRValue?] = [
        "Filter": filters, "BackdropFilter": filters, "Transform": transform, "BoxShadow": shadows, "TextShadow": shadows,
        "BackgroundImage": { WrittenImages.layers($0) },
        "GridTemplateColumns": tracks, "GridTemplateRows": tracks, "GridAutoColumns": tracks, "GridAutoRows": tracks,
        "BackgroundSize": backgroundSize, "Translate": translate, "BorderSpacing": spacing, "LetterSpacing": letters, "WordSpacing": letters,
        "BorderTopLeftRadius": radius, "BorderTopRightRadius": radius, "BorderBottomLeftRadius": radius, "BorderBottomRightRadius": radius,
        "ObjectPosition": objectPosition, "TransformOrigin": transformOrigin, "OffsetAnchor": anchor, "OffsetPosition": anchor,
        "BackgroundPositionX": edgeOffset, "BackgroundPositionY": edgeOffset, "MaskSize": maskSize,
        "MaskBorderWidth": borderSides, "MaskBorderOutset": borderSides, "BorderEndEndRadius": radius,
        "StrokeDasharray": dashes, "ShapeOutside": { .object(["type": .string("basic-shape"), "shape": .string($0)]) },
        "AnimationRangeStart": rangeEdge, "AnimationRangeEnd": rangeEdge, "AnimationRange": range,
    ]

    // MARK: - Lists of functions

    private static func filters(_ text: String) -> IRValue? {
        guard let calls = Tokens.functions(text) else { return nil }
        var out: [IRValue] = []
        for (name, inside) in calls {
            var fields: [String: IRValue]?
            switch name {
            case "blur": fields = Tokens.length(inside).map { ["r": $0] }
            case "hue-rotate": fields = Tokens.angle(inside).map { ["a": $0] }
            case "drop-shadow": fields = shadow(inside, blur: "r", color: "c")
            case "brightness", "contrast", "grayscale", "invert", "opacity", "saturate", "sepia":
                fields = (Tokens.percent(inside) ?? Tokens.number(inside).map { $0 * 100 }).map { ["v": .double($0)] }
            default: break
            }
            guard var fields else { return nil }
            fields["fn"] = .string(name)
            out.append(.object(fields))
        }
        return .array(out)
    }

    private static func transform(_ text: String) -> IRValue? {
        guard let calls = Tokens.functions(text) else { return nil }
        let list = calls.compactMap { WrittenTransform.function($0.name, Tokens.split($0.inside, comma: true)) }
        return list.count == calls.count ? .object(["type": .string("functions"), "list": .array(list)]) : nil
    }

    // MARK: - Shadows

    private static func shadows(_ text: String) -> IRValue? {
        let layers = Tokens.split(text, comma: true)
        let list = layers.compactMap { shadow($0, blur: "blur", color: "c") }
        return list.count == layers.count ? .array(list.map { .object($0) }) : nil
    }

    private static func shadow(_ text: String, blur: String, color: String) -> [String: IRValue]? {
        var lengths: [IRValue] = [], out: [String: IRValue] = [:]
        for part in Tokens.split(text) {
            if part.lowercased() == "inset" {
                out["inset"] = .bool(true)
            } else if let length = Tokens.length(part) {
                lengths.append(length)
            } else if let ink = Tokens.color(part) {
                out[color] = ink
            } else {
                return nil
            }
        }
        guard (2...4).contains(lengths.count) else { return nil }
        for (key, length) in zip(["x", "y", blur, "spread"], lengths) { out[key] = length }
        return out
    }

    // MARK: - Tracks

    /// css-grid-1 §7.2. Names and a repeat as often as it fits stay text, as they do in px.
    private static func tracks(_ text: String) -> IRValue? {
        guard !text.contains("["), !text.lowercased().contains("auto-fi") else { return .object(["expr": .string(text)]) }
        let parts = Tokens.split(text)
        let list = parts.compactMap(track)
        return list.count == parts.count ? .array(list) : nil
    }

    private static func track(_ part: String) -> IRValue? {
        // A share beside a length has no form of its own at the converter and stays `expr`.
        sized(part) ?? LengthShare.readable(.string(part)).map { .object(["expr": .string($0)]) }
    }

    private static func sized(_ part: String) -> IRValue? {
        if let share = Tokens.percent(part) { return .double(share) }
        if let length = Tokens.length(part) { return length }
        let lower = part.lowercased()
        if ["auto", "min-content", "max-content"].contains(lower) { return .string(lower) }
        if lower.hasSuffix("fr") { return Tokens.number(String(lower.dropLast(2))).map { .object(["fr": .double($0)]) } }
        guard let (name, inside) = Tokens.functions(part)?.first else { return nil }
        let parts = Tokens.split(inside, comma: true)
        switch (name, parts.count) {
        case ("fit-content", 1): return track(parts[0]).map { .object(["fit": $0]) }
        case ("minmax", 2):
            guard let low = track(parts[0]), let high = track(parts[1]) else { return nil }
            return .object(["min": low, "max": high])
        case ("repeat", 2):
            guard let times = Int(parts[0]), case .array(let list)? = tracks(parts[1]) else { return nil }
            return .object(["repeat": .int(times), "tracks": .array(list)])
        default: return nil
        }
    }

    // MARK: - Positions and pairs

    private static let across = ["left", "right"], down = ["top", "bottom"]

    /// One or two components; with more an edge has what is off it (css-values-4 §9).
    private static func objectPosition(_ text: String) -> IRValue? {
        var parts = Tokens.split(text.lowercased())
        guard parts.count > 2 else { return pair(parts, percent: "percentage") }
        var out: [String: IRValue] = [:]
        while let word = parts.first {
            parts.removeFirst()
            guard (across + down + ["center"]).contains(word) else { return nil }
            let axis = across.contains(word) ? "x" : down.contains(word) ? "y" : out["x"] == nil ? "x" : "y"
            var place: [String: IRValue] = ["type": .string("keyword"), "value": .string(word.uppercased())]
            if let off = parts.first.flatMap(Tokens.length) {
                parts.removeFirst()
                place = ["type": .string("keyword-offset"), "keyword": .string(word.uppercased()), "offset": off]
            }
            out[axis] = .object(place)
        }
        return out.count == 2 ? .object(out) : nil
    }

    private static func transformOrigin(_ text: String) -> IRValue? {
        let parts = Tokens.split(text.lowercased())
        guard parts.count <= 3, case .object(var fields)? = pair(Array(parts.prefix(2)), percent: "percentage") else { return nil }
        if parts.count == 3 {
            guard let depth = Tokens.length(parts[2]) else { return nil }
            fields["z"] = depth
        }
        return .object(fields)
    }

    private static func pair(_ parts: [String], percent: String) -> IRValue? {
        guard (1...2).contains(parts.count) else { return nil }
        let component = { (part: String) -> IRValue? in
            if ["left", "right", "top", "bottom", "center"].contains(part) {
                return .object(["type": .string("keyword"), "value": .string(part.uppercased())])
            }
            if let share = Tokens.percent(part) { return .object(["type": .string("percentage"), percent: .double(share)]) }
            return Tokens.typedLength(part)
        }
        guard let x = component(parts[0]), let y = component(parts.count > 1 ? parts[1] : "center") else { return nil }
        return .object(["x": x, "y": y])
    }

    /// The offset properties name their words as types, and one value counts for both axes.
    private static func anchor(_ text: String) -> IRValue? {
        let parts = Tokens.split(text.lowercased())
        guard (1...2).contains(parts.count) else { return nil }
        let component = { (part: String) -> IRValue? in
            if ["left", "right", "top", "bottom", "center"].contains(part) { return .object(["type": .string(part)]) }
            if let share = Tokens.percent(part) { return .object(["type": .string("percentage"), "value": .double(share)]) }
            return Tokens.typedLength(part)
        }
        guard let x = component(parts[0]), let y = component(parts.last ?? "") else { return nil }
        return .object(["type": .string("position"), "x": x, "y": y])
    }

    /// `right 10px` of one axis; a length alone is LengthWire's.
    private static func edgeOffset(_ text: String) -> IRValue? {
        let parts = Tokens.split(text.lowercased())
        guard parts.count == 2, (across + down).contains(parts[0]), let off = Tokens.length(parts[1]) else {
            return parts.count == 1 ? Tokens.typedLength(text) : nil
        }
        return .object(["type": .string("edge-offset"), "edge": .string(parts[0].uppercased()), "offset": off])
    }

    private static func maskSize(_ text: String) -> IRValue? {
        let parts = Tokens.split(text.lowercased())
        let sizes = parts.compactMap { $0 == "auto" ? IRValue.object(["type": .string("auto")]) : Tokens.typedLength($0) }
        guard sizes.count == parts.count, (1...2).contains(sizes.count) else { return nil }
        return .object(["width": sizes[0], "height": sizes[sizes.count - 1]])
    }

    /// css-backgrounds-3 §2.9: `auto` is the side that is not there.
    private static func backgroundSize(_ text: String) -> IRValue? {
        let layers = Tokens.split(text.lowercased(), comma: true)
        let list = layers.compactMap { layer -> IRValue? in
            let parts = Tokens.split(layer)
            if parts.count == 1, ["cover", "contain", "auto"].contains(parts[0]) { return .string(parts[0]) }
            guard (1...2).contains(parts.count) else { return nil }
            var sides: [String: IRValue] = [:]
            for (key, part) in zip(["w", "h"], parts) where part != "auto" {
                guard let side = Tokens.percent(part).map({ IRValue.double($0) }) ?? Tokens.length(part) else { return nil }
                sides[key] = side
            }
            return .object(sides)
        }
        return list.count == layers.count ? .array(list) : nil
    }

    private static func translate(_ text: String) -> IRValue? {
        let parts = Tokens.split(text)
        if parts.count == 1, Tokens.percent(text) == nil { return Tokens.length(text).map { .object(["type": .string("length"), "length": $0]) } }
        guard parts.count == 2, case .object(var both)? = pair(parts, percent: "percentage") else { return nil }
        both["type"] = .string("2d")
        return .object(both)
    }

    private static func spacing(_ text: String) -> IRValue? {
        let parts = Tokens.split(text).compactMap(Tokens.length)
        if parts.count == 1, case .object(var one) = parts[0] {
            one["type"] = .string("single")
            return .object(one)
        }
        return parts.count == 2 ? .object(["type": .string("two-values"), "horizontal": parts[0], "vertical": parts[1]]) : nil
    }

    /// Between letters or words: the pixels stand twice.
    private static func letters(_ text: String) -> IRValue? {
        guard let px = Tokens.pixels(text).map(LengthText.value) else { return nil }
        return .object(["px": px, "original": .object(["type": .string("length"), "px": px])])
    }

    private static func borderSides(_ text: String) -> IRValue? {
        let parts = Tokens.split(text)
        if parts.count == 1 { return Tokens.typedLength(text) }
        guard var sides = Tokens.sides(parts) else { return nil }
        sides["type"] = .string("multi")
        return .object(sides)
    }

    private static func radius(_ text: String) -> IRValue? {
        let parts = Tokens.split(text).compactMap(Tokens.length)
        return parts.count == 2 ? .object(["horizontal": parts[0], "vertical": parts[1]]) : parts.count == 1 ? parts[0] : nil
    }

    private static let dashValue = "app.irmodels.properties.svg.StrokeDasharrayProperty.DasharrayValue."

    private static func dashes(_ text: String) -> IRValue? {
        let parts = Tokens.split(text.replacingOccurrences(of: ",", with: " "))
        let list = parts.compactMap { Tokens.pixels($0).map { IRValue.object(["px": LengthText.value($0)]) } }
        // Numbers and shares among the lengths have no typed form: the text with its pixels.
        guard list.count == parts.count else { return .object(["type": .string(dashValue + "Mixed"), "raw": .string(text)]) }
        return .object(["type": .string(dashValue + "Lengths"), "list": .array(list)])
    }

    private static func rangeEdge(_ text: String) -> IRValue? {
        Tokens.percent(text).map { .double($0) } ?? Tokens.length(text) ?? .string(text)
    }

    private static func range(_ text: String) -> IRValue? {
        let parts = Tokens.split(text)
        if parts.count == 4 {
            return .object(["start": .string(parts[0] + " " + parts[1]), "end": .string(parts[2] + " " + parts[3])])
        }
        guard (1...2).contains(parts.count), let start = rangeEdge(parts[0]) else { return nil }
        return .object(["start": start, "end": parts.count == 2 ? rangeEdge(parts[1]) ?? .null : .null])
    }
}
