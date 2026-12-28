//
//  BidiCells.swift
//  StyleEngine/typography/inline — wave 60 (a-box-in-a-right-to-left-line).
//
//  Where a box stands on a line of a right-to-left paragraph. The line refused its box, and all
//  words behind it were lost. Every letter, and every box with its room, is a cell; UAX 9 puts
//  the runs of cells in their visual order, and CoreText knows that order. (A box counts as a
//  neutral character: between two Latin words it stays between them, css-writing-modes-4 §2.4.3.)
//
//  Twin: Compose asks its layout result (LineAtomLayer.kt).
//

import CoreText
import UIKit

enum BidiCells {

    /// The left edge of the cell at `at` of the line `from`..<`to`, from the left edge of the line.
    static func left(of at: Int, from: Int, to: Int, _ measurer: DecorationRunMeasurer) -> CGFloat {
        let letters = measurer.text(from, to)
        // Where the cells of the logical order begin.
        func start(_ i: Int) -> CGFloat { measurer.cellStart(from, from + i) }
        var x: CGFloat = 0
        for run in runs(letters) {
            guard run.cells.contains(at - from) else {
                x += start(run.cells.upperBound) - start(run.cells.lowerBound)
                continue
            }
            return x + (run.rightToLeft ? start(run.cells.upperBound) - start(at - from + 1)
                                        : start(at - from) - start(run.cells.lowerBound))
        }
        return x
    }

    /// The letters `from`..<`to` of the line `start`..<`stop` of a right-to-left paragraph, both edges counted from the RIGHT
    /// edge of the line, where it begins. A piece that is cut by another direction is the band around its parts.
    static func band(_ from: Int, _ to: Int, start: Int, stop: Int, _ measurer: DecorationRunMeasurer) -> (near: CGFloat, far: CGFloat) {
        let near = measurer.x(start, from), plain = (near, near + measurer.advance(from, to))
        let order = runs(measurer.text(start, stop))
        // Only right-to-left letters: the offsets are the places.
        guard order.contains(where: { !$0.rightToLeft }) else { return plain }
        let whole = measurer.lineWidth(start, stop)
        // One letter without the room in front of it and behind it.
        func letter(_ i: Int) -> (left: CGFloat, right: CGFloat) {
            let cell = left(of: i, from: start, to: stop, measurer)
            let width = measurer.cellStart(start, i + 1) - measurer.cellStart(start, i)
            let lead = measurer.x(start, i) - measurer.cellStart(start, i)
            let own = measurer.advance(i, i + 1)
            let turned = order.first { $0.cells.contains(i - start) }?.rightToLeft ?? true
            return turned ? (cell + width - lead - own, cell + width - lead) : (cell + lead, cell + lead + own)
        }
        let a = letter(from), b = letter(to - 1)
        return (whole - max(a.right, b.right), whole - min(a.left, b.left))
    }

    /// The runs of one direction, from left to right.
    static func runs(_ letters: [Character]) -> [(cells: Range<Int>, rightToLeft: Bool)] {
        let style = NSMutableParagraphStyle()
        style.baseWritingDirection = .rightToLeft
        let text = NSAttributedString(string: String(letters), attributes: [.font: UIFont.systemFont(ofSize: 16), .paragraphStyle: style])
        // UTF-16 offsets to cells.
        var cell: [Int] = []
        for (i, letter) in letters.enumerated() { cell += Array(repeating: i, count: letter.utf16.count) }
        let runs = CTLineGetGlyphRuns(CTLineCreateWithAttributedString(text)) as? [CTRun] ?? []
        return runs.compactMap { run in
            let range = CTRunGetStringRange(run)
            guard range.length > 0, range.location + range.length <= cell.count else { return nil }
            let cells = cell[range.location]..<(cell[range.location + range.length - 1] + 1)
            return (cells, CTRunGetStatus(run).contains(.rightToLeft))
        }
    }
}
