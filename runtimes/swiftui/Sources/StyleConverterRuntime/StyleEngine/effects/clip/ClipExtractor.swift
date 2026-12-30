//
//  ClipExtractor.swift
//  StyleEngine/effects/clip — Phase 8.
//
//  Parses the effects clip family into a single ClipConfig. Owned
//  properties: ClipPath, ClipRule, Clip (legacy), ClipPathGeometryBox
//  (geometry-box rides inside ClipPath today so this name is reserved
//  for future standalone use). See ClipPathPropertyParser.kt for the
//  full value flavour list.
//

import Foundation

enum ClipProperty {
    // Centralises owned property names so PropertyRegistry + self-test
    // can union from one spot.
    static let set: Set<String> = [
        "ClipPath", "ClipRule", "Clip", "ClipPathGeometryBox",
    ]
}

enum ClipExtractor {

    // Top-level — returns nil when no owned property was present.
    static func extract(from properties: [IRProperty]) -> ClipConfig? {
        var cfg = ClipConfig()
        for p in properties {
            switch p.type {
            case "ClipPath":             applyClipPath(p.data, into: &cfg)
            case "ClipRule":             applyRule(p.data, into: &cfg)
            case "Clip":                 applyLegacy(p.data, into: &cfg)
            case "ClipPathGeometryBox":  applyGeometryBox(p.data, into: &cfg)
            default: break
            }
        }
        guard cfg.touched else { return nil }
        // Reference-box metrics only when something will actually clip.
        if cfg.shape != nil || cfg.legacy != nil {
            cfg.box = ClipBoxMetricsExtractor.extract(from: properties)
        }
        return cfg
    }

    // MARK: - ClipPath

    // IR shapes documented in fixtures/properties/effects/clip-path-*.
    private static func applyClipPath(_ data: IRValue, into cfg: inout ClipConfig) {
        // Bare string shapes: "none" or "#svgId".
        if let s = data.stringValue {
            // Explicit type qualification (retro R5, audit A6#4): `shape`
            // is `ClipShape?`, so a bare `.none` here was Optional.none —
            // ClipShape.none was never constructed anywhere and the
            // ClipConfig contract ("nil ≡ not set; .some(.none) ≡ explicit
            // `clip-path: none`", css-masking-1 §5.1 initial value) did not
            // exist at runtime; ClipApplier's `.none` arm and
            // RootCanvasClip's `.some(.none)` arm were dead. Pinned by
            // ClipNoneKeywordTests.
            if s == "none" { cfg.shape = ClipShape.none; cfg.touched = true; return }
            if s.hasPrefix("#") {
                cfg.shape = .url(id: String(s.dropFirst()))
                cfg.touched = true
                return
            }
            return
        }
        guard case .object(let o) = data else { return }

        // Geometry-box-only (or box + shape combo). css-masking-1 §5.1:
        // the keyword picks the REFERENCE BOX the shape resolves against
        // — or IS the clip when no shape follows. Wave 46 (lane Y4): the
        // keyword used to be read and dropped here ("documented TODO"),
        // so `circle(farthest-side) content-box` clipped the 180px border
        // box instead of the 100px content box (WPT contentBox-1a) and
        // `polygon(…) margin-box` kept only the roof (geometryBox-2).
        if let box = o["geometry-box"]?.stringValue {
            cfg.geometryBox = ClipBoxMetricsExtractor.parseGeometryBox(box)
            if let shape = o["shape"], case .object(let inner) = shape {
                cfg.shape = parseShape(inner, into: &cfg)
            } else {
                cfg.shape = .geometryBoxOnly(box: box)
            }
            cfg.touched = true
            return
        }

        // Bare-shape forms.
        cfg.shape = parseShape(o, into: &cfg)
        cfg.touched = true
    }

