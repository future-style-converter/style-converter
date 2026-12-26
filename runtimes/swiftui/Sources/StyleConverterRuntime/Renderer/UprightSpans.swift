//
//  UprightSpans.swift
//  Renderer — wave 59 (lane L5, U2): `<span style="text-orientation: upright">`
//  in a line.
//
//  The property turns the glyphs of a `vertical-*` line only; in a horizontal
//  and in a `sideways-*` line it does nothing (css-writing-modes-4 §5.1). The
//  runtime folds inline children into their line when it knows all they declare,
//  and it did not know this one: css-writing-modes/direction-upright-001 stood
//  as a tower of one-letter blocks. Here the line is made whole:
//   - horizontal and sideways: the spans are plain text, and a `<br>` ends a line;
//   - vertical: nothing to do but to name them; `VerticalBoxLine` places each
//     span as one upright atom.
//  A `<bdo>` that holds the whole line of its box is that line. It overrides the
//  direction of every letter (css-writing-modes-4 §2.4.2), which the text says
//  with the control characters made for it (UAX #9 §2.2): the whole of a horizontal
//  or sideways line, each word of a vertical one, whose words are placed one by one.
//  Not modelled: a `<bdo dir=rtl>` in a vertical line; it keeps its boxes (logged).
//  Compose twin: core/renderer/UprightSpans.kt.
//

import Foundation

enum UprightSpans {

    private static let overrideLtr = "\u{202D}"
    private static let overrideRtl = "\u{202E}"
    private static let endOverride = "\u{202C}"

    /// `component` with its spans in its line, or nil when it has none (also for
    /// a component this made). `inherited`: what its parent hands down.
    static func resolve(_ component: IRComponent, inherited: [IRProperty]) -> IRComponent? {
        guard let children = component.children, !children.isEmpty else { return nil }
        let used = inherited + component.properties
        let bdo = children.count == 1 && holdsTheLine(component, children[0], used: used) ? children[0] : nil
        let line = bdo.map { component.withContent(text: $0.text, children: $0.children, runs: $0.meta?.runs) }
            ?? component
        let mode = keyword(used, "WritingMode")
        // A `<br>` alone keeps its own path, but no sideways one knows it.
        guard isLine(line) || (mode.hasPrefix("SIDEWAYS") && isText(line)) else { return nil }
        let rtl = keyword(used, "Direction") == "RTL"
        if mode == "VERTICAL_RL" || mode == "VERTICAL_LR" {
            if bdo == nil { return nil }
            // A vertical rtl line orders whole words, which an override would break up.
            if rtl {
                PropertyTracker.logOnce(key: "UprightSpans:bdo-rtl-in-a-vertical-line",
                                        message: "a <bdo dir=rtl> in a vertical line keeps its boxes")
                return nil
            }
            let runs = line.meta?.runs?.map { IRRun(text: $0.text.map(ltrWords), child: $0.child) }
            return line.withContent(text: line.text.map(ltrWords), children: line.children, runs: runs)
        }
        let spans = line.children ?? []
        let parts = (line.meta?.runs ?? []).map { run -> String in
            guard let key = run.child, let child = spans.first(where: { $0.name == key || $0.id == key }) else {
                return run.text ?? ""
            }
            return isLineBreak(child) ? "\n" : child.text ?? ""
        }
        // White space collapses and is dropped around a break (css-text-3 §4.1).
        let lines = parts.joined().components(separatedBy: "\n").map { line in
            line.split(whereSeparator: { $0 == " " || $0 == "\t" || $0 == "\r" }).joined(separator: " ")
        }
        let start = rtl ? overrideRtl : overrideLtr
        let painted = bdo == nil ? lines : lines.map { start + $0 + endOverride }
        let text = line.withContent(text: painted.joined(separator: "\n"), children: nil, runs: nil)
        return rtl ? text.withProperties(text.properties.map(startAligned)) : text
    }

