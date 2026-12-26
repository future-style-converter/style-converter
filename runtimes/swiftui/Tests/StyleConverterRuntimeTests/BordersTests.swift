//
//  BordersTests.swift
//  StyleConverterRuntimeTests
//
//  XCTest port of the Phase 5 borders launch self-test (formerly
//  StyleEngine/borders/BordersSelfTest.swift): sides (width/colour
//  /style across physical + logical), radius (physical + logical +
//  elliptical), outline, box-shadow (multi-layer + inset), border-image
//  (source/slice/width/outset/repeat), and the three keyword-only
//  miscellaneous properties. Check bodies unchanged — every failure-
//  collection site survives 1:1; the print-PASS/FAIL summary becomes
//  one XCTFail per collected failure name.
//

import Foundation
import SwiftUI
import XCTest
// @testable: the Phase 5 extractors are internal to the runtime module.
@testable import StyleConverterRuntime

final class BordersTests: XCTestCase {

    // One test per section of the original self-test.
    func testSidesChecks()   { for failure in Self.runSidesChecks()   { XCTFail(failure) } }
    func testRadiusChecks()  { for failure in Self.runRadiusChecks()  { XCTFail(failure) } }
    func testOutlineChecks() { for failure in Self.runOutlineChecks() { XCTFail(failure) } }
    func testShadowChecks()  { for failure in Self.runShadowChecks()  { XCTFail(failure) } }
    func testImageChecks()   { for failure in Self.runImageChecks()   { XCTFail(failure) } }
    func testMiscChecks()    { for failure in Self.runMiscChecks()    { XCTFail(failure) } }

    // Width-conditional dashed intervals — the ONE shared helper both the
    // uniform fast path and the per-side Canvas path now consume (they
    // previously hard-coded 6w:4w vs 3w:2w and drifted). Pins the same
    // pairs as the Android test (BorderFidelityWave2Test) so the two
    // natives cannot diverge without a test failing on each side.
    func testDashedIntervals() {
        // Under 3px Chrome draws 3w on 2w off (BlinkDashRhythm).
        XCTAssertEqual(BorderSideApplier.dashedIntervals(width: 1), [3, 2])
        XCTAssertEqual(BorderSideApplier.dashedIntervals(width: 2), [6, 4])
        // Thick branch: at the fixture's w=5 Chromium paints ~10px on /
        // 5px off (~11 dashes on a 160px edge) — a 2w:1w rhythm.
        XCTAssertEqual(BorderSideApplier.dashedIntervals(width: 5), [10, 5])
        // Boundary: w=3 (CSS `medium`) is the first thick width — 2w:1w.
        XCTAssertEqual(BorderSideApplier.dashedIntervals(width: 3), [6, 3])
    }

    // A dashed outline's sides span the whole outer rectangle, like a border's.
    func testDashedOutlineSides() {
        let top = OutlineDashedView.sides(in: CGSize(width: 114, height: 54), width: 5)[0]
        XCTAssertEqual(top.0, CGPoint(x: 0, y: 2.5))
        XCTAssertEqual(top.1, CGPoint(x: 114, y: 2.5))
    }

    // Per-edge dash fitting — the edge must start AND end on a full dash
    // (Chromium adjusts the pair per edge; the fixed nominal rhythm
    // truncated the final dash mid-way at three corners). Pins the same
    // values as the Android test (BorderFidelityWave3Test) so the two
    // natives share one fit rule.
    func testFittedDashIntervals() {
        // Exact fit: 160pt edge at w=5 → 11 dashes + 10 gaps = 160
        // exactly with the nominal [10, 5]; scale stays 1.0.
        XCTAssertEqual(BorderSideApplier.fittedDashIntervals(length: 160, width: 5), [10, 5])
        // Non-exact: the dash keeps its length, only the gap stretches.
        let fitted = BorderSideApplier.fittedDashIntervals(length: 97, width: 5)
        XCTAssertEqual(fitted[0], 10, accuracy: 0.001)
        XCTAssertEqual(fitted[1], 4.5, accuracy: 0.001)
        // css-writing-modes/inline-box-orthogonal-child-with-margins: the 1px
        // dashed frame, 200px tall, is 40 dashes of 3.
        let frame = BorderSideApplier.fittedDashIntervals(length: 200, width: 1)
        XCTAssertEqual(frame[0], 3, accuracy: 0.001)
        XCTAssertEqual(frame[1], 2.0513, accuracy: 0.001)
        // Short sides, as Chrome 155 paints them.
        XCTAssertEqual(BorderSideApplier.fittedDashIntervals(length: 40, width: 10), [40, 0])
        XCTAssertEqual(BorderSideApplier.fittedDashIntervals(length: 40, width: 8), [16, 8])
        // Edge shorter than one dash → the lone dash spans it (solid).
        XCTAssertEqual(BorderSideApplier.fittedDashIntervals(length: 8, width: 5)[0],
                       8, accuracy: 0.001)
        // Degenerate zero-length edge falls back to the nominal rhythm
        // so callers never see NaN intervals.
        XCTAssertEqual(BorderSideApplier.fittedDashIntervals(length: 0, width: 5), [10, 5])
    }

