//
//  LengthText.swift
//  Renderer — wave 61.
//
//  Lengths inside CSS text that the converter hands on as it was written:
//  `calc(100% - 3em)`, `inset(0.5em)`, `[top] 2em [mid]`. Every em and rem becomes
//  px, and a math function that needs nothing else becomes its result
//  (css-values-4 §6.1.1, §10). `%`, `var()` and what is not known yet stay, so the text
//  still says what the layout has to find out.
//
//  The scan follows css-syntax-3 §4.3: names, hashes, quoted text and url() are
//  copied, so `foo-2em`, `#1e3em` and `"1em"` are safe.
//
//  Twin: core/renderer/LengthText.kt on Compose.
//

import Foundation

enum LengthText {

    /// What the units count from; nil is not known.
    struct Bases {
        var em: Double?
        /// The width behind `cqw` and `cqi` (css-contain-3).
        var container: Double?
        /// What `ch`, `ex`, `lh` and the like count from.
        var font: FontUnits?
        /// The size of the page, for `vw` and the like. Not known on the composed tree.
        var page: CGSize?
        /// What a percentage counts from, for the few properties where that is the font (ComputedLengths.ofFont).
        var share: Double?
        /// The custom properties in reach.
        var variables = VariableStore.empty

        /// `v` of `unit` in pixels; `1e400em` is the longest length (CalcEvaluator.held).
        func pixels(_ v: Double, _ unit: String) -> Double? {
            guard let per = pixels(per: unit) else { return nil }
            // A box of `20ch` holds twenty digits: never a millionth less.
            return CalcEvaluator.held(unit.lowercased() == "ch" ? (v * per * 1_000_000).rounded(.up) / 1_000_000 : v * per)
        }

        private func pixels(per unit: String) -> Double? {
            switch unit.lowercased() {
            case "em":         return em
            case "rem":        return ComputedLengths.rootPx
            case "cqw", "cqi": return container.map { $0 / 100 }
            case "percent":    return share.map { $0 / 100 }
            default:           break
            }
            if let page {
                switch CalcEvaluator.pageUnit(unit.lowercased()) {
                case "vw":   return page.width / 100
                case "vh":   return page.height / 100
                case "vmin": return min(page.width, page.height) / 100
                case "vmax": return max(page.width, page.height) / 100
                default:     break
                }
            }
            return FontUnits.rootPixels(unit.lowercased()) ?? font?.pixels(per: unit.lowercased())
        }
    }

    /// `text` with its lengths in px wherever they are known.
    static func inPixels(_ text: String, _ bases: Bases) -> String {
        // Most strings are keywords.
        guard text.utf8.contains(where: { $0 == 0x28 || (0x30...0x39).contains($0) }),
              !text.hasPrefix("data:"), !text.hasPrefix("http") else { return text }
        var scan = LengthScan(text, bases)
        return scan.run()
    }

    /// Pixels, when the whole of `text` is one math function that is known here.
    static func pixels(_ text: String, _ bases: Bases) -> Double? {
        let whole = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard whole.hasSuffix(")"), LengthScan.isOneFunction(whole) else { return nil }
        return evaluated(whole, bases, percent: nil)
    }

    /// Pixels, when `text` is one length: `1em`, `10px`, `0`, or a math function.
    static func length(_ text: String, _ bases: Bases) -> Double? {
        let whole = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if whole.contains("(") { return pixels(whole, bases) }
        guard let first = whole.first, first.isNumber || "+-.".contains(first) else { return nil }
        return WrittenTokens.number(whole).map { $0 == 0 ? 0 : nil } ?? evaluated(whole, bases, percent: nil)
    }

    /// A font size written as text: em and per cent count from the parent (css-fonts-4 §2.5).
    static func fontSize(_ text: String, inherited: Double?, _ around: Bases = Bases()) -> Double? {
        let word = text.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if word == "larger" { return inherited.map { $0 * 1.2 } }
        if word == "smaller" { return inherited.map { $0 / 1.2 } }
        if let px = sizeWords[word] { return px }
        // Zero needs no unit.
        if word == "0" { return 0 }
        // No size is below 0 (css-fonts-4 §2.5): the result of a calculation is brought back to it.
        var bases = around
        bases.em = inherited
        return evaluated(word, bases, percent: inherited).map { max(0, $0) }
    }

    /// `font-size: 3ch`, `2lh`, `1cqw`: what no reader of a font size knows. em, rem and % they do.
    static func fontUnitSize(_ size: IRValue, _ around: Bases) -> Double? {
        guard let written = size["original"]?["original"], let v = written["v"]?.doubleValue, let unit = written["u"]?.stringValue,
              !["EM", "REM"].contains(unit.uppercased()) else { return nil }
        return around.pixels(v, unit).map { max(0, $0) }
    }

    /// The sizes that have a name, for a `medium` of 16px (css-fonts-4 §2.5.1; the numbers are Chrome's).
    private static let sizeWords: [String: Double] = [
        "xx-small": 9, "x-small": 10, "small": 13, "medium": 16, "large": 18, "x-large": 24, "xx-large": 32, "xxx-large": 48,
    ]

    static func evaluated(_ text: String, _ bases: Bases, percent: Double?) -> Double? {
        var ctx = CalcEvaluator.EvalContext()
        ctx.percentBasisPx = percent ?? bases.share
        ctx.fontSizePx = bases.em ?? 0
        ctx.containerWidthPx = bases.container
        if let page = bases.page {
            ctx.viewportWidth = page.width
            ctx.viewportHeight = page.height
        } else {
            ctx.unknownUnits = ["vw", "vh", "vmin", "vmax"]
        }
        ctx.perUnit = { FontUnits.rootPixels($0) ?? bases.font?.pixels(per: $0) }
        if bases.em == nil { ctx.unknownUnits.insert("em") }
        return CalcEvaluator.evaluatePx(text, ctx: ctx).map(rounded)
    }

    /// Without the noise of binary fractions: 0.15em of 20px is 3px.
    static func rounded(_ px: Double) -> Double { (px * 1_000_000).rounded() / 1_000_000 }

    /// The number as it stands in the wire: a whole one is an integer.
    static func value(_ px: Double) -> IRValue {
        let px = rounded(px)
        return Int(exactly: px).map { .int($0) } ?? .double(px)
    }

    static func written(_ px: Double) -> String { digits(px) + "px" }

    private static func digits(_ v: Double) -> String {
        if let whole = Int(exactly: rounded(v)) { return "\(whole)" }
        var digits = String(format: "%.6f", v)
        while digits.hasSuffix("0") { digits.removeLast() }
        return digits
    }

    /// `calc(10deg + 20deg)` is `30deg`, `max(1, 2)` is `2` wherever it stands (wave 61); nil for what is of another type.
    static func plain(_ text: String) -> String? {
        var ctx = CalcEvaluator.EvalContext()
        // No length here: its bases are not known.
        ctx.unknownUnits = ["em", "rem", "vw", "vh", "vmin", "vmax"]
        guard let value = CalcEvaluator.result(text, ctx: ctx) else { return nil }
        switch value.kind {
        case .number: return digits(value.v)
        case .angle:  return digits(value.v) + "deg"
        case .time:   return digits(value.v) + "ms"
        // A share may be the basis of something the layout knows: it stays as it was written.
        case .length, .share: return nil
        }
    }
}
