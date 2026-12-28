//
//  UAWidgetsGeometry.swift
//  StyleEngine/widgets — lane W2 (wave 20).
//
//  The PURE half of the UA-widget replica painter: Chromium-lookalike
//  form-control geometry as a platform-neutral paint plan. This file is
//  the CROSS-PLATFORM PIN TABLE: its Kotlin twin (runtimes/compose
//  .../widgets/UAWidgetsGeometry.kt) is byte-parallel — same constants,
//  same op order, same `pin` string encoding — and both unit suites
//  assert the IDENTICAL expected strings, so the two natives can never
//  drift apart silently.
//
//  Every number is MEASURED from the corpus-v4.1 browser-ref renders
//  (tools/wpt/refs/<hash>/white-black-ink-font-lh/css-ui/*.png, probed
//  at pixel level — appearance-auto-001 for the unchecked row,
//  accent-color-visited for the checked checkbox): Chromium's
//  light-scheme UA controls paint chrome #EFEFEF, border #767676 and
//  accent #0075FF. WPT-capture-mode-gated at the mount hooks — the
//  dark-stage 327 baseline never routes through this file.
//

import Foundation

/// Palette + geometry constants (see file header for the measurement
/// provenance) — same literals as the Kotlin twin, entry for entry.
enum UAWidgetsGeometry {
    // ── Palette (Chromium light-scheme UA controls, ref-probed) ────────
    static let CHROME: UInt32 = 0xFFEFEFEF  // button/track chrome fill
    static let BORDER: UInt32 = 0xFF767676  // hairline control border
    static let ACCENT: UInt32 = 0xFF0075FF  // default accent-color
    static let WHITE: UInt32 = 0xFFFFFFFF   // field interiors + check mark
    static let BLACK: UInt32 = 0xFF000000   // label ink (UA CanvasText)
    // A-RC4 (wave 22) — the radio ring's stroke width, re-probed. On the
    // ref the ring's WIDEST row (y139, the circle's horizontal tangent)
    // carries ink in exactly ONE column, x183 at #999999, and x182/x184
    // are pure white: total covered width ≈0.75px with the OUTER edge
    // sitting on x183.0, i.e. exactly the 13px box edge. The wave-20
    // 1.4px stroke around r=6 spans radius 5.3..6.7 — it bleeds 0.2px
    // OUTSIDE the atom box and paints two saturated #767676 columns per
    // side (the wave-21 Android capture reads 229/118/228 across
    // x176..178 where the ref reads a single 153). 1.0 around r=6 spans
    // 5.5..6.5: contained in the box, one column per side, closest match
    // available without also moving the ring radius off the box centre.
    static let RING_SW: CGFloat = 1.0