    // Per-side dotted dot fitting — port of Android's dottedDotCount.
    // Pins the same shapes as BorderFidelityWave2Test on Android so the
    // natives cannot disagree on a dot count (a one-dot delta puts the
    // whole edge out of phase against the web capture).
    func testDottedDotCount() {
        // Borders_C01 shape: 240px side, 8px dots → (240-8)/16 = 14.5
        // pitches; round-half-UP gives 15 pitches → 16 dots (Chromium).
        XCTAssertEqual(BorderSideApplier.dottedDotCount(length: 240, width: 8), 16)
        // Borders_C04 shape: 200px side, 6px dots → 17 dots.
        XCTAssertEqual(BorderSideApplier.dottedDotCount(length: 200, width: 6), 17)
        // Degenerate shapes: one dot when the edge fits only itself,
        // nothing on zero-length edges or zero-width dots.
        XCTAssertEqual(BorderSideApplier.dottedDotCount(length: 6, width: 6), 1)
        XCTAssertEqual(BorderSideApplier.dottedDotCount(length: 0, width: 6), 0)
        XCTAssertEqual(BorderSideApplier.dottedDotCount(length: 100, width: 0), 0)
    }

    // css-align WPT ref pins (wave 35, lane B8) — byte-parallel twin of
    // BorderFidelityWave2Test's `css-align …` cases on Android.
    //
    // The css-align abspos first-12 all frame their static-position boxes
    // with `.block { border: 5px dotted blue }`, so the section's frozen
    // Chromium refs are a SECOND, independent oracle for this painter —
    // one measured before the section ever entered a device run. Dot
    // lattices read straight off
    //   tools/wpt/refs/9b5435e5…/white-black-ink-font-lh-imgpad-htmlpins/
    //     css-align/abspos__justify-self-static-position-001.png
    //     css-align/abspos__align-self-static-position-001.png
    // by counting the blue (0,0,255) runs on the border centre rows/cols.
    func testDottedLatticeMatchesCssAlignRefs() {
        // justify-self-static-position-001: .block is 80x80 content + 5px
        // borders = 90x90 outer. Ref dot LEFT edges on the top border row:
        // 67 77 86 95 105 114 124 133 143 152 → 10 dots, first flush with
        // the box's outer left. The left border column repeats it:
        // 17 27 36 45 55 64 74 83 93 102 — the same 10-dot lattice.
        let n90 = BorderSideApplier.dottedDotCount(length: 90, width: 5)
        XCTAssertEqual(n90, 10)
        // Pitch = (90 - 5) / 9 = 9.444 — matches the ref's alternating
        // 9/10px integer starts (mean 9.44 across the nine intervals).
        XCTAssertEqual(BorderSideApplier.dottedDotStep(length: 90, width: 5, count: n90),
                       9.4444, accuracy: 0.001)
        // SECOND witness for the half-up rounding: (90 - 5) / (2 x 5) = 8.5
        // pitches EXACTLY — the same tie the Borders_C01 fix was made for,
        // at a completely different scale. Ties-to-even would paint 9 dots
        // and phase-shift the edge from the second dot on.
        XCTAssertEqual(BorderSideApplier.dottedDotCount(length: 90, width: 5), 10)

        // align-self-static-position-001: .block is width:75% height:50% of
        // a 100x100 container → 75x50 content + 5px borders = 85x60 outer.
        // Ref top-border dot lefts: 67 77 87 97 107 117 127 137 147 → 9
        // dots at a dead-exact 10px pitch.
        let horiz = BorderSideApplier.dottedDotCount(length: 85, width: 5)
        XCTAssertEqual(horiz, 9)
        XCTAssertEqual(BorderSideApplier.dottedDotStep(length: 85, width: 5, count: horiz),
                       10, accuracy: 0.001)
        // Ref left-border dot tops: 17 26 35 45 54 63 72 → 7 dots at
        // (60 - 5) / 6 = 9.167 (the ref's 9/9/10/9/9/9 integer starts).
        let vert = BorderSideApplier.dottedDotCount(length: 60, width: 5)
        XCTAssertEqual(vert, 7)
        XCTAssertEqual(BorderSideApplier.dottedDotStep(length: 60, width: 5, count: vert),
                       9.1667, accuracy: 0.001)

        // dottedDotStep must not divide by (count - 1) == 0 — the
        // single-dot branch in drawDotted never reads it, but the helper
        // is callable, so the guard is pinned here.
        XCTAssertEqual(BorderSideApplier.dottedDotStep(length: 6, width: 6, count: 1), 0)
    }

