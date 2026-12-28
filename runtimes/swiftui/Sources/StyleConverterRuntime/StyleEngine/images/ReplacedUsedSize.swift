//
//  ReplacedUsedSize.swift
//  StyleEngine/images — wave 60 (img-max-width-percent-draws-the-natural-size).
//
//  `img { max-width: 100% }`, the first line of most style sheets: the picture is as
//  wide as the box it stands in, never wider (CSS 2.1 §10.4; the percentage counts
//  from the containing block). The sizing chain clamps the BOX and leaves the picture
//  in its own size, and it knows no picture whose one side comes from the other.
//
//  So where the picture is known and a bound or a ratio is declared, the used size of
//  both sides is worked out here: §10.4's table for two automatic sides
//  (ReplacedBoxSizing), and for a declared side: clamp it, take the other one from
//  `aspect-ratio` or the picture, clamp that.
//
//  Without a containing block of known width a percentage bound is none
//  (css-sizing-3 §5.2.1).
//
//  Twin: images/ReplacedUsedSize.kt on Compose, if its images have the same gap.
//

import CoreGraphics

enum ReplacedUsedSize {

    /// `size` with px on both sides, or unchanged when nothing here has a say. `band` is padding and border.
    /// `ratio` is the picture's own; without one the two sides have nothing to do with each other.
    static func resolved(_ size: SizeConfig, width: Double, height: Double, ratio: Double?, containing: CGFloat?,
                         band: (h: CGFloat, v: CGFloat)) -> SizeConfig {
        let bounded = [size.minWidth, size.maxWidth, size.minHeight, size.maxHeight].contains { isBound($0) }
        // css-sizing-4 §4: a written ratio replaces the picture's own, unless it says `auto` too.
        let written = size.aspectRatio.flatMap { $0.ratio > 0 && !($0.isAuto && ratio != nil) ? $0.ratio : nil }
        guard bounded || written != nil, width > 0, height > 0, let ratio = written ?? ratio, ratio > 0 else { return size }
        let inset = size.boxSizing == .contentBox ? (h: 0.0, v: 0.0) : (h: Double(band.h), v: Double(band.v))

        /// A declared length as the content box; nil for none or unknown.
        func px(_ value: LengthValue?, horizontal: Bool) -> Double? {
            switch value {
            case .exact(let px)?: return max(0, px - (horizontal ? inset.h : inset.v))
            case .relative(let part, let unit, _)? where unit == .percent && horizontal:
                return containing.map { max(0, Double($0) * part / 100 - inset.h) }
            default: return nil
            }
        }
        /// Declared, but not as something this knows: the old path keeps it.
        func unknown(_ value: LengthValue?, horizontal: Bool) -> Bool {
            isDeclared(value) && px(value, horizontal: horizontal) == nil
        }
        guard !unknown(size.width, horizontal: true), !unknown(size.height, horizontal: false) else { return size }
        let (minW, maxW) = (px(size.minWidth, horizontal: true) ?? 0, px(size.maxWidth, horizontal: true) ?? .infinity)
        let (minH, maxH) = (px(size.minHeight, horizontal: false) ?? 0, px(size.maxHeight, horizontal: false) ?? .infinity)
        let clampW = { (v: Double) in max(minW, min(maxW, v)) }, clampH = { (v: Double) in max(minH, min(maxH, v)) }

        let used: (w: Double, h: Double)
        switch (px(size.width, horizontal: true), px(size.height, horizontal: false)) {
        case (let w?, let h?): used = (clampW(w), clampH(h))
        case (let w?, nil): used = (clampW(w), clampH(clampW(w) / ratio))
        case (nil, let h?): used = (clampW(clampH(h) * ratio), clampH(h))
        case (nil, nil):
            let table = ReplacedBoxSizing.constrainAutoSize(
                intrinsicWidthPx: width, intrinsicHeightPx: width / ratio, aspectRatio: ratio,
                minWidthPx: minW, maxWidthPx: maxW, minHeightPx: minH, maxHeightPx: maxH)
            used = (table.widthPx, table.heightPx)
        }
        var out = size
        out.width = .exact(px: used.w + inset.h)
        out.height = .exact(px: used.h + inset.v)
        (out.minWidth, out.maxWidth, out.minHeight, out.maxHeight, out.aspectRatio) = (nil, nil, nil, nil, nil)
        return out
    }

    private static func isDeclared(_ value: LengthValue?) -> Bool {
        switch value { case nil, .auto?: return false; default: return true }
    }

    private static func isBound(_ value: LengthValue?) -> Bool {
        switch value { case .exact?, .relative?: return true; default: return false }
    }
}