    // ── Box geometry (ref-probed, CSS px) ──────────────────────────────
    // NOTE on box sizes: the BORDER-BOX constants are aligned with lane
    // W3's UAWidgetIntrinsics (the agreed cross-lane coordination point)
    // so inline-flow atom slots and painted replicas are the SAME boxes.
    // Ink bands inside them are this file's own ref measurements.
    static let CHECK: CGFloat = 13       // checkbox/radio box (ref x158..170)
    static let CONTROL_H: CGFloat = 21   // button/textfield height (y17..37)
    // A-RC2/A-RC4: the button's total horizontal chrome band (1px border
    // + 7px padding per side). Ref-SOLVED off row 2, whose four boxes
    // chain through three gaps and pin P tightly: with Arial advances
    // (input-button 70.42, input-submit 72.62) and gap 4.5, the painted
    // border columns 204/289 (input-button), 294/382 (input-submit) and
    // 388 (input-reset) force P ∈ [15.98, 16.08] ⇒ 2 × 8. Row 1 then
    // falls out exactly: 37.07 + 16 = 53.07 wide at x29.48 → ref border
    // columns 29 and 82. Wave 20's 7 (P=14) was fitted against Inter
    // advances and under-sized every button by ~1px once the metrics
    // were corrected.
    static let BUTTON_PAD_X: CGFloat = 8
    static let RADIUS: CGFloat = 2       // button/checkbox corner radius
    static let FIELD_W: CGFloat = 153    // text/search field width (x87..239)
    static let FIELD_PAD_X: CGFloat = 4  // field text inset (glyphs from x91)
    static let FIELD_LINE_Y: CGFloat = 3   // top of the field's text line (border 2 + padding 1)
    static let FIELD_LINE_H: CGFloat = 15  // its height: Chromium's 13.33px control line
    // A-RC4: textarea border box, ref-probed borders at cols x16/x198
    // and rows y38/y73 → 183 × 36 (wave 20 read 184 off the inclusive
    // column count). Mirrors UAWidgetIntrinsics.textarea — same box.
    static let AREA_W: CGFloat = 183
    static let AREA_H: CGFloat = 36      // textarea height (W3 box; y38..73)
    static let RANGE_W: CGFloat = 129    // range border box (Blink UA width)
    static let RANGE_H: CGFloat = 21     // range box height (W3 control row)
    static let TRACK_W: CGFloat = 127    // track ink width (x19..146), centered
    static let TRACK_H: CGFloat = 8      // track ink height (y134..141 incl edges)
    // A-RC3: track inset from the box left. Wave 20 read the range box
    // as starting at the content origin and compensated with x3; the box
    // actually starts at 18 (content 16 + the UA `margin: 2px` this wave
    // restores in UAWidgetIntrinsics), and the ref's accent-fill left
    // edge probes x19.0 at row 137 → inset 1. The track is then
    // symmetric in the box: 1 + 127 + 1 = 129.
    static let TRACK_X: CGFloat = 1
    static let THUMB_R: CGFloat = 8      // range thumb radius (d16)
    static let BAR_H: CGFloat = 16       // progress/meter BOX height (W3)
    static let BAR_R: CGFloat = 4        // range track end radius (corner AA)
    static let PROGRESS_W: CGFloat = 160 // progress width (x16..175)
    static let METER_W: CGFloat = 80     // meter width (Blink 5em; ref cut)
    static let COLOR_W: CGFloat = 50     // color input width (x204..253)
    static let COLOR_H: CGFloat = 27     // color input height (W3 box)
    static let MENU_H: CGFloat = 19      // fix 4: menulist BOX height — ref
                                         // slab borders y132..150 = 19px
                                         // (probed at the white ref x280
                                         // column; the old 25px box with 21px
                                         // centered ink drew a taller slab
                                         // than Chromium's). Cross-lane: W3's
                                         // UAWidgetIntrinsics SELECT fixedHpx
                                         // pins the SAME 19 — the ink now IS
                                         // the box.
    // The menulist's label starts 5px in (border 1 + padding 4); the arrow
    // band after the label is 13px. Chromium makes the box a whole number of
    // pixels wide: ceil(widest option) + 18 — `getBoundingClientRect` gives 53
    // for "select" (34.83) and 93 for "a longer one" (74.12). Wave 58; the
    // older 17.42 came from a reference picture that has been retaken since.
    static let MENU_LABEL_X: CGFloat = 5
    static let MENU_ARROW_W: CGFloat = 13
    static let LIST_H: CGFloat = 70      // listbox height (W3 box; y80..149)
    static let LIST_ROW: CGFloat = 17    // listbox row advance ((70-2)/4)
    // A-RC2: the UA control font-size, now sourced from the shared metric
    // pin so the size the plan measures with and the size it draws with
    // can never diverge (Chromium's `-webkit-small-control` = 13.3333px).
    static let FONT: CGFloat = UAControlFontMetrics.CONTROL_FONT_PX
    // A-RC4: label placement is pinned as a BASELINE offset from the box
    // top, not a layout-box top offset. WHY: the top offset only lands
    // right for one face's ascent, and this wave changes the face — a
    // baseline is face-independent, and each painter subtracts its OWN
    // measured ascent. Ref-probed 15.0 on two independent controls of
    // the 21px family: the input-text value (box top 17, glyph bottoms
    // at y32, 'p' descender y33-34 → baseline 32) and the input-button
    // label (box top 59, baseline 74).
    static let LABEL_BASELINE_Y: CGFloat = 15
    // A-RC4: listbox first-option baseline — ref box top 80, the
    // "select-multiple" body ends y92 with bottom AA y93 → baseline 93.
    static let LIST_BASELINE_Y: CGFloat = 13
    // A-RC4: textarea content baseline — ref box top 38, "textarea"
    // body ends y52 with bottom AA y53 → baseline 53 → 15 (the same
    // 15 as the single-line controls; Blink pads both by border 1 + 2).
    static let AREA_BASELINE_Y: CGFloat = 15
    static let FILE_GAP: CGFloat = 4     // UA margin between the file button and its status text
    static let FILE_W: CGFloat = 253     // the file input's fixed width (measured, wave 58)
    // An image input without a picture: the 16px broken-image icon, then the
    // alternative text on a 15px line whose baseline is 12px down.
    static let IMAGE_ICON: CGFloat = 16
    static let IMAGE_BASELINE_Y: CGFloat = 12