    // Blink Dark()/Light() 3D palette (color.cc) — dark band scales
    // every channel by the SUBTRACTIVE multiplier max(0, (v−0.33)/v)
    // with v = max channel; light band is the declared colour except
    // black, which falls back to Blink's kLightenedBlack rgb(84,84,84).
    // Mirrors the Android shade() test so the groove/ridge/inset/outset
    // bands stay identical across natives.
    func testShadePalette() {
        let base = Color(red: 239.0 / 255.0, green: 100.0 / 255.0,
                         blue: 50.0 / 255.0, opacity: 0.8)
        // Light band: exactly the declared colour, no blend.
        XCTAssertEqual(BorderSideApplier.shade(base, light: true), base)
        // Dark band: read back components via UIColor bridging (same
        // conversion the applier itself uses). v = 239/255 here, so the
        // multiplier is (0.937−0.33)/0.937 = 0.648 — the point the old
        // flat ×0.65 was measured at, so these three pins carry over.
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        XCTAssertTrue(UIColor(BorderSideApplier.shade(base, light: false))
            .getRed(&r, green: &g, blue: &b, alpha: &a))
        XCTAssertEqual(r * 255, 155, accuracy: 1)   // 239 × 0.648 ≈ 155
        XCTAssertEqual(g * 255, 65, accuracy: 1)    // 100 × 0.648 ≈ 65
        XCTAssertEqual(b * 255, 32.5, accuracy: 1)  // 50 × 0.648 ≈ 32.4
        XCTAssertEqual(a, 0.8, accuracy: 0.001)     // alpha untouched
    }

    // The two points where Blink's model DIVERGES from the old flat
    // ×0.65 — a mid grey (subtractive shift darkens it twice as hard)
    // and black (light band falls back to kLightenedBlack instead of
    // collapsing both bands to black).
    func testShadeBlinkModelDivergesFromFlatMultiplier() {
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        // Mid grey 0.5: Dark() = 0.5 − 0.33 = 0.17 (flat ×0.65 gave 0.325).
        let grey = Color(red: 0.5, green: 0.5, blue: 0.5, opacity: 1)
        XCTAssertTrue(UIColor(BorderSideApplier.shade(grey, light: false))
            .getRed(&r, green: &g, blue: &b, alpha: &a))
        XCTAssertEqual(r, 0.17, accuracy: 0.005)
        XCTAssertEqual(g, 0.17, accuracy: 0.005)
        XCTAssertEqual(b, 0.17, accuracy: 0.005)
        // Black: dark band clamps at black (max(0, ·))…
        let black = Color(red: 0, green: 0, blue: 0, opacity: 1)
        XCTAssertTrue(UIColor(BorderSideApplier.shade(black, light: false))
            .getRed(&r, green: &g, blue: &b, alpha: &a))
        XCTAssertEqual(r, 0, accuracy: 0.001)
        // …and the LIGHT band lifts to rgb(84,84,84) so `groove black`
        // still shows two bands (Blink Color::Light() black fast path).
        XCTAssertTrue(UIColor(BorderSideApplier.shade(black, light: true))
            .getRed(&r, green: &g, blue: &b, alpha: &a))
        XCTAssertEqual(r * 255, 84, accuracy: 1)
        XCTAssertEqual(g * 255, 84, accuracy: 1)
        XCTAssertEqual(b * 255, 84, accuracy: 1)
    }

    // Blink per-side 3D band order for groove/ridge: each half is a
    // sub-border (groove = inset-outer + outset-inner, ridge inverted)
    // darkened via `dark ⇔ (side==top||side==left) == (substyle==inset)`
    // — so bottom/right sides INVERT the band order. The wave-2 code
    // painted the top/left order on all four sides; this truth table
    // pins all 2 styles × 2 side classes.
    func testGrooveRidgePerSideBands() {
        let base = Color(red: 0.8, green: 0.4, blue: 0.2, opacity: 1)
        let dark = BorderSideApplier.shade(base, light: false)
        let light = BorderSideApplier.shade(base, light: true)
        // groove, top/left: dark outer + light inner (carved in).
        let gTL = BorderSideApplier.grooveRidgeBandColours(
            style: .groove, isTopLeft: true, base: base)
        XCTAssertEqual(gTL.outer, dark)
        XCTAssertEqual(gTL.inner, light)
        // groove, bottom/right: INVERTED — light outer + dark inner.
        let gBR = BorderSideApplier.grooveRidgeBandColours(
            style: .groove, isTopLeft: false, base: base)
        XCTAssertEqual(gBR.outer, light)
        XCTAssertEqual(gBR.inner, dark)
        // ridge is the exact inverse of groove on the same side.
        let rTL = BorderSideApplier.grooveRidgeBandColours(
            style: .ridge, isTopLeft: true, base: base)
        XCTAssertEqual(rTL.outer, light)
        XCTAssertEqual(rTL.inner, dark)
        let rBR = BorderSideApplier.grooveRidgeBandColours(
            style: .ridge, isTopLeft: false, base: base)
        XCTAssertEqual(rBR.outer, dark)
        XCTAssertEqual(rBR.inner, light)
    }

