//
//  BorderImageApplier.swift
//  StyleEngine/borders/image — BI-IOS lane (9-slice painter).
//
//  Real CSS border-image (css-backgrounds-3 §5) for `url(...)` sources:
//  the source decodes through BackgroundURLImageResolver (percent-
//  encoded data URIs, file/bundle paths; remote = defined no-op), the
//  image is cut along the §6.1 slice lines into nine regions, and a
//  Canvas paints corners fixed, edges per the §6.2 repeat keyword
//  (stretch / repeat / round / space via BorderImageMath.edgePlan →
//  BackgroundTileMath), and the center only when the slice `fill` flag
//  is set. Outsets (§6.4) expand the PAINT rect outward with zero
//  layout effect — via NEGATIVE per-edge padding on the Canvas (see
//  the view body), NOT by drawing at negative origins: empirically
//  (Catalyst ImageRenderer probe, wave 5) GraphicsContext.draw(Image,
//  in:) is silently CULLED outside the Canvas's own bounds even though
//  fill(Path) is not, so a negative-origin image draw never rasterizes.
//  The negative padding hands the Canvas the outset-expanded proposed
//  size instead, keeping every image draw in-bounds; a `.background`
//  child cannot influence the host's layout, so the expansion has zero
//  layout effect.
//
//  Paint order (IOS-BI lane): the Canvas attaches as a `.background`,
//  NOT an `.overlay`. CSS paints border-image in place of the border
//  (css-backgrounds-3 §5), and CSS2 Appendix E paints an element's
//  backgrounds-then-borders BEFORE its content — so border-image sits
//  above the whole background chain yet BENEATH the element's text.
//  The old `.overlay` inverted that: with slice `fill`, the center
//  rectangle covered the content box and hid the label web/Android
//  correctly draw on top. The z-order argument for `.background` lives
//  at the attachment site below and in StyleBuilder.applyStyle.
//
//  Remaining honest gaps (each logged or spec-cited inline, never
//  silent): gradient sources are still identity + logOnce; edge tiles
//  use the source's pixel length as the tile pitch (mirroring Compose)
//  rather than §6.2's corner-scale-derived pitch.
//

// SwiftUI for ViewModifier/Canvas; UIKit for the decoded UIImage.
import SwiftUI
import UIKit

struct BorderImageApplier: ViewModifier {
    /// Nil → no border-image-* property in the IR → identity.
    let config: BorderImageConfig?

    /// Wave 60: the picture is a file or a gradient (BorderImagePicture). It is drawn behind the content and in place
    /// of the border sides, which StyleBuilder leaves out (css-backgrounds-3 §6).
    func body(content: Content) -> some View {
        guard let cfg = config, let picture = BorderImagePicture.of(cfg) else { return AnyView(content) }
        let outsets = BorderImageMath.resolvedOutsets(cfg)
        return AnyView(content.background(
            BorderImageNineSliceView(picture: picture, config: cfg, outsets: outsets)
                .allowsHitTesting(false)
        ))
    }
}

/// The paint view: one Canvas sized to the border box by the overlay,
/// drawing the nine regions into the outset-expanded border image area.
private struct BorderImageNineSliceView: View {
    /// Decoded source raster.
    let picture: BorderImagePicture
    /// Full border-image config (slices / widths / repeat / fill).
    let config: BorderImageConfig
    /// Pre-resolved §6.4 outsets (box-independent).
    let outsets: BorderImageMath.Sides

