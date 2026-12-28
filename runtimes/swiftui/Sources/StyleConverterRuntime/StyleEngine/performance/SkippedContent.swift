//
//  SkippedContent.swift
//  StyleEngine/performance — wave 60, round 8.
//
//  `content-visibility: hidden` (css-contain-2 §4): the content of the box is skipped, neither measured nor painted,
//  and the box has size containment (SizeContainment gives it the size its `contain-intrinsic-*` says). Its own
//  background and borders are painted. The property has no effect on a box that cannot be size-contained: an inline
//  one and the inner parts of a table.
//

import Foundation

enum SkippedContent {

    private static let notContained: Set<String> = [
        "INLINE", "CONTENTS", "TABLE_ROW", "TABLE_ROW_GROUP", "TABLE_HEADER_GROUP", "TABLE_FOOTER_GROUP",
        "TABLE_CELL", "TABLE_COLUMN", "TABLE_COLUMN_GROUP", "RUBY",
    ]
    private static let inlineTags: Set<String> = ["span", "a", "b", "i", "em", "strong", "code", "small", "td", "th", "tr", "tbody", "thead", "tfoot"]

    static func skips(_ box: IRComponent) -> Bool {
        guard word(box, "ContentVisibility") == "HIDDEN" else { return false }
        if let display = word(box, "Display") { return !notContained.contains(display) }
        return !inlineTags.contains(box.meta?.sourceTag?.lowercased() ?? "")
    }

    static func applied(_ root: IRComponent) -> IRComponent {
        guard holds(root) else { return root }
        if skips(root) {
            return root.withContent(text: nil, children: nil, runs: nil).withMeta { ($0.runs, $0.textStyles) = (nil, nil) }
        }
        return root.withChildren(root.children.map { $0.map(applied) })
    }

    private static func holds(_ box: IRComponent) -> Bool { skips(box) || (box.children ?? []).contains(where: holds) }

    private static func word(_ box: IRComponent, _ type: String) -> String? {
        box.properties.last { $0.type == type }.flatMap { ValueExtractors.extractKeyword($0.data) }.map(ValueExtractors.normalize)
    }
}
