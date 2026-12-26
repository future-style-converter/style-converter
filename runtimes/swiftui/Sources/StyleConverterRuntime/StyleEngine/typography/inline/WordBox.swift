// typography/inline — wave 59 (lane L6): an inline-block, inline-flex or
// inline-grid box that holds one word and paints nothing. It stands on the line
// as one piece (CSS 2.1 §9.2.2), and its baseline is its text's
// (css-align-3 §9.1), so it looks exactly like the word itself. The fold refused
// it, and `P<div>AS</div>S` stood on three lines
// (css-display/display-contents-before-after-003).
import Foundation

/// Twin: WordBox.kt, same rules. Pinned by WordBoxTests.
enum WordBox {

    private static let displays: Set<String> = ["INLINE_BLOCK", "INLINE_FLEX", "INLINE_GRID"]

    /// What the box may declare besides its `display`: how it places several
    /// items. One word is one item, and the box is as large as the word.
    private static let placing: Set<String> = [
        "FlexDirection", "FlexWrap", "JustifyContent", "AlignItems", "AlignContent", "RowGap", "ColumnGap"]

    /// `member` as a plain `<span>` with the same word, or nil when it is not such a box.
    static func asSpan(_ member: IRComponent) -> IRComponent? {
        guard let display = member.properties.last(where: { $0.type == "Display" }),
              let name = ValueExtractors.extractKeyword(display.data)?.uppercased(),
              displays.contains(name),
              // A line may break inside a longer text, but not inside the box.
              let text = member.text, isWord(text),
              member.children?.isEmpty != false, member.pseudos == nil,
              member.meta?.runs?.isEmpty != false, member.meta?.decorations?.isEmpty != false,
              member.meta?.markerText == nil,
              member.properties.allSatisfy({ $0.type == "Display" || placing.contains($0.type) })
        else { return nil }
        var meta = member.meta ?? IRMeta()
        meta.sourceTag = "span"
        return IRComponent(id: member.id, name: member.name, properties: [], selectors: member.selectors,
                           media: member.media, children: nil, slot: member.slot, text: text,
                           pseudos: nil, meta: meta, variables: member.variables)
    }

    /// Letters and digits of an alphabet: no line can break inside.
    static func isWord(_ text: String) -> Bool {
        !text.isEmpty && text.unicodeScalars.allSatisfy { s in
            (0x30...0x39).contains(s.value) || (0x41...0x5A).contains(s.value)
                || (0x61...0x7A).contains(s.value) || (0xC0...0x24F).contains(s.value)
        }
    }
}
