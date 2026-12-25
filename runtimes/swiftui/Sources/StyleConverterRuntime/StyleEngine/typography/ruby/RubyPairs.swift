//  RubyPairs.swift
//  StyleEngine/typography/ruby — wave 57 (lane L4, unit U5-ruby).
//
//  `display: ruby` (css-ruby-1 §2): each ruby BASE carries the ruby TEXT that
//  follows it, set small and centred above it, and the pairs sit side by side
//  on one line. Both native runtimes stacked every base and every reading as a
//  block of its own (WPT css-text-decor/ruby-text-decoration-01: twelve rows
//  instead of one line). This file reads the pairs off the component and does
//  the arithmetic; `RubyLineLayout` places them. Twin: RubyPairs.kt.
//
//  Not modelled, each refused by name: vertical text, ruby containers, `rtc`,
//  box styling on a base or a reading, decoration lines other than one plain
//  underline. The line is never wrapped between two pairs.

import CoreGraphics

enum RubyPairs {
    /// One base and the reading above it.
    struct Pair: Equatable {
        var base: String
        var reading: String
    }

    /// The line: its pairs, and whether the decorating box underlines the bases.
    struct Line: Equatable {
        var pairs: [Pair]
        var underlined: Bool
    }

    /// The ruby line `component` shows, or nil when it is not one. The ruby box
    /// itself qualifies, and so does a block whose ONLY content is a ruby box:
    /// the block then paints its own underline, because a decoration spans the
    /// bases of the whole line and is not repeated on the readings (css-ruby-1
    /// §4.4; css-text-decor-3 §2.1).
    ///   - effective: the inheritance-merged list (`writing-mode` inherits).
    static func resolve(_ component: IRComponent, effective: [IRProperty]) -> Line? {
        // The block form: one child, which is the ruby box, and no text beside it.
        let kids = component.children ?? []
        let ownText = (component.text ?? "").contains { !$0.isWhitespace }
        let inBlock = !isRuby(component) && !ownText && kids.count == 1 && isRuby(kids[0])
        let ruby = inBlock ? kids[0] : component
        // Everything that is not a ruby box keeps its own path, silently: this
        // is asked for every container of every document.
        guard isRuby(ruby) else { return nil }
        // A flex, grid or list block places its child by its own rules.
        if inBlock, let own = display(component), own != "BLOCK" { return refuse("the block is \(own)") }
        // Annotations stand to the right of the base there; this lays a row.
        if WritingModeExtractor.extract(from: effective)?.isVertical == true {
            return refuse("vertical writing mode")
        }
        // A ruby box with paint of its own would lose it: only its text is read.
        if inBlock, ruby.properties.contains(where: { $0.type != "Display" }) {
            return refuse("the ruby box is styled")
        }
        guard let underlined = underline(component.properties) else {
            return refuse("decoration other than a plain underline")
        }
        // css-ruby-1 §2.2: a base is annotated by the text box right after it.
        var pairs: [Pair] = []
        for child in ruby.children ?? [] {
            // A nested box, or any paint on the leaf, is a shape the two texts cannot carry.
            guard child.children?.isEmpty ?? true,
                  child.properties.allSatisfy({ leafTypes.contains($0.type) }) else {
                return refuse("a styled or nested base or reading")
            }
            let text = child.text ?? ""
            // An empty base has no baseline to sit on.
            guard text.contains(where: { !$0.isWhitespace }) else {
                return refuse("an empty base or reading")
            }
            switch display(child) {
            case "RUBY_BASE":
                pairs.append(Pair(base: text, reading: ""))
            case "RUBY_TEXT":
                // A reading with no base, or a second one for the same base.
                guard let last = pairs.last, last.reading.isEmpty else {
                    return refuse("an unpaired reading")
                }
                pairs[pairs.count - 1].reading = text
            case let other:
                return refuse("child display \(other ?? "none")")
            }
        }
        return pairs.isEmpty ? nil : Line(pairs: pairs, underlined: underlined)
    }

    /// The reading's font size. The UA sheet says `rt { font-size: 50% }`; Blink
    /// then lifts a size that comes only from the browser's default font size,
    /// not from a declaration, to its minimum logical size of 9px (measured in
    /// Chrome: 9 for the default 16px, 8 for a declared `font-size: 16px`).
    static func readingSize(basePx: CGFloat, declared: Bool) -> CGFloat {
        let half = basePx / 2
        return declared ? half : max(minLogicalPx, half)
    }

    /// How far above the base's baseline the reading's baseline sits: the bottom
    /// of the reading's em box touches the top of the base's (css-ruby-1 §4.1).
    /// An ideographic em box is 0.88 above and 0.12 below the baseline; Blink
    /// rounds the two extents one by one.
    static func readingRise(basePx: CGFloat, readingPx: CGFloat) -> CGFloat {
        let baseTop = (basePx * emAscent).rounded()
        let readingBottom = (readingPx * emDescent).rounded()
        return baseTop + readingBottom
    }

    /// The reading's own height above its baseline.
    static func readingAscent(_ readingPx: CGFloat) -> CGFloat { (readingPx * emAscent).rounded() }

    /// True for one plain underline, false for none, nil for anything else.
    private static func underline(_ properties: [IRProperty]) -> Bool? {
        // A style, a thickness, an offset: the bar knows only the initial ones.
        let styled = properties.contains { decorationTypes.contains($0.type) }
        if styled { return nil }
        guard let data = properties.last(where: { $0.type == "TextDecorationLine" })?.data else { return false }
        // The wire is a list of keywords, or the bare keyword.
        let names = (data.arrayValue ?? [data]).map { $0.stringValue }
        if names == ["UNDERLINE"] { return true }
        return names == ["NONE"] ? false : nil
    }

    private static func isRuby(_ component: IRComponent) -> Bool { display(component) == "RUBY" }

    /// The declared `display` keyword, last declaration first.
    private static func display(_ component: IRComponent) -> String? {
        component.properties.last { $0.type == "Display" }?.data.stringValue
    }

    /// Says why a ruby box keeps the stacked path (repo rule: no silent fallthrough).
    private static func refuse(_ reason: String) -> Line? {
        _ = PropertyTracker.logOnce(key: "ruby:\(reason)", message: "ruby laid out as blocks: \(reason)")
        return nil
    }

    /// What a base or a reading may declare: its role, and `nowrap`, which a
    /// one-line row satisfies.
    private static let leafTypes: Set<String> = ["Display", "WhiteSpace"]

    /// The decoration longhands that restyle the line.
    private static let decorationTypes: Set<String> = [
        "TextDecorationStyle", "TextDecorationColor", "TextDecorationThickness",
        "TextUnderlineOffset", "TextUnderlinePosition",
    ]

    // See `readingSize` and `readingRise`.
    private static let minLogicalPx: CGFloat = 9
    private static let emAscent: CGFloat = 0.88
    private static let emDescent: CGFloat = 0.12
}
