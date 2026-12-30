//
//  WrittenColor.swift
//  Renderer — wave 61. The colour functions of css-color-4 and color-mix() for
//  WrittenTokens: `0 calc(1em + 2px) 4px oklch(0.5 0.1 120)` is text to the converter,
//  so its colour comes here. The arithmetic is GradientColorMath's.
//
//  Twin: core/renderer/WrittenColor.kt on Compose.
//

import Foundation

enum WrittenColor {

    private struct Space {
        var space: GradientInterpolation.Space
        /// What 100% of each part is.
        var full: [Double]
        /// Which part is an angle.
        var hue: Int?
    }

    /// css-color-4 §8 and §9.
    private static let spaces: [String: Space] = [
        "hsl": Space(space: .hsl, full: [1, 100, 100], hue: 0), "hsla": Space(space: .hsl, full: [1, 100, 100], hue: 0),
        "hwb": Space(space: .hwb, full: [1, 100, 100], hue: 0),
        "lab": Space(space: .lab, full: [100, 125, 125], hue: nil), "lch": Space(space: .lch, full: [100, 150, 1], hue: 2),
        "oklab": Space(space: .oklab, full: [1, 0.4, 0.4], hue: nil), "oklch": Space(space: .oklch, full: [1, 0.4, 1], hue: 2),
    ]

    /// The colour in the shape of the wire, nil when it is none of these.
    static func value(_ text: String) -> IRValue? {
        guard let (name, inside) = WrittenTokens.functions(text.lowercased())?.first else { return nil }
        if name == "color-mix" { return mix(inside) }
        let halves = inside.split(separator: "/", omittingEmptySubsequences: false).map(String.init)
        var parts = halves[0].split(whereSeparator: { $0 == "," || $0.isWhitespace }).map(String.init)
        var space = spaces[name]
        if name == "color", let word = parts.first {
            let named = GradientInterpolation.parse("in " + word).space
            guard named != .legacy else { return nil }
            parts.removeFirst()
            space = Space(space: named, full: [1, 1, 1], hue: nil)
        }
        guard let space, halves.count <= 2 else { return nil }
        var alpha = 1.0
        if halves.count == 2 || parts.count == 4 {
            let written = halves.count == 2 ? halves[1].trimmingCharacters(in: .whitespaces) : parts.removeLast()
            guard let a = part(written, full: 1) else { return nil }
            alpha = min(max(a, 0), 1)
        }
        guard parts.count == 3 else { return nil }
        var v: [Double] = []
        for (i, text) in parts.enumerated() {
            let read = i == space.hue ? WrittenTokens.number(text) ?? WrittenTokens.degrees(text) : part(text, full: space.full[i])
            guard let read else { return nil }
            v.append(read)
        }
        let c = GradientColorMath.toSrgb((v[0], v[1], v[2]), from: space.space)
        var srgb: [String: IRValue] = ["r": .double(c.0), "g": .double(c.1), "b": .double(c.2)]
        if alpha != 1 { srgb["a"] = .double(alpha) }
        return .object(["srgb": .object(srgb), "original": .string(text)])
    }

    private static func part(_ text: String, full: Double) -> Double? {
        text == "none" ? 0 : WrittenTokens.percent(text).map { $0 / 100 * full } ?? WrittenTokens.number(text)
    }

    /// `color-mix(in srgb, red 30%, blue)` stays a mix on the wire: its readers know currentColor.
    private static func mix(_ inside: String) -> IRValue? {
        let parts = WrittenTokens.split(inside, comma: true)
        guard parts.count == 3 else { return nil }
        let space = WrittenTokens.split(parts[0])
        guard space.count == 2, space[0] == "in" else { return nil }
        var out: [String: IRValue] = ["type": .string("color-mix"), "colorSpace": .string(space[1])]
        for i in 1...2 {
            var words = WrittenTokens.split(parts[i])
            if let at = words.firstIndex(where: { WrittenTokens.percent($0) != nil }), let share = WrittenTokens.percent(words[at]) {
                out["percent\(i)"] = .double(share)
                words.remove(at: at)
            }
            guard words.count == 1 else { return nil }
            out["color\(i)"] = .string(words[0])
        }
        return .object(["original": .object(out)])
    }
}
