//
//  HuggedColumn.swift
//  StyleEngine/layout — wave 60 (centred-title-in-a-box-as-wide-as-its-content).
//
//  The box of contents of an encyclopedia is a `display: table` with a centred title over a
//  list. Such a box is as wide as its widest block (CSS 2.1 §17.5.2), and every block in it is as
//  wide as the box (§10.3.3), so the title stands in the middle of the list. A SwiftUI column gives
//  each view its own width: the title stood at the left edge.
//
//  The column is measured first and then proposed its own width (FitContentWidthLayout), and its
//  texts take what is proposed. Only for a box that needs it: a text that is centred or at the end.
//

import SwiftUI

private struct FillsColumnKey: EnvironmentKey { static let defaultValue = false }

extension EnvironmentValues {
    /// Is the next text as wide as the column it stands in? Every parent writes it anew for its children.
    var fillsColumn: Bool {
        get { self[FillsColumnKey.self] }
        set { self[FillsColumnKey.self] = newValue }
    }
}

enum HuggedColumn {

    /// A table, or the one cell OwnCell puts its ordinary boxes in.
    private static func isTable(_ box: IRComponent) -> Bool {
        let role = TableBoxTree.roleOf(box.properties, sourceTag: box.meta?.sourceTag)
        return role == .table || (box.isMade && role == .cell)
    }

    /// Does `component` hug several blocks, one of them a text that is not at the start?
    static func aligns(_ component: IRComponent, resolved: [IRProperty], style: ComponentStyle, capture: Bool) -> Bool {
        guard capture, style.size.width == nil, let children = component.children, children.count > 1,
              isTable(component),
              // A table of rows has its columns.
              children.allSatisfy({ TableBoxTree.roleOf($0.properties, sourceTag: $0.meta?.sourceTag) == .none })
        else { return false }
        return children.contains { child in
            guard child.children?.isEmpty != false, child.text?.isEmpty == false else { return false }
            let align = TextAlignExtractor.extract(from: child.properties) ?? TextAlignExtractor.extract(from: resolved)
            return align.map { $0.alignment != .leading } ?? false
        }
    }
}
