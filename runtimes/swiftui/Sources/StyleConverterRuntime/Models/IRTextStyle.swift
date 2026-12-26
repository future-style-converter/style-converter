//
//  IRTextStyle.swift
//  Models — wave 58 (item 58.37).
//
//  One bold and / or slanted range of a component's text (`meta.textStyles`,
//  schema/spec/04-metadata-fields.md): a <strong>, <em>, … that the producer
//  folded into the sentence around it. Twin: IRTextStyle.kt.
//

import Foundation

public struct IRTextStyle: Equatable {
    /// First UTF-16 offset in the text, and the offset after the last one.
    public let start: Int
    public let end: Int
    /// css-fonts-4 §2.2.1 `bolder`, counted from the component's own weight.
    public let bolder: Bool
    /// css-fonts-4 §2.4 `italic`.
    public let italic: Bool

    init(start: Int, end: Int, bolder: Bool = false, italic: Bool = false) {
        self.start = start
        self.end = end
        self.bolder = bolder
        self.italic = italic
    }

    /// What a producer may not write; the caller adds the document path.
    struct Malformed: Error { let reason: String }

    /// The strict reader of the whole list.
    static func list(from raw: IRValue) throws -> [IRTextStyle] {
        guard case .array(let entries) = raw else {
            throw Malformed(reason: "meta.textStyles must be an array")
        }
        guard !entries.isEmpty else {
            throw Malformed(reason: "meta.textStyles present but empty (schema: minItems 1)")
        }
        return try entries.map(one)
    }

    private static let keys: Set<String> = ["start", "end", "fontWeight", "fontStyle"]

    private static func one(_ entry: IRValue) throws -> IRTextStyle {
        guard case .object(let e) = entry else {
            throw Malformed(reason: "meta.textStyles entries must be objects")
        }
        for k in e.keys where !keys.contains(k) {
            throw Malformed(reason: "unknown meta.textStyles entry key '\(k)'")
        }
        guard let start = offset(e["start"]), let end = offset(e["end"]), start < end else {
            throw Malformed(reason: "meta.textStyles entry needs text offsets 'start' < 'end'")
        }
        // The one value each key can have today; another is a newer producer's.
        if let w = e["fontWeight"], w.stringValue != "bolder" {
            throw Malformed(reason: "meta.textStyles 'fontWeight' must be 'bolder'")
        }
        if let s = e["fontStyle"], s.stringValue != "italic" {
            throw Malformed(reason: "meta.textStyles 'fontStyle' must be 'italic'")
        }
        return IRTextStyle(start: start, end: end,
                           bolder: e["fontWeight"] != nil, italic: e["fontStyle"] != nil)
    }

    /// A whole number, not negative, in the 32 bits the Kotlin reader has.
    /// `Int(d)` would trap past the range of Int, which no `try` catches.
    static func offset(_ raw: IRValue?) -> Int? {
        guard let d = raw?.doubleValue, d >= 0, let n = Int32(exactly: d) else { return nil }
        return Int(n)
    }
}
