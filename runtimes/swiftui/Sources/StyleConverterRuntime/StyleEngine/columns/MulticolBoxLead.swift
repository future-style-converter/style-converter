//
//  MulticolBoxLead.swift
//  StyleEngine/columns — waves 58 and 59. What must stay together at the start
//  of a box, for MulticolBoxPass. Compose twin: MulticolBoxLead.kt.
//

import Foundation

extension MulticolBoxPass {
    /// The first box in `box`, at any depth, avoids breaks.
    static func firstAvoids(_ box: Box) -> Bool {
        guard let first = box.inFlow.first else { return false }
        return first.avoid || firstAvoids(first)
    }

    /// The space in front of the first opening border that does not fit. When it
    /// balances, Chrome grows the columns by this, and not by what is missing.
    static func spaceAtBorder(_ box: Box, space: Double) -> Double? {
        if box.whole || box.avoid || box.clone { return nil }
        let first = box.inFlow.first
        if box.blockSize == box.top + box.bottom || first?.blockSize == 0 { return nil }
        if box.top > space + MulticolBoxFlow.eps { return space }
        // A first child of borders only.
        if let first, first.top + first.bottom > 0, first.blockSize == first.top + first.bottom { return 0 }
        return first.flatMap { spaceAtBorder($0, space: space - box.top) }
    }

    /// The lead of `box` ends in a border with cuttable content behind it. No
    /// break is allowed between the two, so a border alone at the end of a
    /// column moves too, with all boxes that start at it.
    static func leadIsBorder(_ box: Box, space: Double) -> Bool {
        if box.whole || box.avoid || box.lineCount > 0 { return false }
        // An empty first box is something to break behind.
        guard let first = box.inFlow.first, first.blockSize > 0 else { return false }
        let runsOut = box.height.map { box.contentSize > $0 && box.blockSize <= space } ?? false
        let isLast = runsOut || leadPx(first, space: space - box.top) == 0
        return isLast ? box.top + (box.clone ? box.bottom : 0) > 0 : leadIsBorder(first, space: space - box.top)
    }

    /// What must stay together at the start of `box`.
    static func leadPx(_ box: Box, space: Double) -> Double {
        if box.absolute || box.insets != nil { return 0 }
        if box.whole || box.avoid { return box.blockSize }
        let bands = box.top + (box.clone ? box.bottom : 0)
        // A box of a declared height that fits is not moved for what runs out of it.
        if box.height != nil && box.contentSize > box.height ?? 0 && box.blockSize <= space { return bands }
        if box.lineCount > 0 { return bands + box.linePx }
        return bands + (box.inFlow.first.map { leadPx($0, space: space - bands) } ?? 0)
    }

    /// Notes how much taller the column had to be for the start of `box`.
    mutating func lacksLead(_ box: Box, _ lead: Double, space: Double, isBorder: Bool, atTop: Bool) {
        let eps = MulticolBoxFlow.eps
        let atBorder = Self.spaceAtBorder(box, space: space)
        lacks(atBorder ?? lead - space)
        // How far Chrome grows the columns for a border right at a column's
        // end, or for one taller than a column, is not known.
        if let atBorder, atBorder <= eps || atTop { isUnsure = true }
        if isBorder && abs(lead - space) <= eps { isUnsure = true }
    }
}
