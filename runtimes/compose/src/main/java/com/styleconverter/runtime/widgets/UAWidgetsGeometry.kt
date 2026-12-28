package com.styleconverter.runtime.widgets

// Lane W2 (wave 20) — the PURE half of the UA-widget replica painter:
// Chromium-lookalike form-control geometry as a platform-neutral paint
// plan. This file is the CROSS-PLATFORM PIN TABLE: its Swift twin
// (runtimes/swiftui .../StyleEngine/widgets/UAWidgetsGeometry.swift) is
// byte-parallel — same constants, same op order, same `pin` string
// encoding — and both unit suites assert the IDENTICAL expected strings,
// so the two natives can never drift apart silently.
//
// Every number below is MEASURED from the corpus-v4.1 browser-ref renders
// (tools/wpt/refs/<hash>/white-black-ink-font-lh/css-ui/*.png, probed at
// pixel level — appearance-auto-001 for the unchecked row, accent-color-
// visited for the checked checkbox): Chromium's light-scheme UA controls
// paint chrome #EFEFEF, border #767676 and accent #0075FF (html.css +
// the 2020 form-controls refresh). WPT-capture-mode-gated at the mount
// hooks — the dark-stage 327 baseline never routes through this file.

import kotlin.math.ceil

/** Palette + geometry constants (see file header for the measurement
 *  provenance). Object-scoped so tests and the painter share one source. */
object UAWidgetsGeometry {
    // ── Palette (Chromium light-scheme UA controls, ref-probed) ────────
    const val CHROME = 0xFFEFEFEFL  // button/track chrome fill
    const val BORDER = 0xFF767676L  // hairline control border
    const val ACCENT = 0xFF0075FFL  // default accent-color (checked/fill ink)
    const val WHITE = 0xFFFFFFFFL   // field interiors + checked check mark
    const val BLACK = 0xFF000000L   // label ink (UA CanvasText, light scheme)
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
    const val RING_SW = 1.0f

