//
//  DecorationMetrics.swift
//  StyleEngine/typography/decoration — lane IOS wave 5 (finding 4),
//  extended by the wave-5 gate follow-up (decoration-line ownership;
//  formerly OverlineMetrics.swift, renamed when it grew all 3 lines).
//
//  Per-line geometry for ALL THREE `text-decoration-line` values
//  (css-text-decor-3 §2.1: underline, overline, line-through — each
//  line box gets its own decoration). SwiftUI Text has no overline API
//  and its built-in `.underline()`/`.strikethrough()` draw ~1px lines
//  at platform offsets that the wave-5 device gate measured diverging
//  from Chromium (web ~2px at 22px Inter vs native 1px: Underline pair
//  0.809, UnderOver 0.740, Triple 0.737 against the fixture's 0.8695
//  no-decoration floor). The native runtime therefore OWNS the lines:
//  one DecorationLineCanvas per rendered line per declared decoration.
//
//  The rows and the thickness are in DecorationLineRules.
//
//  The per-line frame comes from the greedy lane: PlaceholderLabel's
//  display string is pre-broken into hard lines (GreedyLineBreaker) and
//  each line's inked advance comes from the SAME TextKit measurer the
//  fit test used — so the renderer overlays rects without a layout
//  callback. Single-line labels are the degenerate one-line case of the
//  same math. Empty lines (zero inked extent) paint nothing — the
//  browser draws no decoration over nothing.
//
//  Pure over an injected measurer + injected ascent so the XCTest suite
//  pins the geometry without any registered font (GreedyLineBreaker
//  test pattern).
//

// CoreGraphics CGFloat only — no view code in this file.
import CoreGraphics

enum DecorationMetrics {

    /// One decoration rect frame in the TEXT view's own coordinate
    /// space (origin at the first line's top-leading corner, before any
    /// padding/frame modifiers the label chains on afterwards). The
    /// same segment serves all three decoration kinds — only the y
    /// offset differs (the *Top functions below).
    struct Segment: Equatable {
        /// Line index — the caller derives the line top as
        /// `index × lineAdvance` (advance = content line height + CSS
        /// inter-line spacing, exactly what `.lineSpacing` makes
        /// TextKit lay out).
        let index: Int
        /// The line's FULL inked width — the measurer's intrinsic
        /// advance, the same number the greedy fit test compared
        /// against. Still the alignment/frame extent: the overlay's
        /// row frame keeps using it so horizontal placement of the
        /// band frame is byte-identical to pre-wave-47 output.
        let width: CGFloat
        /// Decoration thickness; may carry a fraction.
        let thickness: CGFloat
        /// Wave 47 (lane Z7) — css-text-decor-4 §2.6 skip-spaces. The
        /// decorated INK starts this far into the line: the measured
        /// advance of the line's leading spacer run (0 when the line
        /// has none — every committed-baseline text, so the defaults
        /// keep old constructions and old geometry byte-identical).
        let inkLeadInset: CGFloat
        /// …and spans this much: the measured advance of the line with
        /// its edge spacer runs trimmed (== `width` when there are
        /// none). The painter draws ops over [inkLeadInset,
        /// inkLeadInset + inkWidth] inside the `width`-wide band frame.
        let inkWidth: CGFloat

        /// Memberwise-with-defaults: the two wave-47 fields default to
        /// the no-spacer identity so every pre-wave-47 call site (and
        /// the pinned test constructions) compile and compare
        /// unchanged.
        init(index: Int, width: CGFloat, thickness: CGFloat,
             inkLeadInset: CGFloat = 0, inkWidth: CGFloat? = nil) {
            self.index = index
            self.width = width
            self.thickness = thickness
            self.inkLeadInset = inkLeadInset
            // nil = "ink spans the whole line", the pre-wave-47 shape.
            self.inkWidth = inkWidth ?? width
        }
    }

    /// The top of one line for one line of text, from the LINE-BOX TOP: the
    /// baseline sits one rounded ascent below it, the rest is
    /// DecorationLineRules.top. (Compose counts from the baseline, because its
    /// text layout reports it.) `thickness` is the used one.
    static func top(kind: DecorationColorOps.LineKind,
                    ascentPx: CGFloat,
                    thickness: CGFloat,
                    underlineOffsetPx: CGFloat? = nil) -> CGFloat {
        let baseline = ascentPx.rounded()
        return baseline + DecorationLineRules.top(kind: kind, ascentPx: baseline, thickness: thickness,
                                                  underlineOffsetPx: underlineOffsetPx)
    }

