//
//  OwnOutsideMarker.swift
//  StyleEngine/lists
//
//  Wave 58 (L9 U5) — the `list-style-position: outside` marker of a box that is
//  a list item by its OWN `display`, not by being an `<li>` in a list.
//  Twin of Compose lists/OwnOutsideMarker.kt (same conditions, same insets).
//
//  css-lists-3 §3.1 gives a ::marker to every list-item box, and `outside` is the
//  initial position (§3.5). Until now only the `inside` half was drawn
//  (ListItemMarkerGate.rendersOwnLeadingMarker): the outside marker needs a slot
//  before the item's border edge, and nothing gave it one. The reference of
//  css-lists/change-list-style-position-002 shows a disc and a `1.` there, that
//  of css-display/display-flow-root-list-item-001 five discs.
//
//  The marker is an overlay on the item's CONTENT box, moved out by its left
//  padding, its left border and the marker's own width. An overlay adds nothing to
//  the item's size, stands inside the item's own font and colour, and is cut off
//  by the item's own clip, as the CSS marker is. Compose hangs the margin box
//  instead, because its layout modifiers cannot read the text style; the resulting
//  places are the same.
//

import SwiftUI

enum OwnOutsideMarker {

    struct Mark: Equatable {
        let text: String
        let type: ListMarkerType
        /// Border and padding before the content box, px.
        let insetStart: CGFloat
        /// The marker stands on the item's first text line, else on its content top.
        let alignsByBaseline: Bool
    }

    /// The marker `component` hangs, or nil when this file has nothing to draw.
    ///
    /// - Parameter properties: the inheritance-merged list (all `list-style-*` inherit).
    static func mark(for component: IRComponent, properties: [IRProperty], rtl: Bool) -> Mark? {
        guard ListItemMarkerGate.hangsOwnMarker(
            sourceTag: component.meta?.sourceTag, properties: properties) else { return nil }
        // `::marker { content: … }`: `none` generates no box (css-lists-3 §3.2); a
        // string would replace the text, which no path here can paint.
        // TODO: paint an authored ::marker content string.
        if case .string(let content)? = component.pseudos?["marker"]?["properties"]?["content"],
           content.trimmingCharacters(in: .whitespaces) != "normal" {
            return content.trimmingCharacters(in: .whitespaces) == "none" ? nil : refused("content")
        }
        // `all` resets what comes before it, and the natives do not apply it, so
        // the `display` read above may not be the used one.
        if component.properties.contains(where: { $0.type == "All" }) { return refused("all") }
        // The item's own clip cuts off everything outside its padding box, marker included.
        if component.properties.contains(where: { overflow.contains($0.type) && !isVisible($0) }) {
            return nil
        }
        // TODO: an out-of-flow item is placed by its insets on another path.
        if ComponentRenderer.isOutOfFlow(component) { return refused("out-of-flow") }
        // Twin of Compose, which must know the border edge: no auto or % margin.
        let side = rtl ? "Right" : "Left"
        for type in ["Margin\(side)", "MarginTop", "PaddingTop"] where px(component, type) == nil {
            return refused(type)
        }
        guard let border = px(component, "Border\(side)Width") else { return refused("Border\(side)Width") }
        guard let padding = px(component, "Padding\(side)") else { return refused("Padding\(side)") }
        return Mark(text: ListItemMarkerGate.ownMarkerText(properties),
                    type: ListItemMarkerGate.ownMarkerConfig(properties).type,
                    insetStart: border + padding,
                    alignsByBaseline: ListMarkerRow.itemExposesTextBaseline(component)
                        && !isMulticol(component))
    }

    /// No marker although CSS has one; `why` names what is not covered here.
    private static func refused(_ why: String) -> Mark? {
        _ = PropertyTracker.logOnce(key: "own-outside-marker:\(why)",
                                    message: "display: list-item — outside marker not drawn: \(why)")
        return nil
    }

    /// Does `component` set up columns (css-multicol-1 §3)? Its first text may be in
    /// a later one (css-anchor-position/anchor-position-multicol-011), and the
    /// marker stands at the top of the first.
    private static func isMulticol(_ component: IRComponent) -> Bool {
        component.properties.contains {
            ($0.type == "ColumnCount" || $0.type == "ColumnWidth")
                && ValueExtractors.extractKeyword($0.data)?.uppercased() != "AUTO"
        }
    }

    /// The last declared px of `type`; 0 when undeclared, nil when it is not a px length.
    private static func px(_ component: IRComponent, _ type: String) -> CGFloat? {
        guard let data = component.properties.last(where: { $0.type == type })?.data else { return 0 }
        return ValueExtractors.extractPx(data)
    }

    private static let overflow: Set<String> = [
        "OverflowX", "OverflowY", "OverflowInline", "OverflowBlock"]

    private static func isVisible(_ p: IRProperty) -> Bool {
        ValueExtractors.extractKeyword(p.data)?.uppercased() == "VISIBLE"
    }
}

/// Paints the mark beside the content box; the identity when there is none.
struct OwnOutsideMarkerOverlay: ViewModifier {
    let component: IRComponent
    let properties: [IRProperty]
    let fontSizePx: CGFloat
    /// The item's line box, so that the marker is centred on the item's first line.
    let lineHeightPx: CGFloat?
    let wptCaptureMode: Bool
    /// The direction the item stands in, as Compose reads it at the same place.
    @Environment(\.layoutDirection) private var layoutDirection

    @ViewBuilder
    func body(content: Content) -> some View {
        if let mark = OwnOutsideMarker.mark(for: component, properties: properties,
                                            rtl: layoutDirection == .rightToLeft) {
            content.overlay(alignment: mark.alignsByBaseline
                ? Alignment(horizontal: .leading, vertical: .firstTextBaseline) : .topLeading) {
                marker(mark)
            }
        } else {
            content
        }
    }

    private func marker(_ mark: OwnOutsideMarker.Mark) -> some View {
        // The stand-in for the suffix's trimmed space (ListMarkerSuffixGap).
        let gap = ListMarkerSuffixGap.points(forMarker: mark.text, isString: mark.type == .custom)
        let out = gap + mark.insetStart
        return Text(ScriptFallbackFonts.annotate(mark.text, enabled: wptCaptureMode, size: fontSizePx))
            .fixedSize(horizontal: true, vertical: true)
            .listMarkerSymbol(type: mark.type, markerText: mark.text,
                              fontSizePx: fontSizePx, hangsOutside: true)
            .frame(height: lineHeightPx, alignment: .leading)
            // The marker's end edge, plus the way out, sits on the content's start edge.
            .alignmentGuide(.leading) { $0.width + out }
    }
}