    // ── Box geometry (ref-probed, CSS px) ──────────────────────────────
    // NOTE on box sizes: the BORDER-BOX constants here are aligned with
    // lane W3's UAWidgetIntrinsics (runtimes/.../layout/) — the agreed
    // cross-lane coordination point — so the inline-flow atom slots and
    // the painted replicas are the SAME boxes. Ink bands inside them are
    // this file's own ref measurements.
    const val CHECK = 13f       // checkbox/radio box (13x13, ref x158..170)
    const val CONTROL_H = 21f   // button/textfield height (ref y17..37)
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
    const val BUTTON_PAD_X = 8f
    const val RADIUS = 2f       // button/checkbox corner radius (subtle in ref)
    const val FIELD_W = 153f    // text/search field width (ref x87..239)
    const val FIELD_PAD_X = 4f  // field text inset (ref glyphs from x91)
    const val FIELD_LINE_Y = 3f     // top of the field's text line (border 2 + padding 1)
    const val FIELD_LINE_H = 15f    // its height: Chromium's 13.33px control line
    // A-RC4: textarea border box, ref-probed borders at cols x16/x198
    // and rows y38/y73 → 183 × 36 (wave 20 read 184 off the inclusive
    // column count). Mirrors UAWidgetIntrinsics.TEXTAREA — same box.
    const val AREA_W = 183f
    const val AREA_H = 36f      // textarea height (W3 box; ref band y38..73)
    const val RANGE_W = 129f    // range border box (Blink UA default width)
    const val RANGE_H = 21f     // range box height (W3 control-row box)
    const val TRACK_W = 127f    // track ink width (ref x19..146), centered
    const val TRACK_H = 8f      // track ink height (ref y134..141 incl edges)
    // A-RC3: track inset from the box left. Wave 20 read the range box
    // as starting at the content origin and compensated with x3; the box
    // actually starts at 18 (content 16 + the UA `margin: 2px` this wave
    // restores in UAWidgetIntrinsics), and the ref's accent-fill left
    // edge probes x19.0 at row 137 → inset 1. The track is then
    // symmetric in the box: 1 + 127 + 1 = 129.
    const val TRACK_X = 1f
    const val THUMB_R = 8f      // range thumb radius (d16, ref y130..145)
    const val BAR_H = 16f       // progress/meter BOX height (W3 gauge box)
    const val BAR_R = 4f        // range track end radius (ref corner AA)
    const val PROGRESS_W = 160f // progress width (ref x16..175)
    const val METER_W = 80f     // meter width (Blink 5em gauge; ref cut at x314+)
    const val COLOR_W = 50f     // color input width (ref x204..253)
    const val COLOR_H = 27f     // color input height (W3 box; ref y125..151)
    const val MENU_H = 19f      // fix 4: menulist BOX height — ref slab
                                // borders y132..150 = 19px (probed at the
                                // white ref x280 column; the old 25px box
                                // with 21px centered ink drew a taller
                                // slab than Chromium's). Cross-lane: W3's
                                // UAWidgetIntrinsics SELECT fixedHpx pins
                                // the SAME 19 — the ink now IS the box.
    // The menulist's label starts 5px in (border 1 + padding 4); the arrow
    // band after the label is 13px. Chromium makes the box a whole number of
    // pixels wide: ceil(widest option) + 18 — `getBoundingClientRect` gives 53
    // for "select" (34.83) and 93 for "a longer one" (74.12). Wave 58; the
    // older 17.42 came from a reference picture that has been retaken since.
    const val MENU_LABEL_X = 5f
    const val MENU_ARROW_W = 13f
    const val LIST_H = 70f      // listbox height (W3 box; ref y80..149)
    const val LIST_ROW = 17f    // listbox row advance ((70-2)/4)
    // A-RC2: the UA control font-size, now sourced from the shared metric
    // pin so the size the plan measures with and the size it draws with
    // can never diverge (Chromium's `-webkit-small-control` = 13.3333px).
    const val FONT = UAControlFontMetrics.CONTROL_FONT_PX
    // A-RC4: label placement is pinned as a BASELINE offset from the box
    // top, not a layout-box top offset. WHY: the top offset only lands
    // right for one face's ascent, and this wave changes the face — a
    // baseline is face-independent, and each painter subtracts its OWN
    // measured ascent. Ref-probed 15.0 on two independent controls of
    // the 21px family: the input-text value (box top 17, glyph bottoms
    // at y32, 'p' descender y33-34 → baseline 32) and the input-button
    // label (box top 59, baseline 74).
    const val LABEL_BASELINE_Y = 15f
    // A-RC4: listbox first-option baseline — ref box top 80, the
    // "select-multiple" body ends y92 with bottom AA y93 → baseline 93.
    const val LIST_BASELINE_Y = 13f
    // A-RC4: textarea content baseline — ref box top 38, "textarea"
    // body ends y52 with bottom AA y53 → baseline 53 → 15 (the same
    // 15 as the single-line controls; Blink pads both by border 1 + 2).
    const val AREA_BASELINE_Y = 15f
    const val FILE_GAP = 4f     // UA margin between the file button and its status text
    const val FILE_W = 253f     // the file input's fixed width (measured, wave 58)
    // An image input without a picture: the 16px broken-image icon, then the
    // alternative text on a 15px line whose baseline is 12px down.
    const val IMAGE_ICON = 16f
    const val IMAGE_BASELINE_Y = 12f

    /** Fixed file-input strings (Chromium UA, en locale — the ref's). */
    const val FILE_BUTTON = "Choose File"
    const val FILE_STATUS = "No file chosen"

    /** The replica kinds — one per distinct Chromium widget painting. */
    enum class Kind { CHECKBOX, RADIO, BUTTON, TEXTFIELD, TEXTAREA, RANGE,
                      PROGRESS, METER, COLOR, MENULIST, LISTBOX, FILE, IMAGE, HIDDEN }

