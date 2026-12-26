//
//  FixedTableTracks.swift
//  Wave 57 (lane L10, U1) — the tracks of a `table-layout: fixed` table that is
//  larger than its content (CSS 2.1 §17.5.2.1, §17.5.3).
//
//  The runtimes size a row and a cell from the content alone. A fixed table
//  with a definite box gives that box away instead: without column widths the
//  columns share the width equally (§17.5.2.1 rule 3), and when the table is
//  taller than its rows the extra height goes to the rows (§17.5.3;
//  css-tables-3 §3.9.2 hands it out in proportion to the rows' own heights).
//  css-contain/contain-content-004 is that table: 206x206, spacing 2, 2x2
//  cells of one line. Its cells were 20 px high and as wide as their text, so
//  the picture was a mostly empty blue square.
//
//  The used track sizes are written onto the cells as ordinary border-box
//  sizes, so the table tracks draw them without a second size channel. Equal
//  row heights are only right for rows of equal content, so everything but a
//  cell of one line (one word, own or in a text-level tag) keeps the frozen
//  layout: two words could wrap in a narrow column, and nothing here measures
//  text. So does a table too low for a line in every row, which grows in the
//  browser.
//
//  LIMIT: the line is the reference page's 20 px; a larger font is not looked
//  at. Capture-gated by the caller. Twin of the Compose FixedTableTracks.kt.
//

import Foundation

enum FixedTableTracks {

    /// The used border-box size of every cell, in px.
    struct Cell: Equatable {
        let widthPx: Double     // §17.5.2.1 rule 3: an equal share
        let heightPx: Double    // §17.5.3: an equal share
    }

    /// Tags whose box is text on the cell's one line, never a block of its own.
    private static let textTags: Set<String> =
        ["span", "b", "i", "em", "strong", "a", "code", "small"]

    /// Bands of the table box: they would come off its size, which nothing here models.
    private static let bands: [String] = ["Top", "Right", "Bottom", "Left"]
        .flatMap { ["Border\($0)Width", "Padding\($0)"] }

    /// A size already on a row or cell wins over the shared one, so its table is left alone.
    private static let sizes: Set<String> = [
        "Width", "Height", "MinWidth", "MinHeight", "MaxWidth", "MaxHeight",
        "InlineSize", "BlockSize", "MinInlineSize", "MinBlockSize", "WritingMode",
    ]

    /// The value of `type` on `c` (last one wins, as in the cascade).
    private static func value(_ c: IRComponent, _ type: String) -> IRValue? {
        c.properties.last(where: { $0.type == type })?.data
    }

