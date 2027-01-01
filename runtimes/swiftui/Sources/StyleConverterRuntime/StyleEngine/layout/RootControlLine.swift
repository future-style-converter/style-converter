//
//  RootControlLine.swift
//  StyleEngine/layout — wave-58 lane L29 (U4).
//
//  Form controls that are children of <body> share a line. Twin of Compose's
//  layout/RootControlLine.kt; the web harness lets Chrome's own body do this.
//
//  WHY: the extractor makes the children of <body> SIBLING ROOTS, and the canvas
//  stacks roots one below the other. Controls are inline-blocks (HTML §15.5), so
//  CSS 2.1 §9.2.1.1 puts neighbours into one anonymous block with one line box:
//  css-position/overlay/overlay-button-appearance has its two buttons side by
//  side, the natives drew them as a column. Inside a parent the runtime packs
//  such a line already (InlineAtomFlow), so the rewrite only supplies the parent
//  — as RootFloatForest does for floats. A lone control stays a root: its line
//  box comes from UAWidgetBlockLine.
//

import Foundation

public enum RootControlLine {

    /// `roots` with every run of ≥2 visible controls in one anonymous block;
    /// `roots` itself when there is none.
    public static func rewrite(_ roots: [IRComponent]) -> [IRComponent] {
        guard roots.filter(isControl).count >= 2, bodyFlowsInLines(roots) else { return roots }
        var out: [IRComponent] = []
        var i = 0
        while i < roots.count {
            let run = Array(roots[i...].prefix(while: isControl))
            // `<input type=hidden>` is `display: none`: no box, no line.
            let visible = run.filter { !isHidden($0) }
            if visible.count >= 2 { out.append(block(visible)) } else { out += run }
            i += run.count
            if run.isEmpty {
                out.append(roots[i])
                i += 1
            }
        }
        return out
    }

    /// Is the body a horizontal block container with the page's own line height?
    /// A flex or grid body blockifies its items (css-display-3 §2.7), and the
    /// packer's line metrics are those of the default 20px line.
    private static func bodyFlowsInLines(_ roots: [IRComponent]) -> Bool {
        guard let body = roots.first(where: { $0.meta?.role == "body-root" }) else { return true }
        let display = keyword(body, "Display") ?? "BLOCK"
        let mode = keyword(body, "WritingMode") ?? "HORIZONTAL_TB"
        guard display == "BLOCK" || display == "FLOW_ROOT", mode == "HORIZONTAL_TB" else { return false }
        return !body.properties.contains { $0.type == "LineHeight" }
    }

    private static func kind(_ c: IRComponent) -> UAWidgetsGeometry.Kind? {
        UAWidgetsResolve.kindFor(tag: c.meta?.sourceTag?.lowercased(), attrs: c.meta?.attrs)
    }

    /// A control in flow at its default inline level.
    private static func isControl(_ c: IRComponent) -> Bool {
        guard kind(c) != nil else { return false }
        let position = keyword(c, "Position")
        if position == "ABSOLUTE" || position == "FIXED" { return false }
        guard (keyword(c, "Float") ?? "NONE") == "NONE" else { return false }
        return (keyword(c, "Display") ?? "INLINE").hasPrefix("INLINE")
    }

    private static func isHidden(_ c: IRComponent) -> Bool { kind(c) == .hidden }

    /// The anonymous block box: no properties and no slot (a root).
    private static func block(_ kids: [IRComponent]) -> IRComponent {
        IRComponent(id: kids[0].id + "#line", name: kids[0].name + "#line", properties: [],
                    selectors: nil, media: nil, children: kids, slot: nil,
                    text: nil, pseudos: nil, meta: nil).made
    }

    /// SHOUTY keyword of the LAST `type` wire (the cascade's winner), nil when absent.
    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        c.properties.last(where: { $0.type == type })
            .flatMap { ValueExtractors.extractKeyword($0.data) }.map { ValueExtractors.normalize($0) }
    }
}