    /** What a TEXTFIELD holds: plain text, one dot per character, or a date
     *  (wave 57; only UAControlStretch draws the date parts). */
    enum class Field { TEXT, PASSWORD, DATE }

    /** Resolved paint inputs for one widget instance. [fraction] is the
     *  value position for range/progress/meter (null = indeterminate
     *  progress → track only); [label] is the visible string (button
     *  label / field value / textarea text / menulist selection / image
     *  alt); [options] are the listbox rows; [accent] the used
     *  accent-color (css-ui-4 §7.1 widget-accent). Wave 57 (L2 U5):
     *  [labelInk] and [labelBand] are the text field's ink and the fill
     *  behind its text line (UAPlaceholder decides both). */
    data class Spec(
        val kind: Kind,
        val checked: Boolean = false,
        val fraction: Float? = null,
        val label: String = "",
        val options: List<String> = emptyList(),
        val accent: Long = ACCENT,
        val labelInk: Long = BLACK,
        val labelBand: Long? = null,
        val field: Field = Field.TEXT,
        /** Drawn in the colours of a dark scheme (DarkControls). */
        val dark: Boolean = false,
    )

    /** Intrinsic border-box size — the component box the mount hook sizes
     *  to. [measure] is the platform's Inter width probe at FONT px
     *  (injected so this stays pure/JVM-pinnable). */
    fun intrinsicSize(spec: Spec, measure: (String) -> Float): Pair<Float, Float> = when (spec.kind) {
        Kind.CHECKBOX, Kind.RADIO -> CHECK to CHECK
        // Button hugs its label plus the chrome padding band.
        Kind.BUTTON -> (measure(spec.label) + 2 * BUTTON_PAD_X) to CONTROL_H
        Kind.TEXTFIELD -> FIELD_W to CONTROL_H
        Kind.TEXTAREA -> AREA_W to AREA_H
        Kind.RANGE -> RANGE_W to RANGE_H
        Kind.PROGRESS -> PROGRESS_W to BAR_H
        Kind.METER -> METER_W to BAR_H
        Kind.COLOR -> COLOR_W to COLOR_H
        // Menulist: as wide as its WIDEST option, not the shown one.
        Kind.MENULIST -> (ceil(maxOf(measure(spec.label), spec.options.maxOfOrNull(measure) ?: 0f)) +
            MENU_LABEL_X + MENU_ARROW_W) to MENU_H
        // Listbox: widest option + 3px text inset both sides.
        Kind.LISTBOX -> ((spec.options.maxOfOrNull(measure) ?: 0f) + 6f) to LIST_H
        Kind.FILE -> FILE_W to CONTROL_H
        // Image input with no src: the broken-image icon and the alt text.
        Kind.IMAGE -> (IMAGE_ICON + measure(spec.label)) to IMAGE_ICON
        // display:none per the UA sheet — occupies nothing.
        Kind.HIDDEN -> 0f to 0f
    }