    // Dispatcher for `{ "type": "inset|circle|ellipse|polygon|path|rect|xywh", ... }`.
    // `cfg` receives side-channel facts a shape carries beyond its
    // geometry (today: the path() fill rule).
    private static func parseShape(_ o: [String: IRValue], into cfg: inout ClipConfig) -> ClipShape? {
        // Wave 61: a share beside a length has its points only with the box.
        guard ClipShares.waits(o) else { return shape(of: o, into: &cfg) }
        if ClipShares.readable(o) { return .shares(o) }
        // As a property that was never declared (css-values-4 §10.1), and never an empty clip.
        PropertyTracker.logOnce(key: "clip-path:unreadable", message: "clip-path: a length of \(o) cannot be read: no clip")
        return nil
    }

    /// The shape of a wire whose lengths are pixels or plain percentages.
    static func shape(of o: [String: IRValue], into cfg: inout ClipConfig) -> ClipShape? {
        guard let t = o["type"]?.stringValue else { return nil }
        switch t {
        case "inset":
            // Four side lengths + optional "round" corner radius. The
            // `round` value can be either an absolute length (px) or a
            // CSS percentage. Per CSS Backgrounds 3 §5.2 a percentage
            // resolves to that fraction of the box's *width* on the X
            // axis and *height* on the Y axis — but the SwiftUI Path
            // call site uses a single radius, so we pass the fraction
            // through and let the InsetShape pick min(width,height) at
            // draw time (matches the prior simplification on Android).
            let roundBlob = o["round"]
            let roundPx: CGFloat = lenPx(roundBlob).map { CGFloat($0) } ?? 0
            // Pull a percentage radius out using the same accessor
            // pattern the rest of this file uses (stringValue /
            // doubleValue / objectValue) — earlier sketch reached for
            // pattern-binds that don't exist on this IRValue type.
            let roundPct: CGFloat? = {
                guard let rb = roundBlob?.objectValue,
                      let orig = rb["original"]?.objectValue,
                      orig["u"]?.stringValue == "PERCENT",
                      let v = orig["v"]?.doubleValue else { return nil }
                return CGFloat(v) / 100.0
            }()
            // Wave 46 (lane Y4): percent SIDES ride along as fractions
            // of the reference box the same way — the IRLength
            // `{original:{v,u:PERCENT}}` form has no px, so lenPx read 0
            // and `inset(80% 0 0)` clipped nothing away.
            let sides = ClipInsetSides(
                top: CGFloat(lenPx(o["t"]) ?? 0), right: CGFloat(lenPx(o["r"]) ?? 0),
                bottom: CGFloat(lenPx(o["b"]) ?? 0), left: CGFloat(lenPx(o["l"]) ?? 0),
                topFraction: percentFraction(o["t"]), rightFraction: percentFraction(o["r"]),
                bottomFraction: percentFraction(o["b"]), leftFraction: percentFraction(o["l"]))
            return .inset(sides: sides, cornerRadius: roundPx, cornerRadiusFraction: roundPct,
                          corners: ClipRoundCorners.fromWire(o["roundCorners"]))
        case "circle":
            // Four shapes can land here, all from ClipPathShapeSerializer
            // (src/main/kotlin/app/irmodels/properties/effects/ClipPathSerializers.kt:63-67)
            // post-deepFlatten (src/main/kotlin/app/irmodels/IRPropertySerializer.kt:154-188):
            //   • flattened px:        `{ type:"circle", px:N }`
            //   • flattened percent:   `{ type:"circle", original:{v:N,u:"PERCENT"} }`
            //   • wrapped length:      `{ type:"circle", r:{...IRLength}, pos?:{x,y} }`
            //   • wrapped keyword:     `{ type:"circle", r:"closest-side"|"farthest-side", pos?:{x,y} }`
            //
            // The keyword form is the new variant added in swarm-003
            // clip-path-borderBox-1a — `circle(farthest-side)` previously
            // dropped the keyword at parse and arrived here as
            // `{type:"circle"}` with no radius field at all. Now the
            // serializer routes the keyword as a JSON string primitive
            // at the `r` key, which we discriminate via `stringValue` /
            // `objectValue` below.
            if let px = o["px"]?.doubleValue {
                // Flattened-px form. Center defaults to (0.5, 0.5) since
                // deepFlatten only fires when there's no `pos` sibling.
                return .circle(radius: CGFloat(px), radiusKind: .length,
                               cx: .center, cy: .center)
            }
            if let orig = o["original"]?.objectValue,
               let vv = orig["v"]?.doubleValue,
               orig["u"]?.stringValue == "PERCENT" {
                // Flattened-percent form. Same default-center reasoning as above.
                return .circle(radius: CGFloat(vv / 100.0), radiusKind: .percent,
                               cx: .center, cy: .center)
            }
            // Wrapped form (multi-field, deepFlatten skipped). Could be
            // either a length object OR a keyword string primitive.
            let (r, kind) = extractShapeRadius(o["r"])
            let (cx, cy) = extractPosition(o)
            return .circle(radius: CGFloat(r), radiusKind: kind,
                           cx: cx, cy: cy)
        case "ellipse":
            // Per-axis dispatch — each axis can independently be length,
            // percent, or keyword.
            let (rx, rxKind) = extractShapeRadius(o["rx"])
            let (ry, ryKind) = extractShapeRadius(o["ry"])
            let (cx, cy) = extractPosition(o)
            return .ellipse(rx: CGFloat(rx), ry: CGFloat(ry),
                            rxKind: rxKind, ryKind: ryKind,
                            cx: cx, cy: cy)
        case "polygon":
            // Per CSS Shapes 2 §3.1.4 a polygon vertex is a
            // `<length-percentage>` pair. IRLengthPercentageSerializer
            // emits an axis as either a raw JSON number (percentage,
            // legacy compat shape) or an IRLength object such as
            // `{"px": 100}` (new length form — unlocks WPT fixtures
            // like clip-path-blending-offset which use px coordinates).
            // We dispatch on IRValue's case per axis so old percent
            // polygons keep byte-identical behaviour and new mixed-unit
            // polygons render correctly.
            guard let pts = o["points"]?.arrayValue else { return nil }
            let points = pts.compactMap { pv -> PolygonPoint? in
                guard case .object(let p) = pv,
                      let xAxis = polygonAxis(p["x"]),
                      let yAxis = polygonAxis(p["y"]) else { return nil }
                return PolygonPoint(x: xAxis, y: yAxis)
            }
            return .polygon(points: points)
        case "path":
            // css-shapes-1 §3.1 `path(<fill-rule>?, <string>)` — the IR
            // `rule` key ("nonzero" / "evenodd") is the function's own
            // fill rule (WPT clip-path-path-002 is `path(evenodd, …)`),
            // independent of the `clip-rule` property.
            if let rule = o["rule"]?.stringValue?.lowercased() {
                cfg.pathFillRule = rule == "evenodd" ? .evenodd : .nonzero
            }
            return .path(data: o["d"]?.stringValue ?? "")
        case "rect":
            // top/right/bottom/left — "auto" allowed, else a length.
            return .rect(top:    autoOrPx(o["t"]),
                         right:  autoOrPx(o["r"]),
                         bottom: autoOrPx(o["b"]),
                         left:   autoOrPx(o["l"]),
                         cornerRadius: CGFloat(lenPx(o["round"]) ?? 0),
                         corners: ClipRoundCorners.fromWire(o["roundCorners"]))
        case "xywh":
            return .xywh(x: CGFloat(lenPx(o["x"]) ?? 0),
                         y: CGFloat(lenPx(o["y"]) ?? 0),
                         w: CGFloat(lenPx(o["w"]) ?? 0),
                         h: CGFloat(lenPx(o["h"]) ?? 0),
                         cornerRadius: CGFloat(lenPx(o["round"]) ?? 0),
                         corners: ClipRoundCorners.fromWire(o["roundCorners"]))
        default:
            return nil
        }
    }

