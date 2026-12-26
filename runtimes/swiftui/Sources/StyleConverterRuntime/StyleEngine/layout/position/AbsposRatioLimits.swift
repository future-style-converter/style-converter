//
//  AbsposRatioLimits.swift
//  StyleEngine/layout/position
//
//  The min/max sizes of a box that is stretched between two insets AND has an
//  aspect-ratio (css-sizing-4 §4.4, "transferred" size limits). A limit on one
//  axis also limits the other one, through the ratio.
//
//  Before this file AbsposInsetStretch.resolve knew no limits: it stretched
//  css-sizing/aspect-ratio/abspos-021 (`inset: 0; max-height: 100px;
//  aspect-ratio: 1/1` in a 200 px wide parent) to 200 wide, derived 200 tall,
//  and the sizing step cut only the height — a 200×100 bar for a 100×100 square.
//
//  Pure math, mirrored by the Compose twin AbsposRatioLimits.kt.
//

import Foundation

/// The four px limits of one box; nil = no limit this rule can honestly read.
struct AbsposRatioLimits: Equatable {
    var minW: Double? = nil
    var maxW: Double? = nil
    var minH: Double? = nil
    var maxH: Double? = nil

    /// No limit at all: every step below is then the identity.
    static let none = AbsposRatioLimits()

    /// Limit a stretched WIDTH before the height is derived from it.
    /// `ratio` is width / height, so a height limit becomes `limit × ratio`.
    func limitWidth(_ stretched: Double, ratio: Double) -> Double {
        Self.limit(stretched, min: minW, max: maxW,
                   carriedMin: minH.map { $0 * ratio }, carriedMax: maxH.map { $0 * ratio })
    }

    /// Limit a stretched HEIGHT before the width is derived from it.
    func limitHeight(_ stretched: Double, ratio: Double) -> Double {
        Self.limit(stretched, min: minH, max: maxH,
                   carriedMin: minW.map { $0 / ratio }, carriedMax: maxW.map { $0 / ratio })
    }

    /// The order of the four steps is the cascade of limits in the spec: the
    /// transferred limits act on the automatic size first, and the axis's OWN
    /// limits come after them, so `min-width` still beats a carried max. Within
    /// each pair the minimum is applied last (CSS 2.1 §10.4: min beats max).
    private static func limit(_ size: Double, min own: Double?, max ownMax: Double?,
                              carriedMin: Double?, carriedMax: Double?) -> Double {
        var out = size
        if let carriedMax { out = Swift.min(out, carriedMax) }
        if let carriedMin { out = Swift.max(out, carriedMin) }
        if let ownMax { out = Swift.min(out, ownMax) }
        if let own { out = Swift.max(out, own) }
        return out
    }

    /// Read the limits off the built size config (logical names are already
    /// folded into it). Only exact px counts — a percentage, `none` or an
    /// intrinsic keyword stays nil and the box keeps the size it had before.
    static func read(_ size: SizeConfig) -> AbsposRatioLimits {
        func px(_ v: LengthValue?) -> Double? {
            if case .exact(let n)? = v { return Double(n) }
            return nil
        }
        return AbsposRatioLimits(minW: px(size.minWidth), maxW: px(size.maxWidth),
                                 minH: px(size.minHeight), maxH: px(size.maxHeight))
    }
}
