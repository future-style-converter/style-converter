//
//  LengthShare.swift
//  StyleEngine/core/variables — wave 61 (repair R2: a share and a length together).
//
//  `calc(50% - 8px)`, `min(5ch, 30%)`, `clamp(16px, 40%, 48px)`: css-values-4 §10.9
//  gives such an expression a type "length with percentages", and its pixels are known
//  where the size is known that the property's percentage counts from. This is the one
//  evaluator for that: the place that knows its basis asks `px`, a place that needs the
//  share and the pixels apart asks `split`.
//
//  em, rem and the font units have their pixels by now (ComputedLengths). Page units
//  have them when the caller names the page. Whatever is not known makes nil: the caller
//  takes the property's initial value and logs. Never NaN, never infinite.
//
//  Twin: core/variables/LengthShare.kt on Compose.
//

import CoreGraphics
import Foundation

enum LengthShare {

    /// Pixels of `text` (`calc(…)`, `min(…)`, `50%`, `12px`, `0`) where 100% is `basis`; nil is not readable.
    static func px(_ text: String, of basis: CGFloat, viewport: CGSize? = nil) -> CGFloat? {
        value(text, Double(basis), known(viewport)).map { CGFloat($0) }
    }

    /// The share (0.5 for 50%) and the pixels `text` is the sum of. Nil when it is no such
    /// sum (`min(50%, 40px)`): then only `px` with the basis tells.
    static func split(_ text: String, viewport: CGSize? = nil) -> (share: CGFloat, px: CGFloat)? {
        split(text, known(viewport))
    }

    /// Whether `split` can take `text` apart.
    static func isLinear(_ text: String, viewport: CGSize? = nil) -> Bool { split(text, viewport: viewport) != nil }

    /// Sizes that are no multiple of a rounding step, and one that every bound in px lies below.
    private static let probes = [1.3, 517.7, 1_000_003.9]

    static func split(_ text: String, _ base: CalcEvaluator.EvalContext) -> (share: CGFloat, px: CGFloat)? {
        guard let none = value(text, 0, base), let whole = value(text, 1000, base) else { return nil }
        let share = (whole - none) / 1000
        for basis in probes {
            guard let found = value(text, basis, base) else { return nil }
            guard abs(found - none - share * basis) <= 1e-6 * max(1, basis) else { return nil }
        }
        return (CGFloat(share), CGFloat(none))
    }

    private static func value(_ text: String, _ basis: Double, _ base: CalcEvaluator.EvalContext) -> Double? {
        guard basis.isFinite else { return nil }
        // 0 is a length without a unit (css-values-4 §6).
        if let bare = Double(text.trimmingCharacters(in: .whitespacesAndNewlines)) { return bare == 0 ? 0 : nil }
        var ctx = base
        ctx.percentBasisPx = basis
        return CalcEvaluator.evaluatePx(text, ctx: ctx)
    }

    /// The text of `{"expr":…}`, `{"type":"raw","value":…}` or a bare string when `px` can
    /// read it once the side is known; nil otherwise.
    static func readable(_ value: IRValue?) -> String? {
        let object = value?.objectValue
        let held = object?["expr"] ?? object?["value"] ?? value
        guard let text = held?.stringValue, px(text, of: 100) != nil else { return nil }
        return text
    }

    private static func known(_ viewport: CGSize?) -> CalcEvaluator.EvalContext {
        var ctx = CalcEvaluator.EvalContext(unknownUnits: ["em"])
        if let viewport {
            ctx.viewportWidth = Double(viewport.width)
            ctx.viewportHeight = Double(viewport.height)
        } else {
            ctx.unknownUnits.formUnion(["vw", "vh", "vmin", "vmax"])
        }
        return ctx
    }
}