    // ShapeRadius extraction — CSS Shapes 1 §3.1 `<shape-radius>` =
    // `<length-percentage> | closest-side | farthest-side`. Three wire
    // forms produced by ShapeRadiusSerializer (src/main/kotlin/app/
    // irmodels/properties/effects/ClipPathSerializers.kt) land here:
    //   - JSON string primitive ("closest-side" / "farthest-side") →
    //     keyword variant. Returns radius=0 because the resolution
    //     happens against the rendered rect (closest- and farthest-side
    //     are computed in CircleClip / EllipseClip at draw time).
    //   - JSON object with `px` → absolute length in points.
    //   - JSON object with `original.{v, u:"PERCENT"}` → percentage as a
    //     0…1 fraction.
    //   - Anything else / missing → default to ClosestSide so the
    //     resulting clip still renders sensibly (matches CSS spec
    //     default for an omitted radius).
    private static func extractShapeRadius(_ v: IRValue?) -> (Double, ShapeRadiusKind) {
        guard let v = v else { return (0, .closestSide) }
        // Keyword branch — JSON string primitive at the `r` key.
        if let s = v.stringValue {
            switch s.lowercased() {
            case "closest-side": return (0, .closestSide)
            case "farthest-side": return (0, .farthestSide)
            case "closest-corner": return (0, .closestCorner)
            case "farthest-corner": return (0, .farthestCorner)
            default:
                // Unknown keyword — fall through to the spec default
                // rather than silently rendering a 0-radius clip.
                return (0, .closestSide)
            }
        }
        // Length / percent branch — IRLength JSON object.
        guard case .object(let o) = v else { return (0, .closestSide) }
        if let px = o["px"]?.doubleValue { return (px, .length) }
        if let orig = o["original"]?.objectValue,
           let vv = orig["v"]?.doubleValue,
           orig["u"]?.stringValue == "PERCENT" { return (vv / 100.0, .percent) }
        return (0, .closestSide)
    }

