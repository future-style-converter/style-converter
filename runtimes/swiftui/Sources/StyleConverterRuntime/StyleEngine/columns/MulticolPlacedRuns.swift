//
//  MulticolPlacedRuns.swift
//  StyleEngine/columns — wave 59 lane L1. The spanners split the strip of
//  MulticolPlacedBoxes into runs of columns, numbered from 0. An absolute box is
//  known to the pixel when it lies in one run that is laid out with it: from the
//  run its containing block starts in to the run it is written in. Any other one
//  makes the columns before a spanner higher or more (css-multicol-1 §6.1), and
//  the plan does not know how much. Compose twin: MulticolPlacedRuns.kt.
//

import Foundation

struct MulticolPlacedRuns {
    /// The absolute boxes: where each stands in the strip, and the runs it may stand in.
    private var hung: [(name: String, start: Double, end: Double, runs: ClosedRange<Int>)] = []

    mutating func hang(_ name: String, from start: Double, to end: Double, in runs: ClosedRange<Int>) {
        hung.append((name, start, end, runs))
    }

    /// `spanners`: where they stand in the strip.
    func check(_ spanners: [Double]) throws {
        var edges = spanners
        edges.insert(0, at: 0)
        edges.append(.infinity)
        for box in hung {
            let inOne = box.runs.contains { run in
                // At the spanner itself a box still starts in the columns before it.
                let after = run == box.runs.lowerBound ? edges[run] - 1e-6 : edges[run] + 1e-6
                return box.start > after && box.end <= edges[run + 1] + 1e-6
            }
            // Written after a spanner that splits its containing block, and before another one:
            // a browser counts the box in the height of the columns there.
            let between = box.runs.count > 1 && box.runs.upperBound < spanners.count
            if !inOne || between { throw MulticolPlacedBoxes.Refused(reason: "\(box.name): past a spanner") }
        }
    }
}
