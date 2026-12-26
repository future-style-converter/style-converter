//
//  OutOfFlowAfterLine.swift
//  StyleEngine/layout/position — wave 59 (lane L8, U1).
//
//  Absolute boxes and a float that come after the text of a page-level box.
//
//  The renderer stacks the runs of a box that also holds other boxes, so the
//  white space between two out-of-flow boxes became a line, a float after text
//  started under the text, and the two natives disagreed about the absolute box.
//  The rules:
//   - an absolute box without insets stands where it would stand in the flow
//     (CSS 2.1 §10.6.4). A block-level one ends the line and stands below it; an
//     inline one after a `<br>` starts the next line. That line begins at the left
//     content edge: the padding of an inline host is on its first line only (§8.6);
//   - a line that holds only collapsible white space has no height (§9.4.2);
//   - a float moves up to the top of the line it is met on when it fits beside
//     the text already there, and the line is shortened (§9.5.1);
//   - positioned boxes are painted over floats (Appendix E).
//
//  A page-level box is not a containing block here, so these boxes become roots
//  of their own, still at their static position: the float in front of its host,
//  the absolute boxes behind it. CSS2/abspos/between-float-and-text and CSS2/
//  abspos/hypothetical-inline-alone-on-second-line. Twin: Compose OutOfFlowAfterLine.kt.
//

import Foundation

enum OutOfFlowAfterLine {

    static func rewrite(_ roots: [IRComponent]) -> [IRComponent] {
        // The page's own text settings reach every root; the measures below do not read them.
        let body = roots.first { $0.meta?.role == "body-root" }
        if body?.properties.contains(where: { pageText.contains($0.type) }) == true { return roots }
        var out: [IRComponent] = []
        for (i, host) in roots.enumerated() {
            // What follows would stand beside a float that hangs below its host; that is not modelled.
            let last = roots[(i + 1)...].allSatisfy(isAbsolute)
            let open = i == 0 || (px(roots[i - 1], "MarginBottom") ?? 0) >= 0
            out += split(host, floatAllowed: last && open) ?? [host]
        }
        return out
    }

    private static func split(_ host: IRComponent, floatAllowed: Bool) -> [IRComponent]? {
        guard let runs = host.meta?.runs, let kids = host.children else { return nil }
        let inline = InlineTagShrinkToFit.isInlineLevel(host)
        let tag = host.meta?.sourceTag
        guard host.meta?.role != "body-root", plain(host), inline || tag == nil || tag == "div",
              host.properties.allSatisfy({ hostTypes.contains($0.type) || InheritedText.inheritedTypes.contains($0.type) }),
              known(host, ["MarginTop", "MarginLeft", "PaddingLeft"]),
              only(host, "WritingMode", ["HORIZONTAL_TB"]), only(host, "Direction", ["LTR"]),
              only(host, "Display", ["BLOCK", "INLINE"]), only(host, "WhiteSpace", ["NORMAL"]) else { return nil }

        // Text, then perhaps one forced break, then only out-of-flow boxes and white space.
        var text = ""
        var broken = false
        var found: [IRComponent] = []
        for run in runs {
            if let words = run.text {
                if found.isEmpty && !broken { text += words } else if !blank(words) { return nil }
                continue
            }
            guard let kid = kids.first(where: { $0.name == run.child || $0.id == run.child }) else { return nil }
            if kid.meta?.sourceTag == "br", !broken, found.isEmpty {
                broken = true
            } else if isAbsolute(kid) || floats(kid) {
                found.append(kid)
            } else { return nil }
        }
        guard !blank(text), !found.isEmpty, found.count + (broken ? 1 : 0) == kids.count else { return nil }

        var before: [IRComponent] = [], after: [IRComponent] = []
        let margin: CGFloat = inline ? 0 : px(host, "MarginLeft") ?? 0
        let padding: CGFloat = inline ? 0 : px(host, "PaddingLeft") ?? 0
        let edge = margin + padding
        var indent: CGFloat = 0
        for box in found {
            guard plain(box) else { return nil }
            if floats(box) {
                guard floatAllowed, !broken, before.isEmpty, !inline, let width = floatWidth(box) else { return nil }
                indent = width
                // The place must be free beside the text on the smallest page, and no positive margin collapses.
                let top = px(host, "MarginTop") ?? 0
                let sized = host.properties.contains { $0.type == "FontSize" }
                guard let em = sized ? px(host, "FontSize") : 16, top <= 0 else { return nil }
                let used = edge + indent + CGFloat(text.count) * em
                guard used <= px(host, "Width") ?? smallestPage else { return nil }
                var lifted = box.properties.filter { $0.type != "Float" }
                lifted.append(IRProperty(type: "Position", data: .string("ABSOLUTE")))
                guard let root = moved(box.withProperties(lifted), host, left: edge, top: top) else { return nil }
                before.append(root)
            } else {
                guard keyword(box, "Position") == "ABSOLUTE", !FixedHoist.hasAnyInset(box) else { return nil }
                // An inline one on the line of the text stands behind the last letter: not known here.
                if InlineTagShrinkToFit.isInlineLevel(box) {
                    guard broken, only(host, "TextAlign", ["START", "LEFT"]) else { return nil }
                }
                guard let root = moved(box, host, left: edge, top: 0) else { return nil }
                after.append(root)
            }
        }
        while let end = text.last, spaces.contains(end) { text.removeLast() }
        var line = host.withContent(text: text, children: nil, runs: nil)
        if indent != 0 {
            // §9.5: the line starts at the right edge of the float; it is one line, so an indent says it.
            guard !host.properties.contains(where: { $0.type == "TextIndent" }) else { return nil }
            line = line.withProperties(host.properties + [pixels("TextIndent", indent)])
        }
        return before + [line] + after
    }