    var body: some View {
        Canvas { ctx, size in
            // Border image AREA = the whole canvas: the negative padding
            // below already expanded the proposed size to the border box
            // plus the §6.4 outsets, so every draw stays inside the
            // Canvas bounds. This matters because GraphicsContext culls
            // draw(Image, in:) calls outside its own bounds (verified
            // empirically under the Catalyst ImageRenderer — fill(Path)
            // escapes, image draws do not), so the previous approach of
            // drawing at negative origins silently dropped every band
            // that lay fully outside the border box.
            let area = CGRect(origin: .zero, size: size)
            // §6.3 widths resolved against the AREA — the true
            // percentage basis, only knowable here at draw time.
            let w = BorderImageMath.resolvedWidths(config, box: area.size)
            // Intrinsic pixel size: UIImage.size is points — multiply by
            // scale so slice px address real pixels (same rule as the
            // background url() painter).
            let px = picture.size(area: size)
            // §6.1 slice lines cut the SOURCE image (top/bottom offsets
            // are relative to the image height, left/right to its width).
            let src = BorderImageMath.nineGrid(
                bounds: CGRect(origin: .zero, size: px),
                top: BorderImageMath.slicePx(config.sliceTop, extent: px.height),
                right: BorderImageMath.slicePx(config.sliceRight, extent: px.width),
                bottom: BorderImageMath.slicePx(config.sliceBottom, extent: px.height),
                left: BorderImageMath.slicePx(config.sliceLeft, extent: px.width))
            // §6.2: the same nine-way cut on the destination area, with
            // the resolved widths as the band sizes.
            let dst = BorderImageMath.nineGrid(bounds: area, top: w.top, right: w.right,
                                               bottom: w.bottom, left: w.left)
            // Corners scale to their dest rects (§6.2 — corners are
            // never tiled; Compose's drawImageRect does the same).
            picture.draw(src.topLeft, into: dst.topLeft, area: size, ctx)
            picture.draw(src.topRight, into: dst.topRight, area: size, ctx)
            picture.draw(src.bottomLeft, into: dst.bottomLeft, area: size, ctx)
            picture.draw(src.bottomRight, into: dst.bottomRight, area: size, ctx)
            // Edges tile along their axis per the repeat keyword —
            // horizontal keyword rules the top/bottom bands, vertical
            // the left/right bands (§6.2).
            drawEdge(ctx, from: src.topCenter, to: dst.topCenter, area: size,
                     mode: config.repeatHorizontal, horizontal: true)
            drawEdge(ctx, from: src.bottomCenter, to: dst.bottomCenter, area: size,
                     mode: config.repeatHorizontal, horizontal: true)
            drawEdge(ctx, from: src.middleLeft, to: dst.middleLeft, area: size,
                     mode: config.repeatVertical, horizontal: false)
            drawEdge(ctx, from: src.middleRight, to: dst.middleRight, area: size,
                     mode: config.repeatVertical, horizontal: false)
            // Center paints ONLY with the slice `fill` flag (§6.1) —
            // stretched like Compose (spec'd center tiling is a follow-up
            // shared with the edge-pitch gap in the header).
            if config.sliceFill {
                picture.draw(src.center, into: dst.center, area: size, ctx)
            }
        }
        // §6.4 outset expansion: NEGATIVE per-edge padding proposes the
        // Canvas a size larger than the host by exactly the outsets, so
        // the border-image area spans the canvas and every image draw is
        // in-bounds (out-of-bounds image draws are culled — see header).
        // Zero outsets → zero padding → identity. Inside `.background`
        // this cannot affect the host's layout.
        .padding(EdgeInsets(top: -outsets.top, leading: -outsets.left,
                            bottom: -outsets.bottom, trailing: -outsets.right))
    }

    /// Tiles one edge band along its axis (BorderImageTiles.plan). Across it a tile fills the band on every keyword.
    private func drawEdge(_ ctx: GraphicsContext, from src: CGRect, to dstRect: CGRect, area: CGSize,
                          mode: BorderImageRepeat, horizontal: Bool) {
        guard dstRect.width > 0, dstRect.height > 0, src.width > 0, src.height > 0 else { return }
        let scale = horizontal ? dstRect.height / src.height : dstRect.width / src.width
        let plan = BorderImageTiles.plan(length: horizontal ? dstRect.width : dstRect.height,
                                         slice: horizontal ? src.width : src.height, scale: scale, mode: mode)
        // A tile that hangs over the end of the band is cut, not squashed.
        var band = ctx
        band.clip(to: Path(dstRect))
        for (o, e) in zip(plan.origins, plan.ends) {
            let across = CGRect(x: dstRect.minX + o, y: dstRect.minY, width: e - o, height: dstRect.height)
            let down = CGRect(x: dstRect.minX, y: dstRect.minY + o, width: dstRect.width, height: e - o)
            picture.draw(src, into: horizontal ? across : down, area: area, band)
        }
    }
}

// View chain helper — attached in StyleBuilder.applyStyle BEFORE the
// engineBackground* chain: earliest `.background` = topmost background
// layer, so the nine-slice paints over every background but under the
// content (the CSS §6 / Appendix E order — see body(content:) above).
extension View {
    func engineBorderImage(_ config: BorderImageConfig?) -> some View {
        modifier(BorderImageApplier(config: config))
    }
}
