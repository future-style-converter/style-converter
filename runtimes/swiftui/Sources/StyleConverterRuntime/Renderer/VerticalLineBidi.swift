//
//  VerticalLineBidi.swift
//  Renderer — wave 59 (lane L5, U1): the order of the words of a vertical
//  `direction: rtl` line, for `VerticalBoxLine`.
//
//  The inline base direction of a vertical line runs from the top for `ltr` and
//  from the BOTTOM for `rtl` (css-writing-modes-4 §6.2), and the words follow
//  the bidi algorithm (UAX #9): Latin words keep their own order, a shape next
//  to them does not. So "▸ closed rtl" is "closed rtl" from top to bottom and
//  the triangle under it, at the start of the line.
//
//  Whole words only. A word whose own signs would be reordered (punctuation at
//  its edge, two directions in it) is refused, and its paragraph keeps the flow
//  it had. The table is a short one on purpose: the two natives must agree.
//  Compose twin: core/renderer/VerticalLineBidi.kt.
//

import Foundation

enum VerticalLineBidi {

    enum Kind: Equatable {
        /// Latin and every other left-to-right script.
        case left
        /// Hebrew, Arabic and their neighbours.
        case right
        /// Digits, which read left to right but have no strong direction.
        case number
        /// Signs and shapes.
        case neutral
    }

    private static func kind(_ scalar: Unicode.Scalar) -> Kind {
        switch scalar.value {
        // European and extended Arabic-Indic digits. The Arabic-Indic ones (AN)
        // never belong to a Latin run, so in an rtl line they stand like letters.
        case 0x30...0x39, 0x6F0...0x6F9: return .number
        case 0x590...0x8FF, 0xFB1D...0xFDFF, 0xFE70...0xFEFC: return .right
        // General punctuation, arrows, maths, box drawing, shapes, symbols.
        case 0x2000...0x2BFF: return .neutral
        default: return scalar.properties.isAlphabetic ? .left : .neutral
        }
    }

    /// Has `word` a letter that reads from right to left?
    static func hasRightToLeft(_ word: String) -> Bool {
        word.unicodeScalars.contains { kind($0) == .right }
    }

    /// The direction of `word`, or nil when its signs do not move as one.
    static func kind(_ word: String) -> Kind? {
        let all = word.unicodeScalars.map(kind)
        guard let first = all.first, let last = all.last else { return nil }
        if all.allSatisfy({ $0 == .neutral }) { return .neutral }
        // A sign at the edge may end up on the other side of the word.
        if first == .neutral || last == .neutral { return nil }
        let hasLeft = all.contains(.left)
        let hasRight = all.contains(.right)
        if !hasLeft && !hasRight { return .number }
        if hasLeft && hasRight { return nil }
        // "3px": the digits before the first letter are not part of the word's run.
        if first == .number || (hasRight && all.contains(.number)) { return nil }
        return hasLeft ? .left : .right
    }

    /// The words of an rtl paragraph resolved to `left` or not. A number after a
    /// Latin word belongs to it (W7), and so does a neutral between two (N1); at
    /// the ends of the paragraph everything else follows the paragraph (N2).
    static func resolve(_ kinds: [Kind]) -> [Bool] {
        var strong = Kind.right
        let left = kinds.map { kind -> Bool in
            if kind == .left || kind == .right { strong = kind }
            return kind == .left || (kind == .number && strong == .left)
        }
        return kinds.indices.map { i in
            guard kinds[i] == .neutral else { return left[i] }
            guard let before = kinds[..<i].lastIndex(where: { $0 != .neutral }),
                  let after = kinds[(i + 1)...].firstIndex(where: { $0 != .neutral }) else { return false }
            return left[before] && left[after]
        }
    }

    /// The atoms of one rtl `line` from top to bottom, in groups that keep
    /// their own order: Latin runs, and everything else one by one.
    static func visual(_ line: [Int], left: [Bool]) -> [[Int]] {
        var groups: [[Int]] = []
        for i in line {
            if let last = groups.last?.last, left[i], left[last] {
                groups[groups.count - 1].append(i)
            } else {
                groups.append([i])
            }
        }
        return groups.reversed()
    }
}
