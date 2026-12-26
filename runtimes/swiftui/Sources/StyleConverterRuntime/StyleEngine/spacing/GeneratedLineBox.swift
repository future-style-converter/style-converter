//
//  GeneratedLineBox.swift
//  StyleEngine/spacing - wave 57, lane L9 (U5): content that gives a box a
//  line without being on the wire as its text or children: a list item's
//  marker and ::before / ::after text. A line box between two margins keeps
//  them apart (CSS 2.1 8.3.1), so NestedHoistChain has to see it: a list of
//  items that hold nothing but their marker (css-counter-styles/
//  counter-style-at-rule/access-from-shadow-dom) looked like an empty box, and
//  its 16px browser margins were thrown away.
//
//  Twin: runtimes/compose/.../runtime/spacing/GeneratedLineBox.kt.
//

// trimmingCharacters.
import Foundation

enum GeneratedLineBox {

    /// Does `c`, a child of `parent`, hold a line made of a marker or
    /// generated text?
    static func isIn(_ c: IRComponent, parent: IRComponent?) -> Bool {
        paintsMarker(c, parent: parent) || hasInFlowText(c, "before") || hasInFlowText(c, "after")
    }

    /// The renderer's own marker decision: a baked string, else the list's style.
    private static func paintsMarker(_ c: IRComponent, parent: IRComponent?) -> Bool {
        // The extractor bakes a marker only where the browser generated one.
        if c.meta?.markerText?.isEmpty == false { return true }
        // Only an `<li>` that is still a list item gets one from its list.
        guard c.meta?.sourceTag?.lowercased() == "li",
              !ListItemMarkerGate.displayTakesMarkerAway(c.properties) else { return false }
        // Nil: the parent is no list container. "": `list-style-type: none`.
        guard let config = ListMarkerResolver.resolve(
            parentTag: parent?.meta?.sourceTag,
            parentProperties: parent?.properties ?? [],
            childProperties: c.properties) else { return false }
        return !ListMarkerText.marker(index: 0, config: config).isEmpty
    }

    /// A baked pseudo text that is part of the flow (floats and abspos boxes
    /// are not).
    private static func hasInFlowText(_ c: IRComponent, _ which: String) -> Bool {
        guard case .object(let bucket)? = c.pseudos?[which],
              bucket["_text"]?.stringValue?.isEmpty == false else { return false }
        // The bucket carries raw CSS declarations, not typed ones.
        guard case .object(let css)? = bucket["properties"] else { return true }
        func value(_ name: String) -> String? {
            css[name]?.stringValue?.trimmingCharacters(in: .whitespaces).lowercased()
        }
        // Each of these takes the generated box out of the flow.
        if value("display") == "none" { return false }
        if ["absolute", "fixed"].contains(value("position") ?? "") { return false }
        return (value("float") ?? "none") == "none"
    }
}
