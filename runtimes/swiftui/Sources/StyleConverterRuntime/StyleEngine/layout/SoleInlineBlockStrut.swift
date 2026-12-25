//
//  SoleInlineBlockStrut.swift
//  StyleEngine/layout — wave 56 (lane L15, unit U4): a lone, empty
//  inline-block still stands on a LINE, so its parent is one line box tall.
//
//  THE DEFECT. `<div style="background:green; padding:1em"><span style=
//  "display:inline-block; width:1em; height:1em"></span></div>` was 48px tall
//  (16 + 16 + 16) where Chrome paints 52: CSS 2.1 §10.8.1 puts a "strut" with
//  the block's own font metrics on every line, and an empty inline-block sits
//  with its bottom edge ON the baseline, so the strut's 4px descent hangs
//  below it (selectors/has-style-sharing-001 and -002). InlineAtomFlow
//  already models that line, but only for runs of two or more atoms.
//
//  THE GATE is narrow on purpose. The missing 4px are only judged by a parent
//  that PAINTS its own background; around an unpainted parent the frozen
//  stacks were calibrated without the strut. And the strut pins (16/4) hold
//  only for the default 16px font and undeclared line-height.
//
//  Twin: SoleInlineBlockStrut.kt (same gate, same answers).
//

import Foundation

enum SoleInlineBlockStrut {
    /// The one-member run the inline-atom layout packs, or nil when the
    /// container keeps the plain VStack.
    static func segments(_ container: IRComponent,
                         effective: [IRProperty]) -> [InlineAtomFlow.Segment]? {
        spec(container, effective: effective) == nil
            ? nil : [InlineAtomFlow.Segment(indices: [0], isRun: true)]
    }

    /// The atom geometry of `container`'s only child, or nil when the shape
    /// is not "a painted auto-height block around one empty inline-block".
    ///   - effective: the inheritance-merged list (`font-size`,
    ///     `line-height` and `writing-mode` arrive from ancestors).
    static func spec(_ container: IRComponent,
                     effective: [IRProperty]) -> UAWidgetIntrinsics.AtomSpec? {
        guard let children = container.children, children.count == 1 else { return nil }
        // Own text would share the line and set its own metrics.
        guard (container.text ?? "").isEmpty, (container.meta?.runs ?? []).isEmpty,
              isPaintedAutoHeightBlock(effective), isEmptyInlineBlock(children[0]) else { return nil }
        // Measured size on both axes (the child's lengths may be in em);
        // descent 0 = an empty inline-block's bottom margin edge IS its
        // baseline (CSS 2.1 §10.8.1).
        return UAWidgetIntrinsics.AtomSpec(fixedWpx: nil, fixedHpx: nil, descentPx: 0.0)
    }

    /// The parent half of the gate.
    private static func isPaintedAutoHeightBlock(_ props: [IRProperty]) -> Bool {
        // Block containers only: a flex/grid parent blockifies the child
        // (css-flexbox-1 §4), so it has no line box at all.
        guard [nil, "BLOCK", "FLOW_ROOT"].contains(keyword(props, "Display")) else { return false }
        // The strut hangs below on the vertical axis only in horizontal flow.
        guard [nil, "HORIZONTAL_TB"].contains(keyword(props, "WritingMode")) else { return false }
        // A declared height hides the line box; `all` resets the metrics.
        let refusing: Set<String> = ["Height", "BlockSize", "LineHeight", "All"]
        guard !props.contains(where: { refusing.contains($0.type) }) else { return false }
        // The 16/4 strut pins are solved for the 16px default font.
        if let size = props.last(where: { $0.type == "FontSize" })?.data,
           extractLength(size) != .exact(px: 16) { return false }
        // The parent's own paint is what the missing pixels are judged by.
        guard let srgb = props.last(where: { $0.type == "BackgroundColor" })?.data["srgb"],
              case .object = srgb else { return false }
        // A missing alpha channel means opaque (css-color-4 §4.1).
        return (srgb["a"]?.doubleValue ?? 1) > 0
    }

    /// The child half: in flow, declared size, no content, on the baseline.
    private static func isEmptyInlineBlock(_ child: IRComponent) -> Bool {
        let props = child.properties
        // Content of its own moves the baseline to its last line (§10.8.1).
        guard (child.text ?? "").isEmpty, (child.meta?.runs ?? []).isEmpty,
              (child.children ?? []).isEmpty else { return false }
        return keyword(props, "Display") == "INLINE_BLOCK"
            // Both axes declared: an auto axis of an empty box is 0 ink.
            && props.contains { $0.type == "Width" } && props.contains { $0.type == "Height" }
            // Out-of-flow boxes and floats generate no line (§9.2.2.1).
            && !["ABSOLUTE", "FIXED"].contains(keyword(props, "Position"))
            && [nil, "NONE"].contains(keyword(props, "Float"))
            // Any other alignment takes the box off the baseline.
            && !props.contains { $0.type == "VerticalAlign" && keyword(props, "VerticalAlign") != "BASELINE" }
    }

    /// The LAST declaration of `type` as a normalised keyword, or nil.
    private static func keyword(_ props: [IRProperty], _ type: String) -> String? {
        guard let data = props.last(where: { $0.type == type })?.data,
              let raw = ValueExtractors.extractKeyword(data) else { return nil }
        return ValueExtractors.normalize(raw)
    }
}