    // Routing pin for uniform dashed/dotted borders (wave-2 regression
    // guard): any non-zero border-radius routes to the continuous
    // rounded strokeBorder perimeter (phase accrual is the lesser evil
    // on rounded corners); radius zero keeps the per-side Canvas with
    // its Chromium-style per-edge pattern reset.
    func testDashedDottedRadiusRouting() {
        // Uniform 4pt dashed border on all four sides.
        let dashed = BorderSideConfig(width: 4, color: nil, style: .dashed)
        let cfg = AllBordersConfig(top: dashed, end: dashed,
                                   bottom: dashed, start: dashed)
        // Non-zero radius (one rounded corner suffices — hasAny).
        var rounded = BorderRadiusConfig()
        rounded.topLeft = BorderRadiusCorner(uniform: 8)
        // radius>0 → continuous strokeBorder perimeter.
        XCTAssertTrue(BorderSideApplier.usesRoundedDashPerimeter(
            cfg: cfg, radius: rounded))
        // radius==0 (all-square config OR nil) → per-side Canvas.
        XCTAssertFalse(BorderSideApplier.usesRoundedDashPerimeter(
            cfg: cfg, radius: BorderRadiusConfig()))
        XCTAssertFalse(BorderSideApplier.usesRoundedDashPerimeter(
            cfg: cfg, radius: nil))
        // Dotted routes identically to dashed.
        let dotted = BorderSideConfig(width: 4, color: nil, style: .dotted)
        let dottedCfg = AllBordersConfig(top: dotted, end: dotted,
                                         bottom: dotted, start: dotted)
        XCTAssertTrue(BorderSideApplier.usesRoundedDashPerimeter(
            cfg: dottedCfg, radius: rounded))
        // Solid never takes the dash perimeter (it has its own path B).
        let solid = BorderSideConfig(width: 4, color: nil, style: .solid)
        let solidCfg = AllBordersConfig(top: solid, end: solid,
                                        bottom: solid, start: solid)
        XCTAssertFalse(BorderSideApplier.usesRoundedDashPerimeter(
            cfg: solidCfg, radius: rounded))
        // Non-uniform dashed needs the per-side Canvas even when rounded.
        var mixed = cfg
        mixed.bottom.width = 8
        XCTAssertFalse(BorderSideApplier.usesRoundedDashPerimeter(
            cfg: mixed, radius: rounded))
        // Recipe pins for the continuous path: dashed reuses the shared
        // nominal rhythm; dotted keeps the round-cap near-zero dash.
        XCTAssertEqual(BorderSideApplier.roundedDashStrokeStyle(.dashed, width: 5).dash,
                       [10, 5])
        let dotStyle = BorderSideApplier.roundedDashStrokeStyle(.dotted, width: 6)
        XCTAssertEqual(dotStyle.dash, [0.01, 12])
        XCTAssertEqual(dotStyle.lineCap, .round)
    }

    // MARK: - Helpers

    // Concise IRValue.object builder matching ColorBackgroundSelfTest.
    private static func obj(_ d: [String: IRValue]) -> IRValue { .object(d) }
    // Property list builder.
    private static func props(_ p: [(String, IRValue)]) -> [IRProperty] {
        p.map { IRProperty(type: $0.0, data: $0.1) }
    }
    // Static sRGB colour blob matching the IR contract.
    private static func srgb(_ r: Double, _ g: Double, _ b: Double,
                             _ a: Double? = nil) -> IRValue {
        var dict: [String: IRValue] = [
            "r": .double(r), "g": .double(g), "b": .double(b),
        ]
        if let a = a { dict["a"] = .double(a) }
        return obj(["srgb": obj(dict)])
    }

    // MARK: - Sides

