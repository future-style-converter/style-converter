//
//  BlinkDashRhythm.swift
//  StyleEngine/borders/sides — wave 58: the `dashed` rhythm Chrome paints for
//  a border side or an outline side (css-backgrounds-3 §3.2 leaves it to the
//  browser; Chrome draws the reference pictures). Blink
//  `StrokeData::SetupPaintDashPathEffect` + `SelectBestDashGap`, measured again
//  on Chrome 155 at 1, 2, 3, 4, 5, 6, 8 and 10 px and lengths of 40 to 300 px
//  (borders and outlines draw the same runs).
//
//  Twin: runtimes/compose/.../borders/sides/BlinkDashRhythm.kt
//

import CoreGraphics

enum BlinkDashRhythm {

    /// Nominal `[dash, gap]` for a line `width` wide: 3w and 2w under 3 px,
    /// 2w and w from 3 px. The threshold is one of the USED width, so a CSS
    /// `zoom` magnifying the drawing counts (2 px under zoom 5 is 10 px).
    static func nominal(width w: CGFloat, zoom: CGFloat = 1) -> [CGFloat] {
        if w * zoom >= 3 { return [w * 2, w] }
        return [w * 3, w * 2]
    }

    /// `[dash, gap]` for a side `len` long, so it starts AND ends on a dash:
    /// the dash keeps its length and only the gap stretches. A side of two
    /// dashes or less is solid; one with room for no nominal gap between two
    /// dashes shrinks the pair together.
    static func fitted(length len: CGFloat, width w: CGFloat, zoom: CGFloat = 1) -> [CGFloat] {
        let pair = nominal(width: w, zoom: zoom)
        let dash = pair[0]
        let gap = pair[1]
        // Nothing to fit against: the caller never sees NaN intervals.
        guard len > 0 else { return pair }
        if len <= dash * 2 { return [len, 0] }
        let twoDashes: CGFloat = dash * 2 + gap
        if len <= twoDashes {
            let scale = len / twoDashes
            return [dash * scale, gap * scale]
        }
        // Open line: n dashes and n-1 gaps. Try the count below and above.
        let fewer = ((len + gap) / (dash + gap)).rounded(.down)
        let wide: CGFloat = (len - fewer * dash) / (fewer - 1)
        let narrow: CGFloat = (len - (fewer + 1) * dash) / fewer
        let takeWide = narrow <= 0 || abs(wide - gap) < abs(narrow - gap)
        return [dash, takeWide ? wide : narrow]
    }
}
