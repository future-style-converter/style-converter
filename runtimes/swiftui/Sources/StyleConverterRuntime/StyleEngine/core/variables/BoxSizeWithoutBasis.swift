//
//  BoxSizeWithoutBasis.swift
//  StyleEngine/core/variables — wave 61.
//
//  An expression of a height that has no pixels here. `height: calc(100% - 4px)` in a box whose height comes from its
//  content: such a height is `auto` (CSS 2.1 §10.5), a maximum `none` and the share of a minimum 0 (§10.7).
//
//  An expression that nobody can read is not valid here and gives the initial value, with one line in the log
//  (DynamicValueResolver says it for every property).
//
//  Twin: BoxSizeWithoutBasis.kt on Compose.
//

import Foundation

enum BoxSizeWithoutBasis {

    private static let heights: Set<String> = ["Height", "BlockSize", "MaxHeight", "MaxBlockSize"]
    private static let least: Set<String> = ["MinHeight", "MinBlockSize"]

    enum Answer { case noDeclaration, px(Double) }

    /// - Parameter at: the pixels of the expression where 100% is the given size.
    /// - Returns: what the property is without a size to count from; nil when that is not the question.
    static func answer(_ type: String, _ text: String, at: (Double) -> Double?) -> Answer? {
        guard text.contains("("), text.contains("%"), let none = at(0) else { return nil }
        if heights.contains(type) { return .noDeclaration }
        return least.contains(type) ? .px(none) : nil
    }
}
