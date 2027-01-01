//
//  WrittenRuby.swift
//  StyleEngine/typography/ruby — wave 60, round 8.
//
//  A `<ruby>` as people write it: bare text for the bases, an `<rt>` behind each (HTML §4.5.10), and no `display` on the
//  wire. RubyPairs reads boxes with `display: ruby-base` and `ruby-text`; this pass gives the written form the same boxes.
//  Base and reading are one box that no line breaks (css-ruby-1 §3.1), so in a sentence it stands as an inline block.
//
//  Left alone: a styled or nested base or reading. An `<rp>` is only for browsers without ruby (HTML §4.5.12).
//
//  Twin: `written` in RubyPairs.kt on Compose.
//

import Foundation

enum WrittenRuby {

    static func applied(_ root: IRComponent) -> IRComponent { walk(root, isRoot: true, vertical: false) }

    /// Lines that run down the page keep the runtime's own placing: a ruby line is laid out from left to right.
    private static func walk(_ box: IRComponent, isRoot: Bool, vertical outer: Bool) -> IRComponent {
        let mode = box.properties.last { $0.type == "WritingMode" }.flatMap { ValueExtractors.extractKeyword($0.data) }
        let vertical = mode.map { ValueExtractors.normalize($0) != "HORIZONTAL_TB" } ?? outer
        if !vertical, let ruby = boxes(box, display: isRoot ? "BLOCK" : "INLINE_BLOCK") { return ruby }
        guard let children = box.children, !children.isEmpty else { return box }
        return box.withChildren(children.map { walk($0, isRoot: false, vertical: vertical) })
    }

    /// `box` around one ruby box with its bases and readings, or nil when it is not a written ruby.
    static func boxes(_ box: IRComponent, display: String) -> IRComponent? {
        guard box.meta?.sourceTag?.lowercased() == "ruby", let runs = box.meta?.runs, box.pseudos == nil,
              !box.properties.contains(where: { $0.type == "Display" }) else { return nil }
        let readings = (box.children ?? []).filter { $0.meta?.sourceTag?.lowercased() != "rp" }
        guard readings.allSatisfy({ $0.meta?.sourceTag?.lowercased() == "rt" && $0.children?.isEmpty != false && $0.properties.isEmpty })
        else { return nil }
        var parts: [IRComponent] = []
        // A reading stands behind its base; one without a base is not modelled.
        var open = false
        for (i, run) in runs.enumerated() {
            if let text = run.text?.trimmingCharacters(in: .whitespacesAndNewlines), !text.isEmpty {
                parts.append(part("\(box.id)#base\(i)", text, "RUBY_BASE"))
                open = true
            } else if let key = run.child, let reading = readings.first(where: { $0.id == key || $0.name == key }) {
                let text = (reading.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
                guard open, !text.isEmpty else { return nil }
                parts.append(part(reading.id, text, "RUBY_TEXT"))
                open = false
            }
        }
        guard parts.contains(where: { isDisplay($0, "RUBY_TEXT") }) else { return nil }
        let ruby = IRComponent(id: box.id + "#ruby", name: box.name + "#ruby", properties: [shown("RUBY")], selectors: nil, media: nil,
                               children: parts, slot: nil, text: nil, pseudos: nil, meta: IRMeta(lang: box.meta?.lang)).made
        return box.withContent(text: nil, children: [ruby], runs: nil).withProperties(box.properties + [shown(display)])
    }

    private static func shown(_ display: String) -> IRProperty { IRProperty(type: "Display", data: .string(display)) }

    private static func isDisplay(_ c: IRComponent, _ display: String) -> Bool {
        c.properties.contains { $0.type == "Display" && $0.data.stringValue == display }
    }

    private static func part(_ id: String, _ text: String, _ display: String) -> IRComponent {
        IRComponent(id: id, name: id, properties: [shown(display)], selectors: nil, media: nil, children: nil, slot: nil, text: text, pseudos: nil, meta: nil)
    }
}