    /// An enum value in the wire's upper-case, underscore spelling ("" = absent).
    private static func keyword(_ c: IRComponent, _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(value(c, type)))
    }

    /// A definite pixel length, or nil (absent, %, auto …).
    private static func px(_ c: IRComponent, _ type: String) -> Double? {
        ValueExtractors.extractPx(value(c, type)).map(Double.init)
    }

    /// Declared display first, HTML tag second: the reading of the whole table path.
    private static func role(_ c: IRComponent) -> TableBoxTree.Role {
        TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag)
    }

    /// Does this box carry a size of its own?
    private static func isSized(_ c: IRComponent) -> Bool {
        c.properties.contains { sizes.contains($0.type) }
    }

    /// Is the text of `c` one word or none, so without a break point: ASCII
    /// letters and digits, or white space alone? Runs mix text and boxes: not
    /// looked into.
    private static func isOneWord(_ c: IRComponent) -> Bool {
        guard c.meta?.runs == nil else { return false }
        let word = (c.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        return word.allSatisfy { $0.isASCII && ($0.isLetter || $0.isNumber) }
    }

    /// One line of text: the cell's own, or one text-level child.
    private static func isOneLine(_ cell: IRComponent) -> Bool {
        guard isOneWord(cell) else { return false }
        // Out-of-flow boxes (§9.3) add nothing to the cell's height.
        let kids = (cell.children ?? []).filter { !ComponentRenderer.isOutOfFlow($0) }
        guard let kid = kids.first else { return true }                          // own word or nothing
        return kids.count == 1
            && (cell.text ?? "").allSatisfy(\.isWhitespace)
            && textTags.contains(kid.meta?.sourceTag ?? "")
            && isOneWord(kid)
            && (kid.children ?? []).isEmpty
            && ["", "INLINE"].contains(keyword(kid, "Display"))
    }

    /// The table's rows through its row groups, or nil when something else is in there.
    private static func rowsIn(_ table: IRComponent) -> [IRComponent]? {
        let rows: [IRComponent] = (table.children ?? []).flatMap { kid -> [IRComponent] in
            role(kid) == .rowGroup && !isSized(kid) ? (kid.children ?? []) : [kid]
        }
        // A caption, a column box or an out-of-flow box changes the sums: declined.
        return !rows.isEmpty && rows.allSatisfy { role($0) == .row } ? rows : nil
    }

    /// The size every cell of `table` gets, or nil when the table is not of the modelled kind.
    static func cell(of table: IRComponent) -> Cell? {
        // The cheap, rare test first: nearly no box declares a fixed layout.
        guard keyword(table, "TableLayout") == "FIXED", role(table) == .table,
              let width = px(table, "Width"),                                    // auto width: §17.5.2.2, not this
              let height = px(table, "Height"),                                  // auto height: the content decides
              ["", "HORIZONTAL_TB"].contains(keyword(table, "WritingMode")),
              !bands.contains(where: { (px(table, $0) ?? 0) > 0 }),
              // nil = the collapsing model, whose lines lie on shared borders instead.
              let spacing = TableSeparatedTracks.usedSpacing(properties: table.properties,
                                                             sourceTag: table.meta?.sourceTag),
              let rows = rowsIn(table) else { return nil }
        // Unequal rows mean spans or missing cells; both need a real column pass.
        let columns = (rows[0].children ?? []).count
        guard columns > 0, rows.allSatisfy({ ($0.children ?? []).count == columns }),
              !rows.contains(where: isSized) else { return nil }
        let cells = rows.flatMap { $0.children ?? [] }
        guard cells.allSatisfy({ role($0) == .cell && !isSized($0) && isOneLine($0) }) else { return nil }
        // §17.6.1: one spacing before every track and one after the last.
        let gapsX: Double = spacing.horizontalPx * Double(columns + 1)
        let gapsY: Double = spacing.verticalPx * Double(rows.count + 1)
        let share = Cell(widthPx: (width - gapsX) / Double(columns),
                         heightPx: (height - gapsY) / Double(rows.count))
        // A row is never lower than its line (§17.5.3).
        return share.widthPx > 0 && share.heightPx >= UAWidgetIntrinsics.textLineBoxPx ? share : nil
    }

    /// The in-flow children `parent` really lays out: a modelled fixed table's
    /// rows with the used track sizes on their cells, every other list as it is.
    static func childBoxes(of parent: IRComponent, _ flow: [IRComponent]) -> [IRComponent] {
        guard let share = cell(of: parent) else { return flow }
        return flow.map { sized($0, share) }
    }

    /// group → row → cell: `share` written on every cell below `c`.
    private static func sized(_ c: IRComponent, _ share: Cell) -> IRComponent {
        guard role(c) == .cell else {
            return c.withChildren(c.children?.map { sized($0, share) })
        }
        var props = c.properties.filter { $0.type != "BoxSizing" }
        props.append(IRProperty(type: "Width", data: length(share.widthPx)))
        props.append(IRProperty(type: "Height", data: length(share.heightPx)))
        props.append(IRProperty(type: "BoxSizing", data: .string("BORDER_BOX")))  // tracks are outer sizes
        return c.withProperties(props)
    }

    /// One pixel length in the converter's own shape.
    private static func length(_ px: Double) -> IRValue {
        .object(["type": .string("length"), "px": .double(px)])
    }
}
