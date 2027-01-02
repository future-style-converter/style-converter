//
//  IRComposer.swift
//  StyleConverterRuntime
//
//  The iOS COMPOSER for the IR v2 flat Slot & Placement contract
//  (schema/spec/03-children.md): rebuilds the in-memory preview tree
//  from the flat wire list's child→parent `slot` references, so the
//  recursive renderer and the capture harness keep the single composed
//  shape they had under v1.
//
//  Contract points implemented here (spec 03):
//    - Sibling-order rule: children of the same parent keep their
//      relative FLAT-ARRAY order — that order IS the composition order
//      (SwiftUI subview order), and the converter's pre-order flattener
//      makes it identical to the old nested order.
//    - Dangling slot.parent: NOT a decode error — the entry is treated
//      as a ROOT with a composer warning (never a crash, never a
//      dropped component).
//    - Mode B (zero-slot documents): every entry is a root; composition
//      is supplied externally. Zero special-casing needed — the loop
//      below degenerates to the identity.
//    - slot.name is preserved but not yet routed: every slot composes
//      into the single "content" open slot today (multi-slot containers
//      are a v2 reservation, no runtime consumes other names yet).
//
//  Style engines never call this — engines are composition-agnostic by
//  contract; only the document decode (preview path) and future SDUI
//  shells compose.
//

import Foundation

/// Pure flat-list → composed-tree transform. Public so SDUI hosts can
/// re-compose after receiving an external (Mode B) arrangement.
public enum IRComposer {

    /// Compose a flat v2 component list into root trees (children
    /// populated, nil when empty — matching the v1 in-memory shape the
    /// renderer's placeholder branch keys on).
    public static func compose(_ flat: [IRComponent]) -> [IRComponent] { compose(flat, host: FontUnits.Host()) }

    /// `host`: where the tree will be drawn, for the units that count from a font.
    static func compose(_ all: [IRComponent], host: FontUnits.Host) -> [IRComponent] {
        let flat = withoutHiddenInputs(all)
        // Empty documents compose to an empty forest.
        guard !flat.isEmpty else { return [] }
        // The id universe — used to detect dangling parent references.
        let ids = Set(flat.map(\.id))
        // Duplicate ids are a CONVERT-time invariant (IRFlattener errors);
        // a reader encountering one warns loudly but keeps composing so a
        // malformed doc still previews (spec 03: never a crash).
        if ids.count != flat.count {
            warn("duplicate component ids in document — slot references are ambiguous (converter invariant violated)")
        }
        // Bucket child INDICES by parent id, preserving flat-array order
        // (the sibling-order rule). Roots: no slot, dangling parent, or
        // degenerate self-reference.
        var childIndices: [String: [Int]] = [:]
        var rootIndices: [Int] = []
        for (i, c) in flat.enumerated() {
            if let s = c.slot, s.parent != c.id, ids.contains(s.parent) {
                childIndices[s.parent, default: []].append(i)
            } else {
                // Dangling (or self-referencing) slot → root + warning.
                if let s = c.slot {
                    warn("dangling slot.parent '\(s.parent)' on component '\(c.id)' — treating as root")
                }
                rootIndices.append(i)
            }
        }
        // Depth-first build from each root. `visited` guards against
        // reference cycles (impossible from the converter's flattener,
        // possible in hand-authored docs) so recursion always terminates.
        var visited = Set<Int>()
        func build(_ i: Int) -> IRComponent {
            visited.insert(i)
            // Children in flat order, skipping anything already consumed
            // (a cycle member reached twice) — cycle edges are dropped
            // with a warning below when the sweep finds the orphan.
            let kids = (childIndices[flat[i].id] ?? [])
                .filter { !visited.contains($0) }
                .map { build($0) }
            // nil (never []) when empty — version-stable renderer shape.
            // Wave 60 (S2): pseudo-elements without `content` have no box.
            return PseudoWithoutBox.dropped(flat[i]).withChildren(kids.isEmpty ? nil : kids)
        }
        var roots = rootIndices.map { build($0) }
        // Cycle sweep: components unreachable from any root (mutual slot
        // references) get promoted to roots rather than silently dropped.
        for i in flat.indices where !visited.contains(i) {
            warn("slot reference cycle involving component '\(flat[i].id)' — promoting to root")
            roots.append(build(i))
        }
        // Wave 58 (L30): the box-tree rules, then the absolute boxes of plain flex boxes.
        // Wave 59 (L8 U2): between them, flex lines with auto margins in boxes that shrink to fit.
        // Wave 60: first of all, em and rem lengths get their pixels (ComputedLengths). Wave 61: before the
        // rewrites too, which read lengths, and once more behind them for the boxes they made.
        let lengths = { (root: IRComponent) in ComputedLengths.resolved(root, host: host) }
        return roots.map(LegacyNames.applied).map(lengths).map(InheritedSizes.applied).map(TableBorderBox.applied).map(WrittenRuby.applied).map(SkippedContent.applied).map(EmptyCellsHide.applied).map(TablePartLimits.applied).map(PresentationForms.applied).map(FixedBackground.applied).map(GridColumnFlow.applied).map(lengths).map(MathDepthSize.applied).map(ClampBox.applied).map(UASideMargins.applied).map(UAItemMargins.applied).map(ColumnTextAmongBlocks.applied).map(ColumnLists.applied).map(FlowNamedAutoMargins.applied).map(TableSectionOrder.applied).map(ColumnGrounds.applied).map(StyledControl.applied).map(ShownInHidden.applied).map(GridTextItem.applied).map(ComposedTreeRules.applied).map(FlexAutoMarginHug.applied).map(AbsposStaticRehome.applied)
            .map(PseudoSpan.applied)         // wave 60: inline generated boxes with a margin or a colour
            .map(HiddenUnderGround.applied)  // wave 60: boxes under the ground of a panel
            .map(FloatFlowHost.applied)      // wave 60: blocks whose text goes around floats
            .map(HungFloats.marked)          // wave 64: blocks that end before their floats
            .map(DrawnSmallCaps.applied)     // wave 60: small capitals for faces without them
            .map(AnonymousLine.applied)      // wave 60: lines of inline children without text around them
    }

    /// `<input type="hidden">` has no box (HTML §15.3.1: `display: none !important`), and real forms are full of them. The
    /// rows of controls took one for a text field and began 155px further right. Twin: SlotComposer.isHiddenInput.
    private static func isHiddenInput(_ c: IRComponent) -> Bool {
        c.meta?.sourceTag?.lowercased() == "input" && c.meta?.attrs?.type?.lowercased() == "hidden"
    }

    /// `all` without them, and without their places in the line of text around them.
    private static func withoutHiddenInputs(_ all: [IRComponent]) -> [IRComponent] {
        let gone = Set(all.filter(isHiddenInput).flatMap { [$0.id, $0.name] })
        guard !gone.isEmpty else { return all }
        func isGone(_ run: IRRun) -> Bool { run.child.map(gone.contains) ?? false }
        return all.filter { !isHiddenInput($0) }.map { c in
            guard let runs = c.meta?.runs, runs.contains(where: isGone) else { return c }
            return c.withMeta { $0.runs = runs.filter { !isGone($0) } }
        }
    }

    /// Composer warnings go to stderr — same channel as the converter's
    /// deprecation warnings, visible in harness logs without polluting
    /// captured output.
    private static func warn(_ message: String) {
        FileHandle.standardError.write(Data("[IRComposer] WARNING: \(message)\n".utf8))
    }
}
