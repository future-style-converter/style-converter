// typography/inline — wave 58 (lane L10): `vertical-align` declared on a
// line member. Only the sup and sub TAGS shifted before; a declaration made
// the fold refuse the line (css-text/boundary-shaping/boundary-shaping-002).
import CoreGraphics

/// MemberVerticalAlign — read the wire value into what the span ring can
/// draw (CSS 2.1 §10.8.1):
///   - `baseline`: no shift;
///   - `super` / `sub`: the shift the sup and sub tags already use;
///   - a length: raise (positive) or lower (negative) by that distance; `em`
///     is the member's own font size.
/// Percentages (of the line height) and the line-relative keywords (top,
/// bottom, middle, text-top, text-bottom) answer nil: the fold refuses.
/// Twin: MemberVerticalAlign.kt.
enum MemberVerticalAlign {

    /// The readable values.
    enum Value: Equatable {
        case baseline
        case keyword(up: Bool)
        /// Exactly one of `px` and `em` (own font sizes) is set.
        case length(px: Double?, em: Double?)
    }

    /// The wire value, or nil when this ring cannot draw it.
    static func of(_ data: IRValue) -> Value? {
        guard case .object(let obj) = data else { return nil }
        switch obj["type"]?.stringValue {
        case "keyword":
            switch obj["value"]?.stringValue?.uppercased() {
            case "BASELINE": return .baseline
            case "SUPER": return .keyword(up: true)
            case "SUB": return .keyword(up: false)
            default: return nil
            }
        case "length":
            // Absolute lengths arrive resolved.
            if let px = obj["px"]?.doubleValue { return .length(px: px, em: nil) }
            // Font-relative ones keep their unit: only `em` is modelled.
            guard case .object(let original)? = obj["original"],
                  let v = original["v"]?.doubleValue,
                  original["u"]?.stringValue?.uppercased() == "EM" else { return nil }
            return .length(px: nil, em: v)
        default:
            return nil
        }
    }

    /// The shift of a member whose own size is `sizePx` or, when that is
    /// nil, `sizeEm` times its parent's (1 when undeclared). A declaration
    /// replaces the sup/sub tag's UA shift (author over user agent,
    /// css-cascade-4 §6.1). nil = on the baseline.
    static func shift(_ value: Value, sizePx: CGFloat?, sizeEm: CGFloat?) -> InlineSpanRing.VerticalShift? {
        switch value {
        case .baseline:
            return nil
        case .keyword(let up):
            return InlineSpanRing.VerticalShift(up: up)
        case .length(let px, let em):
            // `em` against the member's own size: px when it has one, else a
            // factor of the parent's, which composeNested rescales.
            var lengthPx: CGFloat? = px.map { CGFloat($0) }
            var lengthEm: CGFloat? = nil
            if lengthPx == nil, let em {
                if let sizePx { lengthPx = sizePx * CGFloat(em) } else { lengthEm = CGFloat(em) * (sizeEm ?? 1) }
            }
            let amount = lengthPx ?? lengthEm ?? 0
            if amount == 0 { return nil }
            return InlineSpanRing.VerticalShift(up: amount > 0, lengthPx: lengthPx, lengthEm: lengthEm)
        }
    }
}
