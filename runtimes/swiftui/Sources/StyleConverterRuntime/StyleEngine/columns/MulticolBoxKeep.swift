//
//  MulticolBoxKeep.swift
//  StyleEngine/columns — wave 58 lane L4.
//
//  Boxes that `break-before` / `break-after: avoid` hold together.
//  css-break-3 §3.1: `avoid` between two siblings forbids the break there. When
//  the siblings cannot be cut either, the run is one box that avoids breaks:
//  the same places in Chrome over 1500 random pages. Compose twin:
//  MulticolBoxKeep.kt, same test rows.
//

import Foundation

enum MulticolBoxKeep {
    typealias Box = MulticolBoxFlow.Box

    /// A child with its two `avoid` values.
    struct Child {
        var box: Box
        var before = false
        var after = false
    }

    /// The boxes of `children`, each held run in a box of its own; `parent` names those.
    static func joined(_ children: [Child], parent: String) throws -> [Box] {
        // At an outer edge the value belongs to the parent's own edge (css-break-3 §3.1).
        if children.first?.before == true || children.last?.after == true {
            throw MulticolBoxFlow.Refused(reason: "\(parent): avoid at an outer edge")
        }
        var runs: [[Child]] = []
        for child in children {
            guard let last = runs.last?.last, last.after || child.before else {
                runs.append([child])
                continue
            }
            // A run with something cuttable in it needs a real search for the best break.
            let loose = [last.box, child.box].contains { !($0.avoid || $0.whole) || $0.absolute || $0.spanner }
            if loose || child.box.breakBefore {
                throw MulticolBoxFlow.Refused(reason: "\(parent): avoid beside a box that can be cut")
            }
            runs[runs.count - 1].append(child)
        }
        return runs.enumerated().map { index, run in
            if run.count == 1 { return run[0].box }
            var held = Box(id: "\(parent)/\(index)")
            held.avoid = true
            // It stands for no component, so it paints nothing.
            held.paints = false
            held.breakBefore = run[0].box.breakBefore
            held.children = run.map { child in
                var box = child.box
                box.breakBefore = false
                return box
            }
            return held
        }
    }
}