    /// Fixed file-input strings (Chromium UA, en locale — the ref's).
    static let FILE_BUTTON = "Choose File"
    static let FILE_STATUS = "No file chosen"

    /// The replica kinds — one per distinct Chromium widget painting.
    enum Kind { case checkbox, radio, button, textfield, textarea, range,
                progress, meter, color, menulist, listbox, file, image, hidden }

    /// What a text field holds: plain text, one dot per character, or a date
    /// (wave 57; only UAControlStretch draws the date parts).
    enum Field { case text, password, date }

    /// Resolved paint inputs for one widget instance (twin of the Kotlin
    /// Spec — see that doc for field semantics).
    struct Spec {
        let kind: Kind
        var checked: Bool = false
        var fraction: CGFloat? = nil
        var label: String = ""
        var options: [String] = []
        var accent: UInt32 = UAWidgetsGeometry.ACCENT
        /// Wave 57 (L2 U5): a text field's ink and the fill behind its text
        /// line (UAPlaceholder decides both).
        var labelInk: UInt32 = UAWidgetsGeometry.BLACK
        var labelBand: UInt32? = nil
        var field: Field = .text
        /// The width of a text field with a `size` attribute (UAFieldSize).
        var fieldWidth: CGFloat? = nil
        /// Drawn in the colours of a dark scheme (DarkControls).
        var dark: Bool = false
    }

    /// Intrinsic border-box size — the component box the mount hook
    /// sizes to. `measure` is the platform's Inter width probe at FONT px
    /// (injected so this stays pure/XCTest-pinnable).
    static func intrinsicSize(spec: Spec, measure: (String) -> CGFloat) -> (w: CGFloat, h: CGFloat) {
        switch spec.kind {
        case .checkbox, .radio: return (CHECK, CHECK)
        // Button hugs its label plus the chrome padding band.
        case .button: return (measure(spec.label) + 2 * BUTTON_PAD_X, CONTROL_H)
        case .textfield: return (spec.fieldWidth ?? FIELD_W, CONTROL_H)
        case .textarea: return (AREA_W, AREA_H)
        case .range: return (RANGE_W, RANGE_H)
        case .progress: return (PROGRESS_W, BAR_H)
        case .meter: return (METER_W, BAR_H)
        case .color: return (COLOR_W, COLOR_H)
        // Menulist: as wide as its WIDEST option, not the shown one.
        case .menulist:
            let widest = max(measure(spec.label), spec.options.map(measure).max() ?? 0)
            return (widest.rounded(.up) + MENU_LABEL_X + MENU_ARROW_W, MENU_H)
        // Listbox: widest option + 3px text inset both sides.
        case .listbox: return ((spec.options.map(measure).max() ?? 0) + 6, LIST_H)
        case .file: return (FILE_W, CONTROL_H)
        // Image input with no src: the broken-image icon and the alt text.
        case .image: return (IMAGE_ICON + measure(spec.label), IMAGE_ICON)
        // display:none per the UA sheet — occupies nothing.
        case .hidden: return (0, 0)
        }
    }

