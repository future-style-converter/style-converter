//
//  PseudoPercentages.swift
//  StyleEngine/content — wave 58 (L9 U1): percentages and stretched sides of a
//  positioned `::before` / `::after`, written as px before
//  PseudoBoxBridge.claim reads the bucket.
//
//  They count from the padding box of the containing block (CSS 2.1 §10.1,
//  §9.3.2). Under a positioned element that is the element itself, and its size
//  is on the wire; a percentage was refused, and the green covers of
//  css-anchor-position/anchor-name-multicol-003 did not exist. Under an element
//  in flow the containing block is further up: left as written, the claim
//  refuses it and names it. Twin: PseudoPercentages.kt.
//

import Foundation

enum PseudoPercentages {

    /// The start side, the end side and the size of an axis.
    private struct Axis { let start: String, end: String, size: String }
    private static let x = Axis(start: "left", end: "right", size: "width")
    private static let y = Axis(start: "top", end: "bottom", size: "height")

    /// A box of these positions is the containing block of its absolute boxes.
    private static let positioned: Set<String> = ["ABSOLUTE", "FIXED", "RELATIVE", "STICKY"]

    /// `host`'s buckets with every length that hangs on the host's size in px.
    static func resolved(_ host: IRComponent, _ pseudos: [String: IRValue]) -> [String: IRValue] {
        guard needsHost(pseudos["before"]) || needsHost(pseudos["after"]) else { return pseudos }
        // Last one wins, as in the extractors.
        var type: [String: IRValue] = [:]
        for p in host.properties { type[p.type] = p.data }
        guard let position = keyword(type["Position"]), positioned.contains(position) else { return pseudos }
        let width = paddingSize(type, "Width", "Left", "Right")
        let height = paddingSize(type, "Height", "Top", "Bottom")
        var out = pseudos
        for role in ["before", "after"] {
            guard let bucket = pseudos[role] else { continue }
            out[role] = inPx(bucket, width: width, height: height)
        }
        return out
    }

    /// An out-of-flow box with a percentage, or with both sides of an axis set.
    private static func needsHost(_ bucket: IRValue?) -> Bool {
        guard let decls = bucket?["properties"]?.objectValue,
              PositionedPseudo.keyword(decls) != nil else { return false }
        for axis in [x, y] {
            for name in [axis.start, axis.end, axis.size]
            where text(decls[name])?.hasSuffix("%") == true { return true }
            if decls[axis.size] == nil && decls[axis.start] != nil && decls[axis.end] != nil { return true }
        }
        return false
    }

    private static func inPx(_ bucket: IRValue, width: Double?, height: Double?) -> IRValue {
        // A fixed box counts from the page, whatever its element is.
        guard var fields = bucket.objectValue, let decls = bucket["properties"]?.objectValue,
              PositionedPseudo.keyword(decls) == "ABSOLUTE" else { return bucket }
        var out = decls
        for (axis, size) in [(x, width), (y, height)] {
            guard let base = size else { continue }
            for name in [axis.start, axis.end, axis.size] {
                guard let t = text(decls[name]), t.hasSuffix("%"),
                      let percent = Double(t.dropLast()) else { continue }
                out[name] = .string("\(base * percent / 100)px")
            }
            // CSS 2.1 §10.3.7: between two sides an unset size is what they
            // leave, and never negative.
            guard let a = pixels(out[axis.start]), let b = pixels(out[axis.end]) else { continue }
            if decls[axis.size] == nil {
                let left = max(0, base - a - b)
                out[axis.size] = .string("\(left)px")
            }
            // The start side and the size are the whole place now.
            out[axis.end] = nil
        }
        fields["properties"] = .object(out)
        return .object(fields)
    }

    /// Padding-box size in px, or nil when the wire has no px size.
    private static func paddingSize(_ type: [String: IRValue], _ size: String,
                                    _ a: String, _ b: String) -> Double? {
        guard let own = ValueExtractors.extractPx(type[size]).map(Double.init) else { return nil }
        func px(_ name: String) -> Double { ValueExtractors.extractPx(type[name]).map(Double.init) ?? 0 }
        // css-sizing-3 §3.3: a border-box size has the borders in it.
        if keyword(type["BoxSizing"]) == "BORDER_BOX" {
            let borders = px("Border\(a)Width") + px("Border\(b)Width")
            return max(0, own - borders)
        }
        let paddings = px("Padding\(a)") + px("Padding\(b)")
        return own + paddings
    }

    private static func keyword(_ value: IRValue?) -> String? {
        value?.stringValue?.uppercased().replacingOccurrences(of: "-", with: "_")
    }

    private static func text(_ value: IRValue?) -> String? {
        value?.stringValue?.trimmingCharacters(in: .whitespaces).lowercased()
    }

    private static func pixels(_ value: IRValue?) -> Double? {
        guard let t = text(value) else { return nil }
        if t == "0" { return 0 }
        return t.hasSuffix("px") ? Double(t.dropLast(2)) : nil
    }
}
