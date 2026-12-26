//
//  GapDecorationsExtractor.swift
//  StyleEngine/columns — wave 24, lane GAPS-I.
//
//  IRProperty[] → GapDecorationsConfig, on the wave-24 WIRE CONTRACT
//  (spelled out in GapDecorationsConfig.swift's header). Value shapes
//  are pinned against a LIVE conversion of the css-gaps corpus
//  (tools/titan/runs/wave23-final/sections/css-gaps/per-test-ir/):
//
//    ColumnRuleColor  {"srgb":{"r":1,"g":0,"b":0},"original":"red"}
//    ColumnRuleStyle  "SOLID"                    (bare keyword string)
//    ColumnRuleWidth  {"type":"length","px":10}  (typed length object)
//
//  The Row* twins are byte-identical by contract, and the three new
//  keyword/length properties follow the same two shapes:
//    *RuleBreak   "NORMAL" | "SPANNING_ITEM" | "INTERSECTION"
//    *RuleInset   {"type":"length","px":-2}      (negatives allowed)
//    RuleOverlap  "ROW_OVER_COLUMN" | "COLUMN_OVER_ROW"
//
//  NOTE on ColumnRuleWidth: ValueExtractors.extractKeyword would answer
//  "length" for the typed-length object (it falls back to the `type`
//  discriminator), so widths and insets MUST route through extractPx —
//  which reads the object's `px` member directly. That asymmetry is the
//  reason this file dispatches per property name instead of bulk-
//  keywording everything like ColumnsExtractor does.
//

import SwiftUI

/// The IR type names this family owns. ColumnRuleColor/Style/Width are
/// deliberately ABSENT: they are already claimed by ColumnsProperty for
/// the multicol rule and re-claiming them in PropertyRegistry would
/// double-register the same string. This extractor still READS them —
/// extraction is not exclusive, registration is.
enum GapDecorationsProperty {
    /// The 6 names wave 24 adds to the catalogue.
    static let names: [String] = [
        "RowRuleColor", "RowRuleStyle", "RowRuleWidth",
        "ColumnRuleBreak", "RowRuleBreak",
        "ColumnRuleInset", "RowRuleInset",
        "ColumnRuleInsetCapStart", "ColumnRuleInsetCapEnd",
        "ColumnRuleInsetJunctionStart", "ColumnRuleInsetJunctionEnd",
        "RowRuleInsetCapStart", "RowRuleInsetCapEnd",
        "RowRuleInsetJunctionStart", "RowRuleInsetJunctionEnd",
        "RuleOverlap",
    ]
    /// Set form for the registry union.
    static var set: Set<String> { Set(names) }
}

enum GapDecorationsExtractor {

    /// Every type name this extractor consumes, including the three
    /// multicol-owned column-rule longhands it shares.
    private static let consumed: Set<String> = GapDecorationsProperty.set
        .union(["ColumnRuleColor", "ColumnRuleStyle", "ColumnRuleWidth"])

