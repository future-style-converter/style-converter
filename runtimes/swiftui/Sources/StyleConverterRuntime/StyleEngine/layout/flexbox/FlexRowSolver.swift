//
//  FlexRowSolver.swift
//  StyleEngine/layout/flexbox — wave 60 (flex-items-shrink-and-grow-from-their-basis).
//
//  css-flexbox-1 §9.7, the whole of it for one line: grow or shrink from the base
//  size, held between a least and a greatest size. CSSFlexMath does the same for the
//  views, but knows no greatest size and takes the smallest size a VIEW can have as
//  the least one; a painted text has none (it breaks where its width says).
//
//  All sizes are border-box pixels; margins stand beside them.
//
//  Twin: layout/flexbox/FlexRowSolver.kt on Compose, if its row has the same gap.
//

import CoreGraphics

enum FlexRowSolver {

    struct Item: Equatable {
        var base: CGFloat
        var least: CGFloat = 0
        var most: CGFloat = .infinity
        var grow: CGFloat = 0
        var shrink: CGFloat = 1
        /// Padding and border: they do not shrink (§9.7 step 4 scales by the inner size).
        var band: CGFloat = 0
        var margins: CGFloat = 0

        /// §9.2: the base size held between the least and the greatest; the least one wins.
        var hypothetical: CGFloat { max(least, min(most, base)) }
    }

    static func sizes(_ items: [Item], available: CGFloat, gap: CGFloat) -> [CGFloat] {
        let room = available - gap * CGFloat(max(0, items.count - 1)) - items.reduce(0) { $0 + $1.margins }
        var sizes = items.map(\.hypothetical)
        let growing = sizes.reduce(0, +) < room
        // §9.7 step 1: what cannot move, or already stands beyond its base, is frozen.
        var frozen = items.indices.map { i -> Bool in
            let item = items[i], factor = growing ? item.grow : item.shrink
            return factor == 0 || (growing ? item.base > sizes[i] : item.base < sizes[i])
        }
        func free(_ held: [Bool]) -> CGFloat {
            room - items.indices.reduce(0) { $0 + (held[$1] ? sizes[$1] : items[$1].base) }
        }
        let initial = free(frozen)
        while let _ = frozen.firstIndex(of: false) {
            let open = items.indices.filter { !frozen[$0] }
            var space = free(frozen)
            let factors = open.reduce(CGFloat(0)) { $0 + (growing ? items[$1].grow : items[$1].shrink) }
            // Step 4b: factors under one hand out only that part of the space.
            if factors < 1, abs(initial * factors) < abs(space) { space = initial * factors }
            let scaled = open.reduce(CGFloat(0)) { $0 + items[$1].shrink * max(0, items[$1].base - items[$1].band) }
            var violation: CGFloat = 0
            var over: [Int] = [], under: [Int] = []
            for i in open {
                let item = items[i]
                var share: CGFloat = 0
                if growing { share = space * item.grow / factors }
                else if scaled > 0 { share = space * item.shrink * max(0, item.base - item.band) / scaled }
                let wanted = item.base + share
                let used = max(item.least, min(item.most, wanted))
                sizes[i] = used
                violation += used - wanted
                if used > wanted { under.append(i) } else if used < wanted { over.append(i) }
            }
            // Step 4e: freeze everything, or only the ones that broke the side that weighs more.
            if abs(violation) < 0.01 { break }
            for i in violation > 0 ? under : over { frozen[i] = true }
        }
        return sizes
    }

    /// §9.3: the items of every line of a wrapping row.
    static func lines(_ items: [Item], available: CGFloat, gap: CGFloat) -> [Range<Int>] {
        var out: [Range<Int>] = []
        var start = 0, used: CGFloat = 0
        for (i, item) in items.enumerated() {
            let outer = item.hypothetical + item.margins
            if i > start, used + gap + outer > available + 0.01 {
                out.append(start..<i)
                (start, used) = (i, outer)
            } else {
                used += (i > start ? gap : 0) + outer
            }
        }
        if start < items.count { out.append(start..<items.count) }
        return out
    }
}
