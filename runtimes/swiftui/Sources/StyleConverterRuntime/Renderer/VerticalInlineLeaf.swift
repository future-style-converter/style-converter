//
//  VerticalInlineLeaf.swift
//  StyleConverterRuntime/Renderer — wave 56: which children of a vertical
//  container are bare text on ONE line, and so must not be stacked as blocks.
//
//  Compose twin: core/renderer/VerticalInlineLeaf.kt, rule for rule.
//

/// The per-child half of the text-only-leaves guard of `verticalBlockFlowZ2`.
enum VerticalInlineLeaf {
    /// True for a childless text box the document gives no `display`: the
    /// producer writes an inline text box that way (the options of a
    /// select-appearance-none-vertical list).
    static func isInline(_ child: IRComponent) -> Bool {
        // A box with children is a container, not a run.
        guard child.children?.isEmpty ?? true, !(child.text ?? "").isEmpty else { return false }
        // The UA sheet makes an `<li>` a `list-item`, which is block-level
        // (HTML §15.3.7, css-display-3 §2.1), so a vertical list puts its items
        // side by side (css-writing-modes-4 §6). Taken for inline text, each
        // item went one box height further down, onto the next box.
        if child.meta?.sourceTag?.lowercased() == "li" { return false }
        // An authored display is judged by the caller's own keyword test.
        return !child.properties.contains { $0.type == "Display" }
    }
}