    private static func runSidesChecks() -> [String] {
        var f: [String] = []
        // Physical widths + styles. All four sides, uniform.
        let c = BorderSideExtractor.extract(from: props([
            ("BorderTopWidth",    obj(["px": .double(3)])),
            ("BorderRightWidth",  obj(["px": .double(3)])),
            ("BorderBottomWidth", obj(["px": .double(3)])),
            ("BorderLeftWidth",   obj(["px": .double(3)])),
            ("BorderTopStyle",    .string("SOLID")),
            ("BorderRightStyle",  .string("SOLID")),
            ("BorderBottomStyle", .string("SOLID")),
            ("BorderLeftStyle",   .string("SOLID")),
            ("BorderTopColor",    srgb(1, 0, 0)),
            ("BorderRightColor",  srgb(1, 0, 0)),
            ("BorderBottomColor", srgb(1, 0, 0)),
            ("BorderLeftColor",   srgb(1, 0, 0)),
        ]))
        if c == nil { f.append("Sides: uniform config nil") }
        if c?.isUniform != true { f.append("Sides: isUniform false for identical sides") }
        if c?.top.width != 3 { f.append("Sides: top width != 3") }
        if c?.top.style != .solid { f.append("Sides: top style not .solid") }

        // Logical → physical mapping (LTR). BorderInlineStart should hit start.
        let log = BorderSideExtractor.extract(from: props([
            ("BorderInlineStartWidth", obj(["px": .double(4)])),
            ("BorderInlineStartStyle", .string("DASHED")),
        ]))
        if log?.start.width != 4 { f.append("Sides: logical inline-start width") }
        if log?.start.style != .dashed { f.append("Sides: logical inline-start style") }

        // Shorthand fan-out: BorderStyle applies to sides without explicit style.
        let sh = BorderSideExtractor.extract(from: props([
            ("BorderWidth", obj(["px": .double(2)])),
            ("BorderStyle", .string("DOUBLE")),
            ("BorderColor", srgb(0, 1, 0)),
        ]))
        if sh?.top.style != .double { f.append("Sides: shorthand style missed") }
        if sh?.end.width != 2 { f.append("Sides: shorthand width fan-out missed") }

        // Ten-keyword coverage — style parse.
        let keywords: [(String, BorderStyleValue)] = [
            ("NONE", .none), ("HIDDEN", .hidden), ("SOLID", .solid),
            ("DASHED", .dashed), ("DOTTED", .dotted), ("DOUBLE", .double),
            ("GROOVE", .groove), ("RIDGE", .ridge),
            ("INSET", .inset), ("OUTSET", .outset),
        ]
        for (raw, expected) in keywords {
            if extractBorderStyle(.string(raw)) != expected {
                f.append("Sides: keyword \(raw) parse")
            }
        }
        return f
    }

    // MARK: - Radius

    private static func runRadiusChecks() -> [String] {
        var f: [String] = []
        // Physical corners, 20pt each.
        let c = BorderRadiusExtractor.extract(from: props([
            ("BorderTopLeftRadius",     obj(["px": .double(20)])),
            ("BorderTopRightRadius",    obj(["px": .double(20)])),
            ("BorderBottomRightRadius", obj(["px": .double(20)])),
            ("BorderBottomLeftRadius",  obj(["px": .double(20)])),
        ]))
        if c?.topLeft.x != 20 { f.append("Radius: top-left x != 20") }
        if c?.hasAny != true { f.append("Radius: hasAny false") }
        if c?.maxRadius != 20 { f.append("Radius: maxRadius != 20") }

        // Elliptical "20 × 10".
        let ell = BorderRadiusExtractor.extract(from: props([
            ("BorderTopLeftRadius", obj([
                "x": obj(["px": .double(20)]),
                "y": obj(["px": .double(10)]),
            ])),
        ]))
        if ell?.topLeft.x != 20 || ell?.topLeft.y != 10 {
            f.append("Radius: elliptical x/y")
        }

        // Logical → physical mapping (LTR).
        let log = BorderRadiusExtractor.extract(from: props([
            ("BorderStartStartRadius", obj(["px": .double(8)])),
        ]))
        if log?.topLeft.x != 8 { f.append("Radius: logical start-start") }
        return f
    }

    // MARK: - Outline

    private static func runOutlineChecks() -> [String] {
        var f: [String] = []
        // Keyword-widths.
        let thin = OutlineExtractor.extract(from: props([
            ("OutlineWidth", obj(["type": .string("keyword"),
                                  "value": .string("THIN")])),
            ("OutlineStyle", .string("SOLID")),
        ]))
        if thin?.width != 1 { f.append("Outline: THIN != 1pt") }
        if thin?.style != .solid { f.append("Outline: style not solid") }
        if thin?.hasOutline != true { f.append("Outline: hasOutline false") }

        // Px width + offset + colour.
        let full = OutlineExtractor.extract(from: props([
            ("OutlineWidth",  obj(["type": .string("length"), "px": .double(5)])),
            ("OutlineStyle",  .string("DASHED")),
            ("OutlineColor",  srgb(0, 0, 1)),
            ("OutlineOffset", obj(["px": .double(4)])),
        ]))
        if full?.width != 5 || full?.offset != 4 { f.append("Outline: width/offset") }
        if full?.style != .dashed { f.append("Outline: dashed style") }
        if full?.color == nil { f.append("Outline: colour missing") }

        // Absent → nil.
        if OutlineExtractor.extract(from: props([])) != nil {
            f.append("Outline: absent should be nil")
        }
        return f
    }

    // MARK: - Shadow

