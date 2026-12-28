//
//  BackgroundOriginBox.swift
//  StyleEngine/background — wave 56, lane L8 U7.
//
//  The background POSITIONING area (css-backgrounds-3 §2.5
//  `background-origin`). A background image is sized and placed against this
//  box, then repeated outward over the PAINTING area. The runtime sized every
//  image against the painted box, so WPT css-images/gradient-content-box drew
//  one 280px gradient where the page draws a 200px tile starting inside the
//  padding, and background-334's `100%` image covered the border band it
//  should stop at.
//
//  Twin of Compose `color/BackgroundOriginBox.kt`.
//

import SwiftUI

/// The boxes `background-origin` can name for one element, each as insets
/// from the PAINTED box (the border box less any background-clip band).
struct BackgroundOriginBoxes: Equatable {
    /// One entry per AUTHORED `background-origin` layer.
    let authored: [EdgeInsets]
    /// The padding box — the initial value.
    let paddingBox: EdgeInsets
    /// One entry per AUTHORED `background-attachment` layer: is it `fixed`?
    let fixed: [Bool]
    /// One entry per AUTHORED `background-attachment` layer: is it `local`?
    var local: [Bool] = []
    /// What the box scrolls; only read when a layer is `local`.
    var scrollArea: BackgroundScrollArea?
    /// Where the layers are cut at different boxes: what to add for layer i, whose painted box is another one.
    var shifts: [EdgeInsets] = []

    /// The scroll area is the same element's in both, so it says nothing here.
    static func == (a: Self, b: Self) -> Bool {
        a.authored == b.authored && a.paddingBox == b.paddingBox && a.fixed == b.fixed && a.local == b.local
            && a.shifts == b.shifts
    }

    func isFixed(_ index: Int) -> Bool { !fixed.isEmpty && fixed[index % fixed.count] }

    /// The scrolled content layer `index` is placed in; nil = it is placed in the box.
    func scrollFor(_ index: Int) -> BackgroundScrollArea? {
        !local.isEmpty && local[index % local.count] ? scrollArea : nil
    }

    /// Insets for layer `index`, or nil when the image keeps the whole box.
    ///
    /// With no authored value it is the padding box, for a gradient as for a
    /// url() image. A gradient used to start at the border box (wave 57): on
    /// css-break/background-image-004 the 10px border pushed its red stop back
    /// into view at the bottom of both columns.
    func forLayer(_ index: Int) -> EdgeInsets? {
        // §2.5: the origin has no effect on a `fixed` layer (its area is the
        // viewport). Only that layer is exempt; the list cycles (§2.3).
        if !fixed.isEmpty, fixed[index % fixed.count] { return nil }
        // §2.3 lists cycle
        var insets = authored.isEmpty ? paddingBox : authored[index % authored.count]
        if index < shifts.count { insets = Self.sum(insets, shifts[index], sign: 1) }
        // Zero insets = the painted box itself: nothing to move.
        return insets == EdgeInsets() ? nil : insets
    }

    /// The element's boxes, or nil when it has no image layer.
    /// `scrollArea` must be the one the element's content is measured with.
    static func of(_ style: ComponentStyle, scrollArea: BackgroundScrollArea? = nil) -> BackgroundOriginBoxes? {
        guard style.backgroundImage?.hasAny == true else { return nil }
        let clip = StyleBuilder.backgroundClipInsets(style)
        // The paint views are already padded by the clip band, so measure from there.
        func fromClip(_ e: EdgeInsets) -> EdgeInsets { sum(e, clip, sign: -1) }
        let padding = fromClip(StyleBuilder.backgroundBoxInsets(style, contentBox: false))
        let authored = (style.backgroundOrigin?.layers ?? []).map { mode -> EdgeInsets in
            switch mode {
            case .borderBox:  return fromClip(EdgeInsets())  // the whole border box
            case .paddingBox: return padding
            case .contentBox: return fromClip(StyleBuilder.backgroundBoxInsets(style, contentBox: true))
            }
        }
        let attachments = style.backgroundAttachment?.layers ?? []
        return BackgroundOriginBoxes(
            authored: authored, paddingBox: padding,
            fixed: attachments.map { $0 == .fixed },
            local: attachments.map { $0 == .local }, scrollArea: scrollArea,
            shifts: BackgroundClipBox.bands(style).map { sum(clip, $0, sign: -1) })
    }

    private static func sum(_ a: EdgeInsets, _ b: EdgeInsets, sign: CGFloat) -> EdgeInsets {
        let top: CGFloat = a.top + sign * b.top
        let leading: CGFloat = a.leading + sign * b.leading
        let bottom: CGFloat = a.bottom + sign * b.bottom
        let trailing: CGFloat = a.trailing + sign * b.trailing
        return EdgeInsets(top: top, leading: leading, bottom: bottom, trailing: trailing)
    }
}

enum BackgroundOriginBox {
    /// The positioning area inside a painted box; nil insets = all of it. A
    /// `local` image's area reaches down to the end of the `scrolled` content.
    static func area(box: CGSize, insets: EdgeInsets?, scrolled: BackgroundScrollArea? = nil) -> CGRect {
        let size = CGSize(width: box.width, height: box.height + (scrolled?.below(box.height) ?? 0))
        guard let i = insets else { return CGRect(origin: .zero, size: size) }
        // Bands wider than the box leave no area rather than a negative one.
        return CGRect(x: i.leading, y: i.top,
                      width: max(size.width - i.leading - i.trailing, 0),
                      height: max(size.height - i.top - i.bottom, 0))
    }

    /// One axis of the tiling: placed against the positioning area (`inset`,
    /// `area`) and extended over the painted `box` (§2.4: "tiled … and extended
    /// infinitely", then clipped). `anchor` is relative to the area. With the
    /// area equal to the box this is `BackgroundTileMath.axisPlan` itself.
    static func axisPlan(box: CGFloat, inset: CGFloat, area: CGFloat, tile: CGFloat,
                         anchor: CGFloat, mode: AxisRepeat) -> BackgroundTileMath.AxisPlan {
        if inset == 0, area == box {
            return BackgroundTileMath.axisPlan(area: box, tile: tile, anchor: anchor, mode: mode)
        }
        switch mode {
        // Neither mode depends on the area beyond its anchor: shift it and walk the box.
        case .noRepeat, .repeat:
            return BackgroundTileMath.axisPlan(area: box, tile: tile, anchor: inset + anchor, mode: mode)
        // The area decides the rescaled tile; that tile then repeats across the box.
        case .round:
            let fitted = BackgroundTileMath.axisPlan(area: area, tile: tile, anchor: anchor, mode: mode)
            return BackgroundTileMath.axisPlan(area: box, tile: fitted.tileSize, anchor: inset, mode: .repeat)
        case .space:
            let fitted = BackgroundTileMath.axisPlan(area: area, tile: tile, anchor: anchor, mode: mode)
            // One tile fits: it sits at the position anchor and does not repeat.
            if fitted.origins.count < 2 {
                let at = fitted.origins.map { $0 + inset }
                return .init(tileSize: tile, origins: at, ends: at.map { $0 + tile })
            }
            // The area decides the gap; the same pitch continues to both box edges.
            let pitch = fitted.origins[1] - fitted.origins[0]
            var x = inset
            while x > 0 { x -= pitch }
            var origins: [CGFloat] = []
            while x < box { origins.append(x); x += pitch }
            return .init(tileSize: tile, origins: origins, ends: origins.map { $0 + tile })
        }
    }
}
