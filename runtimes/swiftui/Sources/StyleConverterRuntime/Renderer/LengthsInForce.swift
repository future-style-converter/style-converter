//
//  LengthsInForce.swift
//  Renderer — wave 61. Lengths under a state or media block that changes the font.
//
//  ComputedLengths turns em, ch and lh into pixels before anybody knows which states and
//  media blocks hold. That is right for the base style. While a block holds that changes
//  the font (`@media … { font-size: 14px }`, `:hover { … }`), the box and everything below
//  it count from that font (css-values-4 §6.1.1, css-cascade-4 §4.4). So the pass writes
//  down what stood there before (WrittenLengths), only below a box with such a block, and
//  the renderer asks here once the blocks are known: the same pass runs again with the font
//  in force. Without such a block, or while none holds, the box is handed on as it is.
//
//  A declaration that a later rewrite changed is not put back: it keeps the pixels of the
//  base style. So does a generated box that a rewrite made a child.
//
//  Twin: core/renderer/LengthsInForce.kt on Compose.
//

import Foundation

/// What a box said before its lengths became pixels. Not on the wire; two are the same when they are one object.
final class WrittenLengths: Equatable {

    /// What stands there now and what stood there.
    struct Swap<Value: Equatable> {
        let now: Value
        let was: Value
        func before(_ value: Value) -> Value { value == now ? was : value }
    }

    /// What the box gets from its parent; only on a box that has a block that changes the font.
    let around: ComputedLengths.Around?
    private let properties: [Swap<IRProperty>]
    let blocks: Swap<[[IRProperty]]>
    let pseudos: Swap<IRValue?>

    init(around: ComputedLengths.Around?, properties: [Swap<IRProperty>], blocks: Swap<[[IRProperty]]>, pseudos: Swap<IRValue?>) {
        self.around = around
        self.properties = properties
        self.blocks = blocks
        self.pseudos = pseudos
    }

    func before(_ now: IRProperty) -> IRProperty { properties.first { $0.now == now }?.was ?? now }

    static func == (a: WrittenLengths, b: WrittenLengths) -> Bool { a === b }
}

enum LengthsInForce {

    /// `box` while the blocks that `holding` names hold: with the lengths of the font in force, also below it.
    static func of(_ box: IRComponent, holding: (IRComponent) -> [[IRProperty]]) -> IRComponent {
        guard let around = box.meta?.written?.around else { return box }
        let before = asWritten(box)
        let block = holding(before).flatMap { $0 }
        return changesFont(box, block) ? ComputedLengths.walk(before, around, holding: block) : box
    }

    /// Has `box` a block that changes what lengths count from?
    static func isNeeded(_ box: IRComponent) -> Bool { box.blocks.contains { changesFont(box, $0) } }

    /// `done` is `box` after the pass; it remembers what `box` said, or what `box` remembered.
    static func remembering(_ box: IRComponent, _ done: IRComponent, _ around: ComputedLengths.Around) -> IRComponent {
        let old = box.meta?.written
        let changed = zip(done.properties, box.properties).compactMap { now, stood -> WrittenLengths.Swap<IRProperty>? in
            let was = old?.before(stood) ?? stood
            return now == was ? nil : .init(now: now, was: was)
        }
        let written = WrittenLengths(around: isNeeded(box) ? around : nil, properties: changed,
                                     blocks: .init(now: done.blocks, was: old?.blocks.before(box.blocks) ?? box.blocks),
                                     pseudos: .init(now: done.pseudos, was: old.map { $0.pseudos.before(box.pseudos) } ?? box.pseudos))
        return done.withMeta { $0.written = written }
    }

    private static func asWritten(_ box: IRComponent) -> IRComponent {
        let kids = box.children?.map(asWritten)
        guard let old = box.meta?.written else { return box.withChildren(kids) }
        return IRComponent(id: box.id, name: box.name, properties: box.properties.map(old.before), selectors: box.selectors, media: box.media,
                           children: kids, slot: box.slot, text: box.text, pseudos: old.pseudos.before(box.pseudos), meta: box.meta,
                           variables: box.variables)
            .withBlocks(old.blocks.before(box.blocks))
    }

    /// The font, its line, or the width that `cqw` counts from (css-contain-3).
    private static func changesFont(_ box: IRComponent, _ block: [IRProperty]) -> Bool {
        if block.contains(where: { $0.type == "FontSize" || FontUnits.types.contains($0.type) }) { return true }
        return block.contains { ComputedLengths.ofContainer.contains($0.type) }
            && (box.properties + block).contains { $0.type == "ContainerType" }
    }
}

extension IRComponent {

    /// The declarations of its states, then of its media blocks.
    var blocks: [[IRProperty]] { (selectors ?? []).map(\.properties) + (media ?? []).map(\.properties) }

    /// Copy with other declarations in `blocks`, one list for each.
    func withBlocks(_ lists: [[IRProperty]]) -> IRComponent {
        guard !lists.isEmpty else { return self }
        let states = selectors.map { list in zip(list, lists).map { IRSelector(condition: $0.condition, properties: $1) } }
        let queries = media.map { list in zip(list, lists.dropFirst(selectors?.count ?? 0)).map { IRMedia(query: $0.query, properties: $1) } }
        return IRComponent(id: id, name: name, properties: properties, selectors: states, media: queries, children: children,
                           slot: slot, text: text, pseudos: pseudos, meta: meta, variables: variables)
    }
}

/// The box in force, kept while neither the box nor what holds changes.
final class InForceOnce {
    struct Key: Equatable {
        let written: WrittenLengths
        let children: Int
        let state: ComponentState
        let surface: MediaQueryEvaluator.Environment
    }
    private var key: Key?
    private var value: IRComponent?

    func value(for key: Key, _ make: () -> IRComponent) -> IRComponent {
        if key == self.key, let value { return value }
        let made = make()
        self.key = key
        value = made
        return made
    }
}