    private static func runShadowChecks() -> [String] {
        var f: [String] = []
        // Empty array → nil (property present but no layers).
        if BoxShadowExtractor.extract(from: props([
            ("BoxShadow", .array([])),
        ])) != nil {
            f.append("Shadow: empty array should be nil")
        }

        // Single layer with spread + inset.
        let full = BoxShadowExtractor.extract(from: props([
            ("BoxShadow", .array([
                obj([
                    "x": obj(["px": .double(4)]),
                    "y": obj(["px": .double(6)]),
                    "blur": obj(["px": .double(10)]),
                    "spread": obj(["px": .double(2)]),
                    "c": srgb(0, 0, 0, 0.5),
                    "inset": .bool(true),
                ]),
            ])),
        ]))
        if full?.layers.count != 1 { f.append("Shadow: single layer missed") }
        if full?.layers.first?.inset != true { f.append("Shadow: inset flag lost") }
        if full?.layers.first?.spread != 2 { f.append("Shadow: spread lost") }

        // Multi-layer composition.
        let multi = BoxShadowExtractor.extract(from: props([
            ("BoxShadow", .array([
                obj(["x": obj(["px": .double(1)]), "y": obj(["px": .double(1)])]),
                obj(["x": obj(["px": .double(2)]), "y": obj(["px": .double(2)])]),
            ])),
        ]))
        if multi?.layers.count != 2 { f.append("Shadow: two-layer count") }

        // String fallback (calc expression) → nil.
        if BoxShadowExtractor.extract(from: props([
            ("BoxShadow", .string("calc(2px + 2px) 2px 8px #111")),
        ])) != nil {
            f.append("Shadow: string fallback should be nil")
        }
        return f
    }

    // MARK: - Image

    private static func runImageChecks() -> [String] {
        var f: [String] = []
        // `none` → nil via hasBorderImage.
        let none = BorderImageExtractor.extract(from: props([
            ("BorderImageSource", obj(["type": .string("none")])),
        ]))
        if none?.hasBorderImage == true { f.append("Image: none still has image") }

        // `url(border.png)` captured.
        let u = BorderImageExtractor.extract(from: props([
            ("BorderImageSource", obj(["type": .string("url"),
                                       "url": .string("border.png")])),
        ]))
        if case .url(let s) = u?.source ?? .none {
            if s != "border.png" { f.append("Image: url value") }
        } else { f.append("Image: url variant missed") }

        // Slice with fill.
        let sl = BorderImageExtractor.extract(from: props([
            ("BorderImageSlice", obj([
                "top":    obj(["type": .string("number"), "value": .double(30)]),
                "right":  obj(["type": .string("number"), "value": .double(30)]),
                "bottom": obj(["type": .string("number"), "value": .double(30)]),
                "left":   obj(["type": .string("number"), "value": .double(30)]),
                "fill":   .bool(true),
            ])),
        ]))
        if sl?.sliceFill != true { f.append("Image: fill flag lost") }
        if sl?.sliceTop?.value != 30 { f.append("Image: slice top value") }

        // Repeat split-axis.
        let rp = BorderImageExtractor.extract(from: props([
            ("BorderImageRepeat", obj([
                "horizontal": .string("REPEAT"),
                "vertical":   .string("STRETCH"),
            ])),
        ]))
        if rp?.repeatHorizontal != .repeatTile { f.append("Image: repeat H") }
        if rp?.repeatVertical != .stretch { f.append("Image: repeat V") }
        return f
    }

    // MARK: - Misc (box-decoration-break, corner-shape, border-boundary)

    private static func runMiscChecks() -> [String] {
        var f: [String] = []
        let m = BorderMiscExtractor.extract(from: props([
            ("BoxDecorationBreak", .string("CLONE")),
            ("CornerShape",        .string("BEVEL")),
        ]))
        if m?.decorationBreak != .clone { f.append("Misc: decoration-break CLONE") }
        if m?.cornerShape != .bevel { f.append("Misc: corner-shape BEVEL") }
        // Absent → nil.
        if BorderMiscExtractor.extract(from: props([])) != nil {
            f.append("Misc: absent should be nil")
        }
        return f
    }