    // The `at <position>` clause of a circle / ellipse. The bag is normally
    // `pos`; when the shape declares no radius it is the shape's only object
    // field and the converter's deepFlatten inlines its `x` / `y` next to
    // `type` (`circle(at 20px 30px)`), so both spellings are read — the same
    // rule as Android's positionObject. No clause: the 50% 50% default.
    private static func extractPosition(_ shape: [String: IRValue]) -> (ClipAxisPosition, ClipAxisPosition) {
        let pos: [String: IRValue]
        if let wrapped = shape["pos"]?.objectValue {
            pos = wrapped
        } else if shape["x"]?.objectValue != nil, shape["y"]?.objectValue != nil {
            pos = shape
        } else {
            return (.center, .center)
        }
        return (axisPosition(pos["x"], farEdge: pos["xEdge"]?.stringValue == "right"),
                axisPosition(pos["y"], farEdge: pos["yEdge"]?.stringValue == "bottom"))
    }

    // One axis: points, a percent of the extent, or — for a unit this
    // extractor has no metrics to resolve (em, vw …) — the centre, as before.
    private static func axisPosition(_ v: IRValue?, farEdge: Bool) -> ClipAxisPosition {
        guard let o = v?.objectValue else { return .center }
        if let px = o["px"]?.doubleValue {
            return ClipAxisPosition(px: CGFloat(px), fromFarEdge: farEdge)
        }
        if let f = percentFraction(v) {
            return ClipAxisPosition(fraction: f, fromFarEdge: farEdge)
        }
        return .center
    }

