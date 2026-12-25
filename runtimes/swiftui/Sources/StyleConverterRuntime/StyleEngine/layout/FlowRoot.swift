//
//  FlowRoot.swift
//  StyleEngine/layout — wave-56 lane L13 (U4).
//
//  The ONE reading of "this box declares `flow-root`". Twin of Compose's
//  layout/FlowRoot.kt.
//
//  css-display-3 §2.5: a flow-root box "always establishes a new block
//  formatting context for its contents". Two IR keywords say so: FLOW_ROOT, and
//  the two-keyword `flow-root list-item` (FLOW_ROOT_LIST_ITEM), whose list-item
//  half only adds a ::marker. Android and iOS lay the second out exactly like
//  the first and paint NO marker for it yet: ListItemMarkerGate reads the
//  Display keyword, not the tag, and accepts LIST_ITEM only (TODO there).
//

import Foundation

enum FlowRoot {

    /// The normalized Display keywords whose box is a flow-root.
    static let keywords: Set<String> = ["FLOW_ROOT", "FLOW_ROOT_LIST_ITEM"]

    /// Does this property list declare a flow-root display? The LAST Display wins the cascade.
    static func isDeclared(_ properties: [IRProperty]) -> Bool {
        guard let p = properties.last(where: { $0.type == "Display" }),
              let kw = ValueExtractors.extractKeyword(p.data) else { return false }
        return keywords.contains(ValueExtractors.normalize(kw))
    }
}
