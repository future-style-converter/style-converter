//
//  ClosedDashFit.swift
//  StyleEngine/borders/sides — wave 57: the dash rhythm of a border that runs
//  round a box in ONE closed line (uniform dashed + border-radius).
//
//  The dash pattern of a closed line meets its own start. With the nominal
//  rhythm the last period is cut off there, so the corner where the line
//  starts (top left) got a double dash or none. Chrome keeps the dash and
//  stretches the gap until a whole number of periods fits (Blink
//  `SelectBestDashGap`, closed path). Measured on the reference picture of
//  filter-effects/backdrop-filter-clip-radius-zoom: 20 px dashes at a 30.28 px
//  pitch on a line of 1180.8 px, which is 39 periods.
//

import SwiftUI

enum ClosedDashFit {

    /// The dash intervals for a closed line of `length`: `nominal` ([on, off])
    /// with its gap set so that whole periods fill the line. A line too short
    /// for one period keeps the nominal pair.
    static func intervals(nominal: [CGFloat], length: CGFloat) -> [CGFloat] {
        let dash = nominal[0]
        let gap = nominal[1]
        // The count below the ideal one, and the one above it.
        let fewer = (length / (dash + gap)).rounded(.down)
        guard length.isFinite, fewer >= 1 else { return nominal }
        let more = fewer + 1
        let wideGap = length / fewer - dash
        let narrowGap = length / more - dash
        // Whichever gap is nearer to the nominal one; a gap must stay a gap.
        let takeWide = narrowGap <= 0 || abs(wideGap - gap) < abs(narrowGap - gap)
        return [dash, takeWide ? wideGap : narrowGap]
    }

    /// The length of a path. Curves are measured as short straight steps: 32
    /// per curve is exact to far less than a hundredth of a pixel here.
    static func length(of path: Path) -> CGFloat {
        var total: CGFloat = 0
        var start = CGPoint.zero
        var last = CGPoint.zero
        func step(to p: CGPoint) {
            total += hypot(p.x - last.x, p.y - last.y)
            last = p
        }
        path.forEach { element in
            switch element {
            case .move(let to):
                start = to
                last = to
            case .line(let to):
                step(to: to)
            case .quadCurve(let to, let c):
                let from = last
                for i in 1...32 { step(to: quad(from, c, to, CGFloat(i) / 32)) }
            case .curve(let to, let c1, let c2):
                let from = last
                for i in 1...32 {
                    let t = CGFloat(i) / 32
                    // De Casteljau: a cubic is a blend of two quadratics.
                    step(to: mix(quad(from, c1, c2, t), quad(c1, c2, to, t), t))
                }
            case .closeSubpath:
                step(to: start)
            }
        }
        return total
    }

    private static func quad(_ a: CGPoint, _ b: CGPoint, _ c: CGPoint, _ t: CGFloat) -> CGPoint {
        mix(mix(a, b, t), mix(b, c, t), t)
    }

    private static func mix(_ a: CGPoint, _ b: CGPoint, _ t: CGFloat) -> CGPoint {
        CGPoint(x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t)
    }
}