    /** The paint plan — ordered back-to-front ops for one widget. Pure:
     *  the platform painters only replay it. */
    fun plan(spec: Spec, measure: (String) -> Float): List<UAWidgetOp> {
        val (w, h) = intrinsicSize(spec, measure)
        return when (spec.kind) {
            Kind.CHECKBOX ->
                if (spec.checked)
                    // Checked: accent-filled rounded box + white check mark,
                    // a 2px stroke through (0.2, 0.5) (0.4, 0.7) (0.8, 0.2)
                    // of the box (measured on Chromium at 8 dots per pixel).
                    listOf(
                        UAWidgetOp.FillRRect(0f, 0f, CHECK, CHECK, RADIUS, spec.accent),
                        UAWidgetOp.Polyline(2.6f, 6.5f, 5.2f, 9.1f, 10.4f, 2.6f, 2f, WHITE),
                    )
                else
                    // Unchecked: white interior + hairline border only.
                    listOf(
                        UAWidgetOp.FillRRect(0f, 0f, CHECK, CHECK, RADIUS, WHITE),
                        UAWidgetOp.StrokeRRect(0.5f, 0.5f, CHECK - 1, CHECK - 1, RADIUS, BORDER),
                    )
            Kind.RADIO ->
                if (spec.checked)
                    // Checked: accent donut as three concentric fills
                    // (outer accent, white gap, accent dot) — stroke-free
                    // so both natives rasterize identically: a 1px ring and
                    // a dot of 0.3 times the box.
                    listOf(
                        UAWidgetOp.FillCircle(6.5f, 6.5f, 6.5f, spec.accent),
                        UAWidgetOp.FillCircle(6.5f, 6.5f, 5.5f, WHITE),
                        UAWidgetOp.FillCircle(6.5f, 6.5f, 3.9f, spec.accent),
                    )
                else
                    // Unchecked: white disc + hairline ring.
                    listOf(
                        UAWidgetOp.FillCircle(6.5f, 6.5f, 6.5f, WHITE),
                        UAWidgetOp.StrokeCircle(6.5f, 6.5f, 6f, BORDER),
                    )
            Kind.BUTTON -> listOf(
                // Chrome slab + border + label on the ref baseline.
                UAWidgetOp.FillRRect(0f, 0f, w, CONTROL_H, RADIUS, CHROME),
                UAWidgetOp.StrokeRRect(0.5f, 0.5f, w - 1, CONTROL_H - 1, RADIUS, BORDER),
                UAWidgetOp.Label(spec.label, BUTTON_PAD_X, LABEL_BASELINE_Y, FONT, false, BLACK),
            )
            // One plan per control for every size (wave 58): the natural size is
            // just one more box, so the two can no longer show different shapes.
            Kind.TEXTFIELD, Kind.TEXTAREA, Kind.RANGE, Kind.PROGRESS, Kind.METER,
            Kind.COLOR, Kind.MENULIST -> UAControlStretch.plan(spec, w, h, measure)
            Kind.LISTBOX -> buildList {
                // White box + border + up to 4 visible option rows
                // (size=4 UA default; extra options scroll out of view).
                // UA sheet: `border: 1px solid; border-radius: 2px`, so the
                // middle of the border turns with radius 1.5.
                add(UAWidgetOp.FillRRect(0f, 0f, w, LIST_H, RADIUS, WHITE))
                add(UAWidgetOp.StrokeRRect(0.5f, 0.5f, w - 1, LIST_H - 1, 1.5f, BORDER))
                spec.options.take(4).forEachIndexed { i, opt ->
                    // Baseline-pinned rows (A-RC4): first option baseline
                    // 13 under the box top, +17 per subsequent row.
                    add(UAWidgetOp.Label(opt, 3f, LIST_BASELINE_Y + i * LIST_ROW, FONT, false, BLACK))
                }
            }
            Kind.FILE -> run {
                // "Choose File" button replica + the no-selection status
                // text (appearance-auto-input-non-widget-001 ref).
                val bw = measure(FILE_BUTTON) + 2 * BUTTON_PAD_X
                listOf(
                    UAWidgetOp.FillRRect(0f, 0f, bw, CONTROL_H, RADIUS, CHROME),
                    UAWidgetOp.StrokeRRect(0.5f, 0.5f, bw - 1, CONTROL_H - 1, RADIUS, BORDER),
                    UAWidgetOp.Label(FILE_BUTTON, BUTTON_PAD_X, LABEL_BASELINE_Y, FONT, false, BLACK),
                    UAWidgetOp.Label(FILE_STATUS, bw + FILE_GAP, LABEL_BASELINE_Y, FONT, false, BLACK),
                )
            }
            Kind.IMAGE -> UABrokenImage.ops() +
                UAWidgetOp.Label(spec.label, IMAGE_ICON, IMAGE_BASELINE_Y, FONT, false, BLACK)
            // hidden: the UA sheet says display:none — nothing paints.
            Kind.HIDDEN -> emptyList()
        }
    }
}
