//
//  FixedFirstInScroller.swift
//  StyleEngine/layout/position — wave 58 (lane L1).
//
//  A `fixed` box without insets as the first child of a positioned scroller.
//
//  The page contains it, so the scroller does not clip it (CSS 2.1 §11.1.1), but
//  without insets the page lift leaves it where it is, and there it was cut
//  (css-position/position-fixed-scroll-nested-fixed: 100 px of a 200 px green
//  area). As the first child it stands at the scroller's content corner. So it
//  becomes the root right after the scroller, with the scroller's `top` and
//  `left`, or its static position, and the scroller's margin added to its own.
//  Twin: Compose FixedFirstInScroller.kt.
//

import CoreGraphics

enum FixedFirstInScroller {

    static func rewrite(_ roots: [IRComponent]) -> [IRComponent] {
        roots.flatMap { splitOff($0) ?? [$0] }
    }

    private static func splitOff(_ scroller: IRComponent) -> [IRComponent]? {
        guard ["ABSOLUTE", "FIXED"].contains(keyword(scroller, "Position") ?? ""), clips(scroller),
              (scroller.text ?? "").isEmpty, scroller.pseudos == nil,
              // A border or a padding moves the corner; a transform would contain the box (css-transforms-1 §3).
              scroller.properties.allSatisfy({ scrollerTypes.contains($0.type) || $0.type.hasPrefix("Background") }),
              let box = scroller.children?.first,
              keyword(box, "Position") == "FIXED", !FixedHoist.hasAnyInset(box),
              !InlineTagShrinkToFit.isInlineLevel(box),
              !box.properties.contains(where: { $0.type == "ZIndex" }) else { return nil }
        let rest = Array((scroller.children ?? []).dropFirst())
        // It now paints after the scroller's whole content, which is only right over plain flow.
        guard rest.allSatisfy(PaintAfterLift.isPlainFlow) else { return nil }

        var properties = box.properties.filter { $0.type != "MarginTop" && $0.type != "MarginLeft" }
        for side in ["MarginTop", "MarginLeft"] {
            guard let outer = px(scroller, side), let own = px(box, side) else { return nil }
            properties.append(IRProperty(type: side, data: .object(["px": .double(Double(outer + own))])))
        }
        properties += scroller.properties.filter { $0.type == "Top" || $0.type == "Left" }
        return [scroller.withChildren(rest.isEmpty ? nil : rest), box.withProperties(properties)]
    }

    private static let scrollerTypes: Set<String> = [
        "Position", "Top", "Left", "Width", "Height", "OverflowX", "OverflowY",
        "MarginTop", "MarginRight", "MarginBottom", "MarginLeft",
    ]

    private static func clips(_ c: IRComponent) -> Bool {
        ["OverflowX", "OverflowY"].allSatisfy { (keyword(c, $0) ?? "VISIBLE") != "VISIBLE" }
    }

    /// 0 when not declared, nil when it is no px length.
    private static func px(_ c: IRComponent, _ type: String) -> CGFloat? {
        guard let data = c.properties.last(where: { $0.type == type })?.data else { return 0 }
        guard case .object = data else { return nil }
        return ValueExtractors.extractPx(data)
    }

    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        c.properties.last { $0.type == type }?.data.stringValue?.uppercased()
    }
}