    /// `text` with every right-to-left word in a left-to-right override of its
    /// own. The upright spans need none: their letters read down as written.
    private static func ltrWords(_ text: String) -> String {
        var out = ""
        var word = ""
        // What is drawn as one piece: a word, or a part of it up to a soft hyphen.
        func end() {
            // One letter alone has no order.
            let turned = word.unicodeScalars.count > 1 && VerticalLineBidi.hasRightToLeft(word)
            out += turned ? overrideLtr + word + endOverride : word
            word = ""
        }
        for scalar in text.unicodeScalars {
            switch scalar {
            case " ", "\t", "\n", "\r", "\u{0C}", "\u{AD}":
                end()
                out.unicodeScalars.append(scalar)
            default: word.unicodeScalars.append(scalar)
            }
        }
        end()
        return out
    }

    /// `text-align: right` is the START of an rtl line; the label takes it for
    /// its end (TextAlignExtractor), which only shows when a line is shorter.
    private static func startAligned(_ p: IRProperty) -> IRProperty {
        guard p.type == "TextAlign", keyword([p], "TextAlign") == "RIGHT" else { return p }
        return IRProperty(type: "TextAlign", data: .string("START"))
    }

    /// An inline element of text whose only word is `text-orientation: upright`.
    static func isSpan(_ child: IRComponent) -> Bool {
        guard child.meta?.sourceTag?.lowercased() == "span", (child.children ?? []).isEmpty,
              let text = child.text, !text.allSatisfy(\.isWhitespace), child.meta?.runs == nil else { return false }
        return isPlain(child) && !child.properties.isEmpty
            && child.properties.allSatisfy { $0.type == "TextOrientation" }
            && keyword(child.properties, "TextOrientation") == "UPRIGHT"
    }

    /// A box or `<bdo>` whose whole content is one paragraph of text with such spans.
    static func isLine(_ box: IRComponent) -> Bool {
        isText(box) && (box.children ?? []).contains(where: isSpan)
    }

    /// Text, such spans and forced line breaks, nothing else.
    private static func isText(_ box: IRComponent) -> Bool {
        guard let runs = box.meta?.runs, let children = box.children, isPlain(box), !children.isEmpty,
              children.allSatisfy({ isSpan($0) || isLineBreak($0) }) else { return false }
        // Every child is in the line exactly once.
        let named = runs.compactMap(\.child)
        return named.count == children.count
            && children.allSatisfy { named.contains($0.name) || named.contains($0.id) }
    }

    /// Is `box` text whose lines are known: such a paragraph, one with line breaks
    /// alone, or the first through a `<bdo>` around it? (For the floats.)
    static func fillsBox(_ box: IRComponent, used: [IRProperty]) -> Bool {
        if isText(box) { return true }
        guard let children = box.children, children.count == 1 else { return false }
        return holdsTheLine(box, children[0], used: used) && isLine(children[0])
    }

    /// Is `child` a `<bdo>` that is all of `box` and has its direction?
    private static func holdsTheLine(_ box: IRComponent, _ child: IRComponent, used: [IRProperty]) -> Bool {
        guard child.meta?.sourceTag?.lowercased() == "bdo", (box.text ?? "").allSatisfy(\.isWhitespace),
              box.meta?.runs == nil, isPlain(box), isPlain(child),
              child.properties.allSatisfy({ $0.type == "Direction" }) else { return false }
        return (keyword(child.properties, "Direction") == "RTL") == (keyword(used, "Direction") == "RTL")
    }

    private static func isPlain(_ box: IRComponent) -> Bool {
        let bare = box.pseudos == nil || box.pseudos?.objectValue?.isEmpty == true
        return bare && (box.meta?.decorations ?? []).isEmpty && (box.meta?.textStyles ?? []).isEmpty
    }

    private static func isLineBreak(_ child: IRComponent) -> Bool {
        child.meta?.role == "line-break" && (child.children ?? []).isEmpty && (child.text ?? "").isEmpty
    }

    private static func keyword(_ properties: [IRProperty], _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == type }?.data))
    }
}