    /// `box` as a root: the edge of its host added to its margins, and what it inherited from it.
    private static func moved(_ box: IRComponent, _ host: IRComponent, left: CGFloat, top: CGFloat) -> IRComponent? {
        // `auto` is 0 here (§10.3.7); a percentage or an em needs the layout.
        guard known(box, ["MarginTop", "MarginLeft"]) else { return nil }
        let marginTop = (px(box, "MarginTop") ?? 0) + top
        let marginLeft = (px(box, "MarginLeft") ?? 0) + left
        var own = box.properties.filter { $0.type != "MarginTop" && $0.type != "MarginLeft" }
        own.append(pixels("MarginTop", marginTop))
        own.append(pixels("MarginLeft", marginLeft))
        let inherited = InheritedText.inheritable(from: host.properties)
        return IRComponent(
            id: box.id, name: box.name, properties: InheritedText.merge(own: own, inherited: inherited),
            selectors: box.selectors, media: box.media, children: box.children, slot: nil,
            text: box.text, pseudos: box.pseudos, meta: box.meta, variables: box.variables)
    }

    /// The margin box of an empty px-sized left float, or nil for any other.
    private static func floatWidth(_ box: IRComponent) -> CGFloat? {
        guard keyword(box, "Float") == "LEFT", (box.children ?? []).isEmpty, blank(box.text ?? ""),
              box.properties.allSatisfy({ floatTypes.contains($0.type) }),
              box.properties.allSatisfy({ !$0.type.hasPrefix("Margin") || px(box, $0.type) != nil }),
              px(box, "Height") != nil, let width = px(box, "Width") else { return nil }
        return width + (px(box, "MarginLeft") ?? 0) + (px(box, "MarginRight") ?? 0)
    }

    /// Nothing conditional or generated: those are read after this rewrite.
    private static func plain(_ c: IRComponent) -> Bool {
        (c.selectors ?? []).isEmpty && (c.media ?? []).isEmpty && c.pseudos == nil && c.meta?.markerText == nil
    }

    private static func isAbsolute(_ c: IRComponent) -> Bool {
        let position = keyword(c, "Position")
        return position == "ABSOLUTE" || position == "FIXED"
    }

    private static func floats(_ c: IRComponent) -> Bool { !isAbsolute(c) && !only(c, "Float", ["NONE"]) }

    /// Collapsible white space only; a no-break space is a letter (css-text-3 §4.1.1).
    private static func blank(_ s: String) -> Bool { s.allSatisfy(spaces.contains) }

    private static func pixels(_ type: String, _ v: CGFloat) -> IRProperty {
        IRProperty(type: type, data: .object(["type": .string("length"), "px": .double(Double(v))]))
    }

    /// Every declared one of `types` is a px length or `auto`.
    private static func known(_ c: IRComponent, _ types: [String]) -> Bool {
        types.allSatisfy { type in
            !c.properties.contains { $0.type == type } || px(c, type) != nil || keyword(c, type) == "AUTO"
        }
    }

    private static func px(_ c: IRComponent, _ type: String) -> CGFloat? {
        guard case .object(let o)? = c.properties.last(where: { $0.type == type })?.data,
              o["type"]?.stringValue != "percentage", let v = o["px"]?.doubleValue else { return nil }
        return CGFloat(v)
    }

    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        ValueExtractors.extractKeyword(c.properties.last { $0.type == type }?.data)?
            .uppercased().replacingOccurrences(of: "-", with: "_")
    }

    /// Undeclared, or one of `values`.
    private static func only(_ c: IRComponent, _ type: String, _ values: Set<String>) -> Bool {
        keyword(c, type).map(values.contains) ?? true
    }

    /// The narrowest phone in use, in CSS px: a float and a text that fit here fit on every page.
    private static let smallestPage: CGFloat = 320
    private static let spaces: Set<Character> = [" ", "\t", "\n", "\r"]
    private static let pageText: Set<String> = ["FontSize", "WritingMode", "Direction", "WhiteSpace", "TextAlign", "TextIndent"]
    /// What a host may declare besides inherited properties: nothing that moves the end of its last line.
    private static let hostTypes: Set<String> = ["Display", "Width", "BackgroundColor", "MarginTop", "MarginLeft", "PaddingLeft"]
    private static let floatTypes: Set<String> = [
        "Float", "Display", "Width", "Height", "BackgroundColor", "MarginTop", "MarginRight", "MarginBottom", "MarginLeft",
    ]
}