    /// The used thickness: the declared length, else the font's own.
    static func thickness(fontSizePx: CGFloat, explicitPx: CGFloat?) -> CGFloat {
        explicitPx.map(DecorationLineRules.declaredThickness)
            ?? DecorationLineRules.autoThickness(fontSizePx: fontSizePx)
    }

    /// The paragraph's offset for the ranged overlay. Once a box brings its own
    /// range it also brings its own offset, so the declaration is the
    /// paragraph's alone; without such a box the rule below stays. Twin:
    /// UnderlineOffset.forRanges.
    static func rangedUnderlineOffset(_ offsetPx: CGFloat?,
                                      requests: [DecorationColorOps.DecorationLine]) -> CGFloat? {
        requests.contains { $0.extent != nil } ? offsetPx : ownedUnderlineOffset(offsetPx, requests: requests)
    }

    /// The declared offset, when it can be attributed. A collapsed run with
    /// several underlines carries ONE offset — its innermost box's — and does
    /// not say which line it belongs to (text-decoration-inset-009: only the
    /// green line is offset), so the offset stands down there, by name.
    static func ownedUnderlineOffset(_ offsetPx: CGFloat?,
                                     requests: [DecorationColorOps.DecorationLine]) -> CGFloat? {
        // `auto` or undeclared: the thickness-derived gap stays.
        guard let offsetPx else { return nil }
        // Zero underlines is fine too: no row will read the value.
        guard requests.filter({ $0.kind == .underline }).count <= 1 else {
            _ = PropertyTracker.logOnce(
                key: "TextUnderlineOffset:several-underlines",
                message: "text-underline-offset ignored: the run has several underlines "
                    + "and the wire does not say which one the offset belongs to")
            return nil
        }
        return offsetPx
    }

    /// Segments for a display string already hard-broken into rendered
    /// lines (the label's pre-broken `\n` runs; a non-pre-broken label
    /// is a single line — the same measurer covers it, per the lane
    /// prescription). Lines with zero inked extent are skipped.
    ///
    /// Wave 21 (lane TEXTDECOR, B-RC8): `explicitThicknessPx` carries a
    /// declared `text-decoration-thickness` (css-text-decor-4 §2.4) —
    /// it overrides the auto rule; nil (the default, so every legacy
    /// call site and its pinned tests stay byte-identical) keeps the
    /// font-derived auto thickness above.
    static func segments(lines: [String],
                         fontSizePx: CGFloat,
                         explicitThicknessPx: CGFloat? = nil,
                         measure: (String) -> CGFloat) -> [Segment] {
        // One shared thickness per run — CSS resolves it per element;
        // an explicit declaration wins over the auto rule.
        let t = thickness(fontSizePx: fontSizePx, explicitPx: explicitThicknessPx)
        return lines.enumerated().compactMap { i, line in
            // Empty visual line → no decoration (browser parity).
            let w = line.isEmpty ? 0 : measure(line)
            guard w > 0 else { return nil }
            // Wave 47 (lane Z7) — css-text-decor-4 §2.6 skip-spaces
            // (`start end` is the INITIAL value): edge spacer runs of
            // each LINE carry no decoration. WPT text-decoration-skip-
            // spaces-001 is the pin — Chromium underlines only "ABCDEF"
            // while both natives painted full-width bands across its
            // wrapped spacer runs (see DecorationSkipSpaces header).
            let (lead, core, trail) = DecorationSkipSpaces.split(line)
            // A spacers-only line paints nothing at all — Chromium
            // parity on -001's two spacers-only wrapped lines.
            guard !core.isEmpty else { return nil }
            // The dominant case — no edge spacers — reuses the already
            // measured full width UNTOUCHED (no re-measure, no float
            // drift), so every committed baseline stays byte-identical.
            guard !lead.isEmpty || !trail.isEmpty else {
                return Segment(index: i, width: w, thickness: t)
            }
            // Advance-additive model: prefix and core measured as their
            // own runs. Exact for spacer boundaries (no kerning against
            // a space; letter-spacing is per-character in the measurer),
            // same assumption the greedy breaker's candidate strings
            // already rely on.
            return Segment(index: i, width: w, thickness: t,
                           inkLeadInset: lead.isEmpty ? 0 : measure(String(lead)),
                           inkWidth: measure(String(core)))
        }
    }
}