    /// Decode a single polygon axis into a [PolygonAxis] case. Mirrors the
    /// per-axis dispatch in the web (`ClipPathExtractor.ts`) and Android
    /// (`ClipPathExtractor.kt`) engines so the three platforms stay in
    /// lock-step on this wire format:
    ///  - `.int` / `.double` primitive → percentage (legacy form,
    ///    matches the pre-fix `{x:50.0, y:50.0}` shape)
    ///  - `.object` with `px` key → absolute length in points
    ///  - `.object` with `original.{v,u==PERCENT}` → percentage from
    ///    an IRLength wrapper (covers the corner case where the parser
    ///    routes a percent through Length(IRLength.PERCENT))
    /// Returns nil only when the axis JSON is missing/unreadable; the
    /// caller drops the whole vertex.
    private static func polygonAxis(_ v: IRValue?) -> PolygonAxis? {
        guard let v = v else { return nil }
        switch v {
        case .int(let i):     return .percent(CGFloat(i))
        case .double(let d):  return .percent(CGFloat(d))
        case .object(let o):
            // Absolute pixel length — the new form.
            if let px = o["px"]?.doubleValue {
                return .length(CGFloat(px))
            }
            // Wrapped-percent length (defensive — extracts `50%` if the
            // IR routed it through IRLength rather than IRPercentage).
            if let orig = o["original"]?.objectValue,
               let vv = orig["v"]?.doubleValue,
               orig["u"]?.stringValue == "PERCENT" {
                return .percent(CGFloat(vv))
            }
            // Other relative units (em/rem/vw…): no resolution without
            // runtime metrics, degrade to 0 length so neighbouring
            // vertices still render correctly.
            return .length(0)
        default:
            return nil
        }
    }

    /// `{original:{v, u:"PERCENT"}}` → v/100, else nil (px or absent).
    static func percentFraction(_ v: IRValue?) -> CGFloat? {
        guard let o = v?.objectValue, let orig = o["original"]?.objectValue,
              orig["u"]?.stringValue == "PERCENT",
              let vv = orig["v"]?.doubleValue else { return nil }
        return CGFloat(vv) / 100
    }

    // Rect allows literal "auto" in any component → nil; else a length.
    private static func autoOrPx(_ v: IRValue?) -> CGFloat? {
        if v?.stringValue == "auto" { return nil }
        return lenPx(v).map { CGFloat($0) }
    }

    // Small shared helper for `{ "px": N }` + nested wrapper shape.
    private static func lenPx(_ v: IRValue?) -> Double? {
        guard let v = v else { return nil }
        if case .object(let o) = v {
            if let d = o["px"]?.doubleValue { return d }
        }
        return v.doubleValue
    }

    // MARK: - ClipRule

    private static func applyRule(_ data: IRValue, into cfg: inout ClipConfig) {
        guard let s = data.stringValue else { return }
        // Qualify explicitly — `ClipRule.none` doesn't exist but a future
        // enum could add it. Explicit name prevents the Optional `.none`
        // pitfall from creeping in if the enum grows.
        switch s {
        case "NONZERO": cfg.rule = ClipRule.nonzero
        case "EVENODD": cfg.rule = ClipRule.evenodd
        default: return
        }
        cfg.touched = true
    }

    // MARK: - Legacy `clip`

    private static func applyLegacy(_ data: IRValue, into cfg: inout ClipConfig) {
        guard case .object(let o) = data else { return }
        switch o["type"]?.stringValue {
        case "auto":
            cfg.legacy = .auto
            cfg.touched = true
        case "rect":
            // Missing key in the IR means CSS `auto` for that edge
            // (see ClipPropertyParser.kt — `auto` → null). Pass `nil`
            // through so the applier can resolve against rect.size.
            func optPx(_ k: String) -> CGFloat? {
                return o[k].flatMap { lenPx($0).map { CGFloat($0) } }
            }
            cfg.legacy = .rect(
                top:    optPx("top"),
                right:  optPx("right"),
                bottom: optPx("bottom"),
                left:   optPx("left"))
            cfg.touched = true
        default: break
        }
    }

    // MARK: - ClipPathGeometryBox (reserved; parser folds this into ClipPath today)

    private static func applyGeometryBox(_ data: IRValue, into cfg: inout ClipConfig) {
        // Only reached if the IR emits a standalone property — currently
        // the parser folds geometry-box into ClipPath. We touch the
        // config so the self-test can observe presence.
        if let s = data.stringValue {
            cfg.shape = .geometryBoxOnly(box: s.lowercased())
            cfg.touched = true
        }
    }
}
