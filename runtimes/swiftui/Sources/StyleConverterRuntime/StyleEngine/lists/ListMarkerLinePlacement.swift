//
//  ListMarkerLinePlacement.swift
//  StyleEngine/lists — wave 56 (repair R1): on WHICH LINE does an `inside`
//  marker stand? BYTE-PARALLEL TWIN of Compose's ListMarkerLinePlacement.kt —
//  same rules, same pins.
//
//  css-lists-3 §3.5: with `list-style-position: inside` the ::marker is an
//  inline element at the start of the list item, "as if it were the item's
//  first inline box". So the item's first content decides the line:
//
//   1. The item holds TEXT: marker and text are one line (`sameLinePrefix`).
//      A `display: list-item` box that is not an `<li>` used to paint its
//      marker as a box of its own. Compose stacked that box and the text on
//      top of each other ("marker" over "item", unreadable); SwiftUI put the
//      text one line too low, on top of whatever follows the item.
//   2. The item starts with a BLOCK box: an inline box and a block box cannot
//      share a line, so the marker gets an anonymous line of its own above it
//      (CSS 2.1 §9.2.1.1; `ownsFirstLine`). An `<li>` used to put its marker
//      beside the block, on the block's first line.
//
//  Measured on css-pseudo/first-letter-exclude-block-child-marker: the
//  reference paints "1." / "marker item" / "after" on three lines of 15px,
//  which is also the 45px height the wire gives each `<li>`.
//

import SwiftUI

enum ListMarkerLinePlacement {

    /// `display` values that make a box block-level (css-display-3 §2.1 / §2.4).
    private static let blockLevel: Set<String> = [
        "BLOCK", "FLOW_ROOT", "LIST_ITEM", "FLOW_ROOT_LIST_ITEM", "FLEX", "GRID", "TABLE"]

    /// U+00A0: as wide as a space, and never collapsed or dropped at a line edge.
    private static let nbsp = "\u{00A0}"

    /// Rule 1 for a box that paints its OWN marker (ListItemMarkerGate): the text
    /// to put in front of the item's own text, or "" when the rule does not apply.
    /// The caller must then not paint the marker a second time.
    ///
    /// Stated limit: `disc` / `circle` / `square` are the font's glyph here, not
    /// the painted symbol of ListMarkerSymbol. No scored test has that shape.
    ///
    /// - Parameters:
    ///   - hasChildren: child boxes: the text is then not the item's first line
    ///     for certain, so the marker keeps its own leading line.
    ///   - properties: the item's inheritance-merged list.
    static func sameLinePrefix(sourceTag: String?, text: String?, hasChildren: Bool,
                               properties: [IRProperty]) -> String {
        guard !hasChildren, !isBlank(text) else { return "" }
        // The same gate the leading marker box asks: list-item, not `<li>`,
        // `inside`, and a marker that is not `none`.
        guard ListItemMarkerGate.rendersOwnLeadingMarker(
            sourceTag: sourceTag, properties: properties) else { return "" }
        let marker = ListItemMarkerGate.ownMarkerText(properties)
        // The shape is painted over the room it needs (wave 59).
        if DisclosureTriangle.isPainted(marker, properties: properties) { return DisclosureTriangle.room }
        let isString = ListItemMarkerGate.ownMarkerConfig(properties).type == .custom
        // A counter marker lost its suffix's trailing space on the way here
        // (ListMarkerSuffixGap); a string marker carries its own spaces.
        return ListMarkerSuffixGap.points(forMarker: marker, isString: isString) > 0
            ? marker + nbsp : marker
    }

    /// Rule 2: does `item`'s `inside` marker stand on a line above its content?
    static func ownsFirstLine(position: ListMarkerPosition?, item: IRComponent) -> Bool {
        guard let first = firstBox(position, item), let display = keyword(first, "Display") else { return false }
        return blockLevel.contains(display)
    }

    /// Wave 63, for an item that sticks: also above a `<p>` that says no `display`. Its marker stands beside the ground of
    /// the item else.
    static func startsWithBlock(position: ListMarkerPosition?, item: IRComponent) -> Bool {
        firstBox(position, item).map(InsideMarkerFirstLine.isBlock) ?? false
    }

    private static func firstBox(_ position: ListMarkerPosition?, _ item: IRComponent) -> IRComponent? {
        // An `outside` marker is not part of the item's lines at all.
        guard position == .inside else { return nil }
        // Generated content may put an inline box right after the marker.
        switch item.pseudos {
        case .none, .some(.null): break
        case .some(.object(let bag)) where bag.isEmpty: break
        default: return nil
        }
        return firstContent(item)
    }

    /// The in-flow child box the item's content starts with; nil when it starts
    /// with text, a float (the marker's line runs beside it) or nothing.
    private static func firstContent(_ item: IRComponent) -> IRComponent? {
        let children = item.children ?? []
        // Walked in document order; the first box that is in flow answers.
        var ordered = children
        // `meta.runs` is the document order of text and boxes (spec 03 §4.1).
        if let runs = item.meta?.runs {
            ordered = []
            for run in runs {
                // White space in front of a block makes no line (CSS 2.1 §9.2.2.1).
                if let text = run.text {
                    if isBlank(text) { continue }
                    // Real text ends the walk: only a box BEFORE it can lead.
                    break
                }
                if let child = children.first(where: { $0.name == run.child || $0.id == run.child }) {
                    ordered.append(child)
                }
            }
        } else if !isBlank(item.text) {
            return nil // text leads the children
        }
        let first = ordered.first { !["ABSOLUTE", "FIXED"].contains(keyword($0, "Position") ?? "") }
        guard let first, ["NONE", nil].contains(keyword(first, "Float")) else { return nil }
        return first
    }

    /// nil, empty or white space only.
    private static func isBlank(_ text: String?) -> Bool {
        (text ?? "").allSatisfy(\.isWhitespace)
    }

    /// The last `type` declaration as an UPPER_SNAKE keyword (both wire spellings).
    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        c.properties.last { $0.type == type }
            .flatMap { ValueExtractors.extractKeyword($0.data) }
            .map(ValueExtractors.normalize)
    }
}

/// Rule 2's marker on its way from the list, which knows the item's number, to
/// the item, which owns the line. `itemId` keeps every box further down from
/// painting it again.
struct HandedListMarker: Equatable {
    /// The id of the `<li>` that must paint it.
    let itemId: String
    /// The raw marker string (the symbol painter matches on it).
    let text: String
    /// The string to draw: `text`, bidi-isolated when the item needs it.
    let painted: String
    /// The resolved style, for the painted disc / circle / square.
    let type: ListMarkerType
    /// Colour and weight of the item (css-lists-3 §3.2).
    var ink = MarkerInk()
}

/// The marker the enclosing list handed down, or nil (every other box).
private struct HandedListMarkerKey: EnvironmentKey {
    static let defaultValue: HandedListMarker? = nil
}

extension EnvironmentValues {
    /// See `HandedListMarker`.
    var handedListMarker: HandedListMarker? {
        get { self[HandedListMarkerKey.self] }
        set { self[HandedListMarkerKey.self] = newValue }
    }
}