    /// Build the config, or nil when the component declares nothing from
    /// this family (the overwhelmingly common case — a nil return keeps
    /// the flex draw hook completely inert).
    static func extract(from properties: [IRProperty]) -> GapDecorationsConfig? {
        var cfg = GapDecorationsConfig()
        // Single pass over the property list; only our names are read.
        for p in properties where consumed.contains(p.type) {
            // Any hit means the family appeared on the wire.
            cfg.touched = true
            switch p.type {
            // ── colours ────────────────────────────────────────────────
            // Same IRColor object both families; extractColor answers nil
            // for currentColor/var(), which the painter treats as
            // "inherit the text colour" (the CSS initial).
            case "ColumnRuleColor": cfg.column.color = ValueExtractors.extractColor(p.data)
            case "RowRuleColor":    cfg.row.color = ValueExtractors.extractColor(p.data)
            // ── line styles ────────────────────────────────────────────
            // Shared BorderStyleValue decoder (the CSS grammar is the
            // border <line-style> production verbatim).
            case "ColumnRuleStyle": cfg.column.style = extractBorderStyle(p.data)
            case "RowRuleStyle":    cfg.row.style = extractBorderStyle(p.data)
            // ── widths ─────────────────────────────────────────────────
            // Typed length object → px. Negative widths are meaningless
            // per css-multicol-1 §4.4 (<length [0,∞]>) so we clamp at 0,
            // which `paints` then reads as "no ink".
            case "ColumnRuleWidth": cfg.column.widthPx = nonNegative(p.data)
            case "RowRuleWidth":    cfg.row.widthPx = nonNegative(p.data)
            // ── breaks ─────────────────────────────────────────────────
            // Unknown keyword = a converter/runtime version skew; keep
            // the CSS initial rather than silently painting something
            // else, and say so in the tracker (no silent fallthrough).
            case "ColumnRuleBreak": cfg.column.breakMode = breakMode(p.data, on: p.type)
            case "RowRuleBreak":    cfg.row.breakMode = breakMode(p.data, on: p.type)
            // ── insets ─────────────────────────────────────────────────
            // Signed px — NEGATIVE IS LEGAL and extends the rule past the
            // line edge (flex-gap-decorations-011). No clamping here.
            case "ColumnRuleInset": shorthandInset(&cfg.column, p.data, on: p.type)
            case "RowRuleInset":    shorthandInset(&cfg.row, p.data, on: p.type)
            case let type where GapRuleEndInsets.wireTypes.contains(type):
                if let value = inset(p.data, on: type) {
                    if type.hasPrefix("Column") { cfg.column.ends.set(type, value) }
                    else { cfg.row.ends.set(type, value) }
                }
            // ── crossing order ─────────────────────────────────────────
            case "RuleOverlap":
                // Same unknown-keyword policy as the breaks.
                if let raw = ValueExtractors.extractKeyword(p.data),
                   let v = GapRuleOverlap(rawValue: ValueExtractors.normalize(raw)) {
                    cfg.overlap = v
                } else {
                    _ = PropertyTracker.logOnce(
                        key: "gapdec.overlap.unknown",
                        message: "RuleOverlap: unknown keyword — kept ROW_OVER_COLUMN")
                }
            // Unreachable: `consumed` is exactly the case list above.
            // Recorded rather than ignored so a future name added to the
            // set without a case here surfaces instead of vanishing.
            default:
                _ = PropertyTracker.logOnce(
                    key: "gapdec.nodecoder." + p.type,
                    message: "gap-decorations name \(p.type) has no decoder")
            }
        }
        // Nothing from the family on this component → no config at all.
        guard cfg.touched else { return nil }
        // Wave 50 lane B10 — a SECOND pass for the container's own
        // `row-gap` / `column-gap` / `align-content`. Deliberately NOT in
        // `consumed` and NOT setting `touched`: these three belong to the
        // spacing and flexbox categories, their own extractors own the
        // PropertyRegistry rows, and a container that declares only a gap
        // must keep returning nil here. Reading a property another
        // extractor owns is what every composite applier in this runtime
        // does; claiming it would steal the coverage row.
        //
        // ABSENT means the CSS initial `normal`, which is 0 on a flex
        // container (css-align-3 §8) — so the used value is KNOWN, and
        // the two struct defaults (nil = "not known") are replaced here
        // before the wire can override them. The Compose twin resolves
        // absence the same way, which is what keeps the two runtimes
        // painting the same bands.
        cfg.rowGapPx = 0
        cfg.columnGapPx = 0
        for p in properties {
            switch p.type {
            case "RowGap":       cfg.rowGapPx = gap(p.data, on: p.type)
            case "ColumnGap":    cfg.columnGapPx = gap(p.data, on: p.type)
            case "AlignContent": cfg.alignContentStretches = stretches(p.data)
            default: break
            }
        }
        return cfg
    }

    /// `row-gap` / `column-gap` as a used LENGTH in px.
    ///
    /// css-align-3 §8: the `normal` keyword is 0 on a flex container
    /// (only multicol gives it a non-zero used value), and a percentage
    /// resolves against the container's own content box — which the
    /// reader cannot pre-compute, so it arrives unresolved. Nil is the
    /// honest answer for "the gap exists but its used value is not
    /// knowable here"; GapDecorationBands refuses to rebuild on it
    /// rather than assuming 0, because assuming 0 would move every rule
    /// by half the real gap. Twin of the Compose
    /// GapDecorationExtractor.gap.
    private static func gap(_ v: IRValue?, on name: String) -> CGFloat? {
        if let kw = ValueExtractors.extractKeyword(v),
           ValueExtractors.normalize(kw) == "NORMAL" { return 0 }
        if let px = ValueExtractors.extractPx(v) { return px }
        _ = PropertyTracker.logOnce(
            key: "gapdec.gap.nonlength." + name,
            message: "\(name): non-length gap — gap-decoration line bands left on the item unions")
        return nil
    }

