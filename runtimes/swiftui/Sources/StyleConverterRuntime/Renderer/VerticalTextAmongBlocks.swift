//
//  VerticalTextAmongBlocks.swift
//  Renderer — wave 58 (lane L5, U7): text beside a block child in a vertical
//  container.
//
//  CSS 2.1 §9.2.1.1: text next to a block box stands in an anonymous block box.
//  In a vertical writing mode the blocks stack along the HORIZONTAL axis
//  (css-writing-modes-4 §6), so "vertical", <div>horizontal</div> and "text" in
//  a `sideways-lr` box stand side by side. The runtime stacked them downwards,
//  because the vertical block flow refuses a container with its own text
//  (css-text-decor/text-decoration-inset-orthogonal-block-001).
//
//  How: the text entries become anonymous children, once, and
//  `VerticalBlockFlowLayout` places all of them. A line of the container still
//  runs under each of them (css-text-decor-3 §2.1, DecorationPropagation); its
//  `text-decoration-inset` is not applied then, and that is logged.
//  Compose twin: core/renderer/VerticalTextAmongBlocks.kt.
//

import SwiftUI

enum VerticalTextAmongBlocks {

    /// Id suffix of an anonymous block that holds one text entry.
    static let textMark = "#vblock-text"

    /// `component` as a flow of blocks, or nil when it is not vertical text
    /// beside block children. `effective` = its merged properties.
    static func rewrite(_ component: IRComponent, effective: [IRProperty]) -> IRComponent? {
        guard let runs = component.meta?.runs, !runs.isEmpty, component.pseudos == nil,
              let children = component.children, !children.isEmpty,
              component.text?.isEmpty == false,
              component.meta?.sourceTag?.lowercased() != "li",
              WritingModeExtractor.extract(from: effective)?.isVertical == true,
              // rtl starts the lines at the other end: not modelled here.
              keyword("Direction", effective) != "RTL",
              ["", "BLOCK", "FLOW_ROOT", "INLINE_BLOCK"].contains(keyword("Display", component.properties)),
              // Every child is an in-flow block, and the text keeps no written spaces.
              !TextAmongBlocks.preservesSpaces(effective),
              children.allSatisfy(isInFlowBlock) else { return nil }
        var parts: [IRComponent] = []
        var used = 0
        for (i, run) in runs.enumerated() {
            if let key = run.child {
                guard let child = children.first(where: { $0.name == key || $0.id == key }),
                      !parts.contains(where: { $0.id == child.id }) else { return nil }
                parts.append(child)
                used += 1
                continue
            }
            // White space beside a block makes no box (§9.2.2.1).
            let text = (run.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
            if !text.isEmpty { parts.append(block(component, i, text, first: parts.isEmpty)) }
        }
        guard used == children.count, parts.count > used else { return nil }
        let old = component.meta
        if old?.decorations?.contains(where: { $0.inset != nil }) == true {
            PropertyTracker.logOnce(key: "vertical-text-among-blocks-inset",
                                    message: "text-decoration-inset beside a block child is not applied")
        }
        // No `runs` and no `text`: the children are the whole content now.
        let meta = IRMeta(sourceTag: old?.sourceTag, role: old?.role, attrs: old?.attrs,
                          decorations: old?.decorations, markerText: old?.markerText, lang: old?.lang)
        return IRComponent(id: component.id, name: component.name, properties: component.properties,
                           selectors: component.selectors, media: component.media, children: parts,
                           slot: component.slot, text: nil, pseudos: nil, meta: meta,
                           variables: component.variables)
    }

    /// True for a container `rewrite` made: its flow is the vertical one.
    static func isRewritten(_ component: IRComponent) -> Bool {
        component.children?.contains { $0.id.contains(textMark) } == true
    }

    private static func block(_ host: IRComponent, _ index: Int, _ text: String, first: Bool) -> IRComponent {
        // `text-indent` is for the first line of the container (css-text-3 §7.1).
        let none = IRProperty(type: "TextIndent", data: .object(["type": .string("length"), "px": .double(0)]))
        let suffix = "\(textMark)\(index)"
        return IRComponent(id: host.id + suffix, name: host.name + suffix, properties: first ? [] : [none],
                           selectors: nil, media: nil, children: nil, slot: nil, text: text,
                           pseudos: nil, meta: nil)
    }

    private static func isInFlowBlock(_ child: IRComponent) -> Bool {
        TextAmongBlocks.isInFlowBlock(child) && child.meta?.role != "line-break"
            && !["ABSOLUTE", "FIXED"].contains(keyword("Position", child.properties))
            && ["", "NONE"].contains(keyword("Float", child.properties))
    }

    private static func keyword(_ type: String, _ properties: [IRProperty]) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == type }?.data))
    }
}
