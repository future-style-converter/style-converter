//
//  UADeclaredControlLead.swift
//  StyleEngine/widgets — wave 58 (lane L29, U2).
//
//  The line space of a lone control that carries its used size.
//
//  A lone control stands on a line box (UAWidgetBlockLine). The mount hook adds
//  that space as padding INSIDE the control's box, which a declared height leaves
//  no room for, so css-ui/appearance-progress-bar-002 (a <progress> baked with
//  `width 160px; height 16px`) sat 3px too high. The space belongs outside the box
//  and outside its margins, which the parent has already collapsed.
//
//  Only a control at its NATURAL height, since the line metrics are those of the
//  natural box, and only one that is inline-level on the wire: a flex or grid
//  item is blockified (css-display-3 §2.7) and stands on no line.
//  Twin: UADeclaredControlLead.kt.
//

import CoreGraphics
import Foundation

enum UADeclaredControlLead {

    /// The space to put around `component`, or nil when it stands on no line.
    static func of(_ component: IRComponent) -> UAWidgetBlockLine.Lead? {
        guard let height = px(component, "Height"),
              let spec = UAWidgetsResolve.resolve(component: component, properties: component.properties)
        else { return nil }
        // A label's width does not change the height, so no font is needed.
        let natural = UAWidgetsGeometry.intrinsicSize(spec: spec, measure: { _ in 0 }).h
        guard height == Double(natural), keyword(component, "BoxSizing") == "BORDER_BOX" else { return nil }
        guard keyword(component, "Display")?.hasPrefix("INLINE") == true else { return nil }
        let position = keyword(component, "Position")
        if position == "ABSOLUTE" || position == "FIXED" { return nil }
        if let float = keyword(component, "Float"), float != "NONE" { return nil }
        if component.properties.contains(where: { $0.type == "VerticalAlign" }) { return nil }
        return UAWidgetsResolve.blockLead(component: component, properties: component.properties,
                                          heightIsNatural: true)
    }

    private static func px(_ c: IRComponent, _ type: String) -> Double? {
        guard let data = c.properties.last(where: { $0.type == type })?.data,
              case .exact(let px) = extractLength(data) else { return nil }
        return px
    }

    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        c.properties.last(where: { $0.type == type })
            .flatMap { ValueExtractors.extractKeyword($0.data) }.map { ValueExtractors.normalize($0) }
    }
}
