//
//  ControlOnLine.swift
//  StyleEngine/typography/inline — wave 60 (a-control-stands-too-high-in-its-sentence).
//
//  Where a native control stands on a line of text. The table of UAWidgetIntrinsics was solved for
//  rows of controls, where only the differences between them count; beside words the baseline
//  itself counts (CSS 2.1 §10.8.1). Read off Chrome in a 13px and a 16px sentence:
//    - a check box and a radio button have no line inside: their bottom border edge stands on the
//      baseline, and `margin: 3px 3px 3px 4px` is around them (HTML §15.5.12, Chrome's sheet);
//    - the words of a drop-down stand 5px above its lower edge.
//

import SwiftUI

enum ControlOnLine {

    private static func isMark(_ kind: UAWidgetIntrinsics.Kind) -> Bool { kind == .checkbox || kind == .radio }

    private static func px(_ child: IRComponent, _ types: String...) -> CGFloat? {
        child.properties.last { types.contains($0.type) }.map { CGFloat(ValueExtractors.extractPx($0.data) ?? 0) }
    }

    /// The browser's margins of the control, without the sides the author set.
    static func margins(_ kind: UAWidgetIntrinsics.Kind, _ child: IRComponent) -> EdgeInsets {
        let left = px(child, "MarginLeft", "MarginInlineStart"), right = px(child, "MarginRight", "MarginInlineEnd")
        if isMark(kind) {
            return EdgeInsets(top: px(child, "MarginTop", "MarginBlockStart") == nil ? 3 : 0, leading: left == nil ? 4 : 0,
                              bottom: px(child, "MarginBottom", "MarginBlockEnd") == nil ? 3 : 0, trailing: right == nil ? 3 : 0)
        }
        let spec = UAWidgetIntrinsics.spec(kind)
        return EdgeInsets(top: 0, leading: left == nil ? CGFloat(spec.marginStartPx) : 0,
                          bottom: 0, trailing: right == nil ? CGFloat(spec.marginEndPx) : 0)
    }

    /// How far the margin box reaches below the baseline.
    static func descent(_ kind: UAWidgetIntrinsics.Kind, _ child: IRComponent) -> CGFloat {
        let below = px(child, "MarginBottom", "MarginBlockEnd")
        if isMark(kind) { return below ?? 3 }
        return (kind == .select ? 5 : CGFloat(UAWidgetIntrinsics.spec(kind).descentPx)) + (below ?? 0)
    }

    /// The same for a control the runtime draws itself on a line of boxes (BoxLine); nil for every other box. A mark
    /// has no margins there and ends on the baseline.
    static func below(_ kind: UAWidgetIntrinsics.Kind, _ child: IRComponent) -> CGFloat? {
        guard !isMark(kind), UAWidgetsResolve.resolve(component: child, properties: child.properties) != nil else { return nil }
        return descent(kind, child)
    }
}