    /// Does `align-content` distribute leftover cross space INTO the
    /// lines? css-align-3 §5.1: `normal` behaves as `stretch` on a flex
    /// container and those two are the only values that grow the lines;
    /// `start`, `center`, `space-between`, … leave the lines
    /// content-sized and position the line BLOCK, for which the item
    /// union already IS the line box.
    private static func stretches(_ v: IRValue?) -> Bool {
        guard let kw = ValueExtractors.extractKeyword(v) else { return true }
        switch ValueExtractors.normalize(kw) {
        case "NORMAL", "STRETCH", "AUTO": return true
        default: return false
        }
    }

    /// `<line-width>` reader: the css-backgrounds-3 §4.3 keyword ladder
    /// OR a length, refusing negatives (CSS `<length [0,∞]>`).
    ///
    /// The keyword arm is NOT theoretical — the converter really emits
    /// it. Running `row-rule-width: thin` through
    /// `:converter convert --from css --to ir` yields
    /// `RowRuleWidth = {"type":"keyword","value":"THIN"}` (see
    /// RowRuleWidthProperty.RuleWidth.Keyword), and
    /// `ValueExtractors.extractPx` answers nil for that object because it
    /// has no `px` member — which used to make the whole family go dark.
    /// Chromium's used values (verified: `getComputedStyle` on a bare
    /// element reports `row-rule-width: 3px` for the `medium` initial)
    /// are 1 / 3 / 5, the same ladder the Compose twin's
    /// GapDecorationExtractor.width uses.
    private static func nonNegative(_ v: IRValue?) -> CGFloat? {
        // Keyword arm first: extractPx cannot see through the object.
        if let kw = ValueExtractors.extractKeyword(v) {
            switch ValueExtractors.normalize(kw) {
            case "THIN":   return 1
            case "MEDIUM": return GapRuleSpec.mediumWidthPx
            case "THICK":  return 5
            // `LENGTH` is the discriminator of the typed-length object —
            // fall through to extractPx, which reads its `px` member.
            default:       break
            }
        }
        // Nil stays nil — "unset" resolves to the `medium` initial via
        // GapRuleSpec.effectiveWidthPx, which is NOT the same as 0.
        guard let px = ValueExtractors.extractPx(v) else { return nil }
        // A negative width is out of range; 0 is the spec's clamp target.
        return max(0, px)
    }

    /// `<gap-rule-inset>`: a length (negatives allowed) or a percentage of the
    /// crossing gap. `overlap-join` stays unread and is reported, not zeroed silently.
    private static func inset(_ v: IRValue?, on name: String) -> GapRuleInset? {
        if let px = ValueExtractors.extractPx(v) { return GapRuleInset(px: px) }
        if case .object(let o)? = v, case .object(let original)? = o["original"],
           original["u"]?.stringValue == "PERCENT",
           let percent = original["v"]?.doubleValue {
            return GapRuleInset(percent: CGFloat(percent))
        }
        _ = PropertyTracker.logOnce(
            key: "gapdec.inset.nonlength." + name,
            message: "\(name): inset is neither a length nor a percentage — ignored")
        return nil
    }

    /// The shorthand resets all four ends: a length through `insetPx`.
    private static func shorthandInset(_ spec: inout GapRuleSpec, _ v: IRValue?, on name: String) {
        let value = inset(v, on: name) ?? GapRuleInset()
        spec.insetPx = value.percent == 0 ? value.px : 0
        spec.ends = value.percent == 0 ? GapRuleEndInsets() : GapRuleEndInsets.all(value)
    }

    /// Keyword → GapRuleBreak with the CSS initial as the safe default.
    private static func breakMode(_ v: IRValue?, on name: String) -> GapRuleBreak {
        // normalize() uppercases and maps "-" → "_", so a converter that
        // ever emitted `spanning-item` verbatim still lands correctly.
        if let raw = ValueExtractors.extractKeyword(v),
           let m = GapRuleBreak(rawValue: ValueExtractors.normalize(raw)) {
            return m
        }
        // Unknown/absent keyword: keep the CSS initial `normal` and log
        // it. NOTE the CSS keyword `none` reaches here as nothing at all
        // — the converter rejects it into GenericProperty — so this
        // branch is also the current (wrong, but visible) home of
        // `rule-break: none`.
        _ = PropertyTracker.logOnce(
            key: "gapdec.break.unknown." + name,
            message: "\(name): unknown keyword — kept NORMAL (CSS initial)")
        return .normal
    }
}
