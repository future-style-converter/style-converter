//
//  ComputedLengthsOfStates.swift
//  Renderer — wave 61. The declarations of a box that are not its base style: states
//  (`:hover`), media blocks and generated boxes. ComputedLengths hands them the font
//  size that applies to them.
//
//  A state or media block without a font of its own has the box's. With one it counts
//  from its own, and so do the em, ch and lh of the base style while the block holds: it
//  takes those declarations along, in its pixels. The boxes below count from the font
//  without the block until the renderer knows that it holds (LengthsInForce). A generated box has the CSS text of its
//  declarations and counts from its own font, whose em is the box's (css-pseudo-4 §4).
//
//  Twin: core/renderer/ComputedLengthsOfStates.kt on Compose.
//

import Foundation

enum ComputedLengthsOfStates {

    /// - Parameters:
    ///   - written: the base style before it had pixels.
    ///   - above: what a font size counts from.
    ///   - basesIn: what the lengths count from while a block with these declarations holds.
    static func resolved(_ box: IRComponent, written: [IRProperty], _ bases: LengthText.Bases, _ above: LengthText.Bases,
                         basesIn: @escaping ([IRProperty]) -> LengthText.Bases) -> IRComponent {
        let blocks = box.blocks
        let pseudos = box.pseudos.map { generated($0, bases) }
        guard !blocks.isEmpty || pseudos != box.pseudos else { return box }
        let inPixels = { (list: [IRProperty]) -> [IRProperty] in
            guard changesFont(list) else { return list.map { ComputedLengths.withPixels($0, bases) } }
            let own = basesIn(list)
            let declared = Set(list.map(\.type))
            let moved = written.filter { !declared.contains($0.type) }.map { ($0, ComputedLengths.withPixels($0, own)) }
                .filter { $1 != ComputedLengths.withPixels($0, bases) }.map(\.1)
            return moved + ComputedLine.resolved(list, own, above).map { ComputedLengths.withPixels(ComputedLengths.stepped($0, above), own) }
        }
        return IRComponent(id: box.id, name: box.name, properties: box.properties, selectors: box.selectors, media: box.media,
                           children: box.children, slot: box.slot, text: box.text, pseudos: pseudos, meta: box.meta,
                           variables: box.variables).withBlocks(blocks.map(inPixels))
    }

    private static func changesFont(_ block: [IRProperty]) -> Bool { block.contains { $0.type == "FontSize" || FontUnits.types.contains($0.type) } }

    /// Declarations that count from something else or say no length.
    private static let kept: Set<String> = ["font-size", "font", "font-family", "line-height", "content", "quotes"]

    private static func generated(_ pseudos: IRValue, _ bases: LengthText.Bases) -> IRValue {
        guard case .object(let roles) = pseudos else { return pseudos }
        return .object(Dictionary(uniqueKeysWithValues: roles.map { role, bucket in (role, generated(role, bucket, bases)) }))
    }

    private static func generated(_ role: String, _ bucket: IRValue, _ bases: LengthText.Bases) -> IRValue {
        guard case .object(var fields) = bucket, case .object(let written)? = fields["properties"] else { return bucket }
        let ownNames = written.compactMapValues(\.stringValue).filter { $0.key.hasPrefix("--") }
        var bases = bases
        bases.variables = VariableStore.merge(inherited: bases.variables, own: ownNames)
        // The em of a custom property counts from the box that uses it: it goes in first.
        var declared = written.mapValues { value -> IRValue in
            guard let text = value.stringValue, text.contains("var(") else { return value }
            return VarSubstitutor.substitute(text, store: bases.variables).map { .string($0) } ?? value
        }
        // The number of a list keeps the font its own readers know.
        if role != "marker" { declared = GeneratedFont.withLonghands(declared, bases) }
        let own = GeneratedFont.bases(declared.compactMapValues(\.stringValue), bases)
        var out = declared
        // No reader of a generated box knows the units of a font or math in these two.
        if let size = declared["font-size"]?.stringValue, let px = own.em, GeneratedFont.isBeyondReaders(size) { out["font-size"] = .string(LengthText.written(px)) }
        if let line = declared["line-height"]?.stringValue, GeneratedFont.isBeyondReaders(line) {
            var parents = own
            parents.font = own.font?.onLineHeight(in: bases.font)
            if let px = LengthText.evaluated(line, parents, percent: own.em) { out["line-height"] = .string(LengthText.written(px)) }
        }
        for (name, value) in declared where !kept.contains(name) && !name.hasPrefix("--") {
            if let text = value.stringValue { out[name] = .string(LengthText.inPixels(text, own)) }
        }
        fields["properties"] = .object(out)
        return .object(fields)
    }
}
