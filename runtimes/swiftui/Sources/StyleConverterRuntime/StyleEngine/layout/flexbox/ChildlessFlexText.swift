//
//  ChildlessFlexText.swift
//  StyleEngine/layout/flexbox — wave 56 (lane L15, unit U5): the cross-axis
//  place of the text a flex container holds DIRECTLY.
//
//  THE DEFECT. `<div style="display:flex; align-items:center; height:50px">
//  rgb() contains none</div>` has no element children, so the renderer took
//  the "empty container" path and put the text at the top. That path exists
//  for the harness's own placeholder label, which is not CSS content; real
//  text is: css-flexbox-1 §4 wraps each run of text directly inside a flex
//  container in an anonymous flex ITEM, and §8.3 `align-items` places it
//  (css-images/gradient/gradient-analogous-missing-components-004, where the
//  reference centres the line in each of five 50px boxes).
//
//  SCOPE. WPT capture only: on the dark stage the web harness itself demotes
//  a childless flex box to `display: block` with its text at the top
//  (fixtures/visual-test-controls Flex_AlignCenter), and parity there wins.
//  Row direction only, where the cross axis is the vertical one, and only
//  with a definite height — an auto-height line has no free space, and an
//  infinite max-height frame would then grab the ancestor's. Wave 64: or with
//  the height of the row or grid area that stretches the box.
//
//  Twin: ChildlessFlexText.kt. That one needs no height: a box as high as its
//  text has no free space there, while a frame here would take the ancestor's.
//

import SwiftUI

enum ChildlessFlexText {
    /// The cross-axis placement of `component`'s own text as a leading-edge
    /// SwiftUI alignment, or nil when the box keeps the frozen top-left
    /// placement (every start-like alignment, every box not modelled here).
    ///   - effective: the inheritance-merged list (`writing-mode` inherits).
    ///   - isStretched: a row or a grid gives the box its height (§9.4 step 11).
    static func crossPlace(_ component: IRComponent, effective: [IRProperty], isStretched: Bool = false) -> Alignment? {
        // Text, and nothing but text: element children are real flex items
        // and already go through CSSFlexLayout.
        guard let text = component.text, !text.isEmpty,
              (component.children ?? []).isEmpty else { return nil }
        // Last declaration wins, the order the cascade leaves in the list.
        func last(_ type: String) -> IRValue? {
            effective.last(where: { $0.type == type })?.data
        }
        func keyword(_ type: String) -> String {
            ValueExtractors.normalize(ValueExtractors.extractKeyword(last(type)))
        }
        // Vertical flows swap the flex axes (css-flexbox-1 §5.1): not
        // modelled. The empty string is `normalize`'s "not declared".
        guard ["", "HORIZONTAL_TB"].contains(keyword("WritingMode")) else { return nil }
        guard ["FLEX", "INLINE_FLEX"].contains(keyword("Display")) else { return nil }
        // A column's cross axis is horizontal — not this unit's axis.
        guard ["", "ROW", "ROW_REVERSE"].contains(keyword("FlexDirection")) else { return nil }
        // A wrapping container spreads its lines by align-content first (§8.4).
        guard ["", "NOWRAP"].contains(keyword("FlexWrap")) else { return nil }
        // §8.3 needs free space on the line: a definite height.
        // Wave 60: or a least height the line does not fill.
        guard isStretched || ["Height", "MinHeight"].contains(where: { if case .exact = extractLength(last($0)) { return true } else { return false } })
        else { return nil }
        switch keyword("AlignItems") {
        case "CENTER": return .leading
        case "FLEX_END", "END", "SELF_END": return .bottomLeading
        // start / stretch / baseline put a single line at the top.
        default: return nil
        }
    }
}