    // Retro R6 (audit A7#2) — Blink's light-edge gate for the 3D border
    // styles, pinned with the SAME table the Compose twin pins
    // (BorderShadeBlinkGateTest), so the natives cannot drift again:
    // box_border_painter.cc CalculateBorderStyleColor lightens via
    // Color::Light() iff color_utils::GetContrastRatio(color, color.Dark())
    // < kMinimumBorderEdgeContrastRatio (1.75f), after an early-out for
    // red ≥ 150/255 or green ≥ 92/255; Dark() is 8-bit-quantised by
    // TRUNCATION first. The v = 0.33 grey is the divergence witness: the old
    // Compose gate lifted it (→ 0.66), the old iOS gate never lifted a 0.1 or
    // 0.2 grey; Blink lifts 0.1/0.2 (contrast 1.20/1.66) and keeps 0.33
    // (2.78). Proven able to fail: restoring the black-only rule in shade()
    // fails the 0.1 / 0.2 rows; dropping the early-out changes nothing in
    // this table (it is a shortcut of the gate) — the boundary is pinned by
    // the 0.33 row instead.
    func testLightBandLiftsBlinkGate() {
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        func rgb(_ c: Color) -> (CGFloat, CGFloat, CGFloat) {
            XCTAssertTrue(UIColor(c).getRed(&r, green: &g, blue: &b, alpha: &a))
            return (r, g, b)
        }
        func grey(_ v: CGFloat) -> Color { Color(red: v, green: v, blue: v, opacity: 1) }
        // ── the shared table: greys v = 0, 0.1, 0.2, 0.33, 0.463, 0.937 ──
        // v = 0: contrast 1.00 → lifts to kLightenedBlack; dark band black.
        XCTAssertTrue(BlinkBorderShade.lightBandLifts(r: 0, g: 0, b: 0))
        XCTAssertEqual(rgb(BorderSideApplier.shade(grey(0), light: true)).0 * 255, 84, accuracy: 0.5)
        XCTAssertEqual(rgb(BorderSideApplier.shade(grey(0), light: false)).0, 0, accuracy: 0.001)
        // v = 0.1: contrast(0.1 grey, black) = 1.20 < 1.75 → Light():
        // min(1, 0.43)/0.1 = 4.3 → 0.43.
        XCTAssertTrue(BlinkBorderShade.lightBandLifts(r: 0.1, g: 0.1, b: 0.1))
        XCTAssertEqual(rgb(BorderSideApplier.shade(grey(0.1), light: true)).0, 0.43, accuracy: 0.004)
        XCTAssertEqual(rgb(BorderSideApplier.shade(grey(0.1), light: false)).0, 0, accuracy: 0.001)
        // v = 0.2: contrast 1.66 < 1.75 → 0.53.
        XCTAssertTrue(BlinkBorderShade.lightBandLifts(r: 0.2, g: 0.2, b: 0.2))
        XCTAssertEqual(rgb(BorderSideApplier.shade(grey(0.2), light: true)).0, 0.53, accuracy: 0.004)
        // v = 0.33: dark band is black yet contrast 2.78 ≥ 1.75 → NOT lifted
        // (the divergence witness).
        XCTAssertFalse(BlinkBorderShade.lightBandLifts(r: 0.33, g: 0.33, b: 0.33))
        XCTAssertEqual(rgb(BorderSideApplier.shade(grey(0.33), light: true)).0, 0.33, accuracy: 0.004)
        XCTAssertEqual(rgb(BorderSideApplier.shade(grey(0.33), light: false)).0, 0, accuracy: 0.001)
        // v = 0.463 (revert-layer-015's rgb(118,118,118)): contrast 3.51 →
        // no lift; dark = 0.463 − 0.33 = 0.133.
        XCTAssertFalse(BlinkBorderShade.lightBandLifts(r: 0.463, g: 0.463, b: 0.463))
        XCTAssertEqual(BorderSideApplier.shade(grey(0.463), light: true), grey(0.463))
        XCTAssertEqual(rgb(BorderSideApplier.shade(grey(0.463), light: false)).0, 0.133, accuracy: 0.004)
        // v = 0.937 (the fieldset groove #efefef carrier): contrast 2.42 →
        // no lift; dark 0.607.
        XCTAssertFalse(BlinkBorderShade.lightBandLifts(r: 0.937, g: 0.937, b: 0.937))
        XCTAssertEqual(BorderSideApplier.shade(grey(0.937), light: true), grey(0.937))
        XCTAssertEqual(rgb(BorderSideApplier.shade(grey(0.937), light: false)).0, 0.607, accuracy: 0.004)
        // ── coloured rows ──
        // Dark blue (0.1, 0.1, 0.5): dark = ×0.34 → (0.034, 0.034, 0.17),
        // contrast 1.38 < 1.75 → Light(): min(1, 0.83)/0.5 = 1.66 →
        // (0.166, 0.166, 0.83). The old iOS gate returned the base here.
        XCTAssertTrue(BlinkBorderShade.lightBandLifts(r: 0.1, g: 0.1, b: 0.5))
        let blue = rgb(BorderSideApplier.shade(Color(red: 0.1, green: 0.1, blue: 0.5, opacity: 1), light: true))
        XCTAssertEqual(blue.0, 0.166, accuracy: 0.004)
        XCTAssertEqual(blue.1, 0.166, accuracy: 0.004)
        XCTAssertEqual(blue.2, 0.83, accuracy: 0.004)
        // currentColor green (0, 0.502, 0): early-out (green ≥ 92/255), and
        // the contrast (3.01) agrees; crimson rgb(220,20,60): early-out
        // (red ≥ 150/255), contrast 1.98; the wave-3 palette base
        // (239,100,50): early-out, contrast 2.07.
        XCTAssertFalse(BlinkBorderShade.lightBandLifts(r: 0, g: 0.5019608, b: 0))
        XCTAssertFalse(BlinkBorderShade.lightBandLifts(r: 220.0 / 255.0, g: 20.0 / 255.0, b: 60.0 / 255.0))
        XCTAssertFalse(BlinkBorderShade.lightBandLifts(r: 239.0 / 255.0, g: 100.0 / 255.0, b: 50.0 / 255.0))
        // ── the 8-bit-input flip row (retro round-2 F2 / F1, skeptic S3 defect 2) ──
        // v = 0.2137 grey — the ONE grey window where the raw and the packed
        // verdicts differ: on the raw floats the gate says NO (Dark() is black,
        // contrast (L(0.2137) + 0.05) / 0.05 = 1.7507 ≥ 1.75) but Compose
        // packs the channel to 54/255 = 0.2118 at construction, where the
        // contrast is 1.7378 < 1.75 → LIFT. Before the contract iOS returned
        // the base (0.2137) and Compose 0.5418 — 84/255 apart. Both natives
        // now take the PACKED verdict: light band = 54/255 + 0.33 = 0.54176
        // (Compose stores 138/255 = 0.5412, within the 0.5-LSB tolerance).
        // The Kotlin twin pins the identical row (BorderShadeBlinkGateTest,
        // round-2 F1) so the two tables cannot drift apart.
        let rawL = BlinkBorderShade.relativeLuminance(0.2137, 0.2137, 0.2137)
        XCTAssertGreaterThanOrEqual(BlinkBorderShade.contrastRatio(rawL, 0), 1.75, "raw floats: the gate would NOT lift")
        let packedL = BlinkBorderShade.relativeLuminance(54.0 / 255.0, 54.0 / 255.0, 54.0 / 255.0)
        XCTAssertLessThan(BlinkBorderShade.contrastRatio(packedL, 0), 1.75, "packed 54/255: the gate lifts")
        // pack8 is Compose's round-half-up store: 0.2137 · 255 = 54.49 → 54.
        XCTAssertEqual(BlinkBorderShade.pack8(0.2137), 54.0 / 255.0, accuracy: 1e-12)
        XCTAssertTrue(BlinkBorderShade.lightBandLifts(r: 0.2137, g: 0.2137, b: 0.2137), "the gate takes the packed verdict")
        // Tolerance 0.001 (¼ LSB) on purpose: it separates the packed Light()
        // input (54/255 + 0.33 = 0.54176) from a raw-input lift (0.2137 + 0.33
        // = 0.5437), so the pack in `shade` is pinned, not only the gate's.
        XCTAssertEqual(rgb(BorderSideApplier.shade(grey(0.2137), light: true)).0, 54.0 / 255.0 + 0.33, accuracy: 0.001)
        XCTAssertEqual(rgb(BorderSideApplier.shade(grey(0.2137), light: false)).0, 0, accuracy: 0.001)
        // ── the ported Chromium primitives ──
        // QuantizeTo8Bit truncates: 0.5 × nextafterf(256, 0) = 127.99999 →
        // 127 (rounding would give 128); 1.0 → 255; 0 → 0.
        XCTAssertEqual(BlinkBorderShade.quantizeTo8Bit(0.5), 127.0 / 255.0, accuracy: 1e-9)
        XCTAssertEqual(BlinkBorderShade.quantizeTo8Bit(1.0), 1.0, accuracy: 1e-9)
        XCTAssertEqual(BlinkBorderShade.quantizeTo8Bit(0.0), 0.0)
        // WCAG endpoints: white 1, black 0, contrast 21; symmetric; the
        // 0.04045 knee (Chromium's, not WCAG 2.0's 0.03928).
        XCTAssertEqual(BlinkBorderShade.relativeLuminance(1, 1, 1), 1.0, accuracy: 1e-6)
        XCTAssertEqual(BlinkBorderShade.relativeLuminance(0, 0, 0), 0.0)
        XCTAssertEqual(BlinkBorderShade.contrastRatio(1, 0), 21.0, accuracy: 1e-6)
        XCTAssertEqual(BlinkBorderShade.contrastRatio(0.2, 0.05), BlinkBorderShade.contrastRatio(0.05, 0.2))
        XCTAssertEqual(BlinkBorderShade.relativeLuminance(0.04, 0.04, 0.04), 0.04 / 12.92, accuracy: 1e-9)
        XCTAssertEqual(BlinkBorderShade.relativeLuminance(0.05, 0.05, 0.05), pow((0.05 + 0.055) / 1.055, 2.4), accuracy: 1e-9)
    }
}