    /// The paint plan — ordered back-to-front ops for one widget. Pure:
    /// the SwiftUI painter (UAWidgetView) only replays it.
    static func plan(spec: Spec, measure: (String) -> CGFloat) -> [UAWidgetOp] {
        let (w, h) = intrinsicSize(spec: spec, measure: measure)
        switch spec.kind {
        case .checkbox:
            if spec.checked {
                // Checked: accent-filled rounded box + white check mark, a
                // 2px stroke through (0.2, 0.5) (0.4, 0.7) (0.8, 0.2) of the
                // box (measured on Chromium at 8 dots per pixel).
                return [
                    .fillRRect(x: 0, y: 0, w: CHECK, h: CHECK, r: RADIUS, color: spec.accent),
                    .polyline(x1: 2.6, y1: 6.5, x2: 5.2, y2: 9.1, x3: 10.4, y3: 2.6, sw: 2, color: WHITE),
                ]
            }
            // Unchecked: white interior + hairline border only.
            return [
                .fillRRect(x: 0, y: 0, w: CHECK, h: CHECK, r: RADIUS, color: WHITE),
                .strokeRRect(x: 0.5, y: 0.5, w: CHECK - 1, h: CHECK - 1, r: RADIUS, color: BORDER),
            ]
        case .radio:
            if spec.checked {
                // Checked: accent donut as three concentric fills —
                // stroke-free so both natives rasterize identically: a
                // 1px ring and a dot of 0.3 times the box.
                return [
                    .fillCircle(cx: 6.5, cy: 6.5, r: 6.5, color: spec.accent),
                    .fillCircle(cx: 6.5, cy: 6.5, r: 5.5, color: WHITE),
                    .fillCircle(cx: 6.5, cy: 6.5, r: 3.9, color: spec.accent),
                ]
            }
            // Unchecked: white disc + hairline ring.
            return [
                .fillCircle(cx: 6.5, cy: 6.5, r: 6.5, color: WHITE),
                .strokeCircle(cx: 6.5, cy: 6.5, r: 6, color: BORDER),
            ]
        case .button:
            // Chrome slab + border + label on the ref baseline.
            return [
                .fillRRect(x: 0, y: 0, w: w, h: CONTROL_H, r: RADIUS, color: CHROME),
                .strokeRRect(x: 0.5, y: 0.5, w: w - 1, h: CONTROL_H - 1, r: RADIUS, color: BORDER),
                .label(text: spec.label, x: BUTTON_PAD_X, baseline: LABEL_BASELINE_Y,
                       size: FONT, mono: false, color: BLACK),
            ]
        // One plan per control for every size (wave 58): the natural size is
        // just one more box, so the two can no longer show different shapes.
        case .textfield, .textarea, .range, .progress, .meter, .color, .menulist:
            return UAControlStretch.plan(spec, box: CGSize(width: w, height: h), measure: measure)
        case .listbox:
            // White box + border + up to 4 visible option rows (size=4
            // UA default; extra options scroll out of view).
            // UA sheet: `border: 1px solid; border-radius: 2px`, so the
            // middle of the border turns with radius 1.5.
            var ops: [UAWidgetOp] = [
                .fillRRect(x: 0, y: 0, w: w, h: LIST_H, r: RADIUS, color: WHITE),
                .strokeRRect(x: 0.5, y: 0.5, w: w - 1, h: LIST_H - 1, r: 1.5, color: BORDER),
            ]
            for (i, opt) in spec.options.prefix(4).enumerated() {
                // Baseline-pinned rows (A-RC4): first option baseline 13
                // under the box top, +17 per subsequent row.
                ops.append(.label(text: opt, x: 3, baseline: LIST_BASELINE_Y + CGFloat(i) * LIST_ROW,
                                  size: FONT, mono: false, color: BLACK))
            }
            return ops
        case .file:
            // "Choose File" button replica + the no-selection status text
            // (appearance-auto-input-non-widget-001 ref).
            let bw = measure(FILE_BUTTON) + 2 * BUTTON_PAD_X
            return [
                .fillRRect(x: 0, y: 0, w: bw, h: CONTROL_H, r: RADIUS, color: CHROME),
                .strokeRRect(x: 0.5, y: 0.5, w: bw - 1, h: CONTROL_H - 1, r: RADIUS, color: BORDER),
                .label(text: FILE_BUTTON, x: BUTTON_PAD_X, baseline: LABEL_BASELINE_Y,
                       size: FONT, mono: false, color: BLACK),
                .label(text: FILE_STATUS, x: bw + FILE_GAP, baseline: LABEL_BASELINE_Y,
                       size: FONT, mono: false, color: BLACK),
            ]
        case .image:
            var ops = UABrokenImage.ops
            ops.append(.label(text: spec.label, x: IMAGE_ICON, baseline: IMAGE_BASELINE_Y,
                              size: FONT, mono: false, color: BLACK))
            return ops
        case .hidden:
            // hidden: the UA sheet says display:none — nothing paints.
            return []
        }
    }
}
