//
//  InsideMarkerText.swift
//  StyleEngine/lists — wave 58 (lane L15, U11). An `inside` marker in front of plain
//  text is part of that text. TWIN of InsideMarkerText.kt; the web runtime's
//  `inlineMarkerText` (ListStyleTypeApplier.ts) is the same rule.
//
//  css-lists-3 §3.5: the marker is the item's first inline box, so it shares the line,
//  the line breaks and the word spaces of the text. The marker row gave the text a box of
//  its own: a second line started after the marker instead of at the item's edge, and the
//  space after `Ժ.` was a fixed 4px where a 25px font has 7
//  (WPT css-counter-styles/armenian/css3-counter-styles-007 and its family).
//

import Foundation

enum InsideMarkerText {

    /// The styles whose markers are `::marker` digits.
    private static let decimal: Set<String> = ["DECIMAL", "DECIMAL_LEADING_ZERO"]

    /// `item` with its baked marker written in front of its text, or nil when the marker
    /// row must stay: generated content or a child box needs it.
    ///
    /// - Parameters:
    ///   - type: the item's resolved counter style, as the row would draw it.
    ///   - listProperties: the list's merged properties, for the inherited
    ///     `list-style-type`.
    ///   - sticks: the item sticks (wave 63): also `1.`, in the digits of the text, and also in front of phrases, boxes on
    ///     the line and `<br>`. The row draws the number beside the item's ground, and the numbers it passes over would be
    ///     seen there.
    static func join(position: ListMarkerPosition?, type: ListMarkerType, item: IRComponent,
                     listProperties: [IRProperty], sticks: Bool = false) -> IRComponent? {
        guard position == .inside, let meta = item.meta,
              let marker = meta.markerText, !marker.allSatisfy(\.isWhitespace),
              (meta.decorations ?? []).isEmpty else { return nil }
        let children = item.children ?? [], runs = meta.runs ?? []
        let phrases = sticks && !runs.isEmpty && !children.isEmpty
            && children.allSatisfy { BlockMarginRun.isInline($0, MarginCollapse.rawDisplayKeyword($0)) }
        let text = item.text ?? ""
        guard phrases || !text.allSatisfy(\.isWhitespace) else { return nil }
        // Wave 59: empty boxes that only make the line taller stay behind the text.
        let struts = LineStrut.followsOneText(item)
        guard struts || phrases || children.isEmpty && runs.isEmpty else { return nil }
        switch item.pseudos {
        case .none, .some(.null): break
        case .some(.object(let bag)) where bag.isEmpty: break
        default: return nil
        }
        // The row paints a disc, circle or square as a shape in a box of its own width;
        // InsideMarkerFirstLine hands its bullet on as a baked marker.
        if ListMarkerSymbol.shape(for: type, markerText: marker) != nil { return nil }
        // A `<string>` marker carries its own spaces: the one added below would be extra.
        if type == .custom { return nil }
        // The marker is a box that isolates its direction (css-lists-3 §3.1.1); one string
        // cannot, and `١. ١` would change places.
        if (marker + text).unicodeScalars.contains(where: isRightToLeft) { return nil }
        // `::marker` digits have equal width (§2.2, ListMarkerDigits); text digits do not.
        if !sticks, marker.contains(where: { $0.isASCII && $0.isNumber }) {
            let declared = item.properties.last { $0.type == "ListStyleType" }
                ?? listProperties.last { $0.type == "ListStyleType" }
            guard let keyword = declared.flatMap({ ValueExtractors.extractKeyword($0.data) }),
                  !decimal.contains(ValueExtractors.normalize(keyword)) else { return nil }
        }
        let prefix = marker + separator(after: marker)
        // The marker is spent: neither the tag nor `display: list-item` may make another.
        let own = item.properties.map { property -> IRProperty in
            guard property.type == "Display" else { return property }
            return IRProperty(type: "Display", data: .string("BLOCK"))
        }
        // The bold and slanted words stand behind the marker now.
        let spent = TextRanges.moved(meta, behind: prefix)?.with {
            $0.sourceTag = nil
            $0.markerText = nil
            if phrases, runs[0].child != nil {
                $0.runs = [IRRun(text: prefix)] + runs
            } else if struts || phrases {
                $0.runs = [IRRun(text: prefix + (runs[0].text ?? ""))] + runs.dropFirst()
            }
        }
        return IRComponent(id: item.id, name: item.name, properties: own,
                           selectors: item.selectors, media: item.media,
                           children: struts || phrases ? item.children : nil, slot: item.slot, text: prefix + text, pseudos: nil,
                           meta: spent, variables: item.variables)
    }

    /// What stands between the marker and the text. The bake cut the space of the suffix
    /// off; `、` (the suffix of the cjk-decimal family, css-counter-styles-3 §6.2) never had
    /// one. Wave 58 (L37): such a marker is joined too, now that IdeographBreaks breaks the
    /// run between ideographs; in its own box it left the text a column one or two
    /// characters wide (cjk-earthly-branch/css3-counter-styles-202).
    static func separator(after marker: String) -> String {
        marker.hasSuffix("\u{3001}") ? "" : " "
    }

    /// Hebrew, Arabic and their neighbours, by block like the Kotlin twin. The bidi class
    /// would let the persian digits `۱` through: they are EN, but stand in right-to-left text.
    private static func isRightToLeft(_ scalar: Unicode.Scalar) -> Bool {
        switch scalar.value {
        case 0x0590...0x08FF, 0xFB1D...0xFDFF, 0xFE70...0xFEFF, 0x10800...0x10FFF, 0x1E800...0x1EFFF:
            return true
        default:
            return false
        }
    }
}
