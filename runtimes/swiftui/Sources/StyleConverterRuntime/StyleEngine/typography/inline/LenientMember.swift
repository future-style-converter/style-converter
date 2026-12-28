//
//  LenientMember.swift
//  StyleEngine/typography/inline — wave 60 (one-refused-member-breaks-the-sentence).
//
//  A member of a line with a declaration the line cannot draw loses THAT declaration,
//  with a line in the log; the sentence stays whole. Before, `<abbr>`, `opacity` or a
//  higher `line-height` on three words put every piece of the paragraph on a line of
//  its own.
//
//  Three declarations are rewritten instead of dropped: `opacity` goes into the alpha
//  of the member's colours, `text-transform: capitalize` into its letters, and
//  `vertical-align: middle` into a shift.
//
//  Twin: typography/inline/LenientMember.kt on Compose.
//

import CoreGraphics

enum LenientMember {

    /// What the line can draw of a member.
    struct Cleaned {
        var tag: String
        var properties: [IRProperty]
        /// Its own line height when that is above the paragraph's.
        var tallLine: MemberTextStyle.Line?
        var middle = false
        var unbroken: String?
    }

    /// Declarations about other things than the drawing of one inline box; they go without a word.
    private static let silent: Set<String> = [
        "Display", "Opacity", "ZIndex", "Cursor", "Content", "FlexGrow", "FlexShrink", "FlexBasis", "AlignSelf", "Order", "Quotes",
        "CounterIncrement", "CounterReset", "CounterSet",
    ]

    static func cleaned(_ member: IRComponent, host: [IRProperty], hostPx: CGFloat) -> Cleaned {
        let own = member.meta?.sourceTag?.lowercased() ?? "span"
        // A tag without a style of its own is a span (HTML §15.3).
        let tag = InlineSpanRing.styledMemberTags.contains(own) ? own : "span"
        var out = Cleaned(tag: tag, properties: [])
        let declared = PhraseMember.declared(own, own: member.properties, host: host)
        for prop in faded(declared, host: host) where !InertInitialValue.holds(prop) && !silent.contains(prop.type) {
            switch prop.type {
            case "TextTransform": continue   // MemberCase.lenient
            case "WhiteSpace":
                let mode = ValueExtractors.extractKeyword(prop.data)?.lowercased()
                if mode == "nowrap" || mode == "pre" { out.unbroken = mode; continue }
                if mode == "normal" { continue }
            case "VerticalAlign" where BoxLine.alignWord(member) == "MIDDLE": out.middle = true; continue
            case "LineHeight":
                if let line = higherLine(prop, declared, host, hostPx) { out.tallLine = line; continue }
            case "TextAlign", "TextIndent": continue
            default: break
            }
            if let reason = refusal(tag, prop, declared, host) { dropped(prop.type, reason) } else { out.properties.append(prop) }
        }
        return out
    }

    static func dropped(_ type: String, _ reason: String = "") {
        _ = PropertyTracker.logOnce(key: "inline-member:dropped:\(type)",
                                    message: "inline member: \(type) is not drawn, the text stays (\(reason))")
    }

    /// The fold's own question, asked for one declaration.
    private static func refusal(_ tag: String, _ prop: IRProperty, _ all: [IRProperty], _ host: [IRProperty]) -> String? {
        var with = [prop]
        // `unicode-bidi` and `direction` are read together, a letter-spacing in em with the size.
        if prop.type == "Direction" { with += all.filter { $0.type == "UnicodeBidi" } }
        if prop.type == "LetterSpacing" { with += all.filter { $0.type == "FontSize" } }
        if case .refused(let reason) = InlineSpanRing.admit(tag: tag, properties: with, hostProperties: host, foldOwned: true) {
            return reason
        }
        guard MemberSideSpace.ownedTypes.contains(prop.type) else { return nil }
        if case .refused(let reason) = MemberSideSpace.of([prop], hostProperties: host, fontPx: 16) { return reason }
        return nil
    }

    private static func higherLine(_ prop: IRProperty, _ own: [IRProperty], _ host: [IRProperty], _ hostPx: CGFloat) -> MemberTextStyle.Line? {
        var values = MemberTextStyle.Values()
        guard case .refused? = MemberTextStyle.answer(prop, among: own, tag: "span", host: host, into: &values) else { return nil }
        if let factor = prop.data["multiplier"]?.doubleValue { return .factor(CGFloat(factor)) }
        return ClampReads.px(prop.data).map { .px($0) }
    }

    /// css-color-4 §3.3: `opacity` of a box whose parts do not lie over each other is an alpha of each.
    private static func faded(_ declared: [IRProperty], host: [IRProperty]) -> [IRProperty] {
        guard let prop = declared.last(where: { $0.type == "Opacity" }), let opacity = alpha(prop.data), opacity < 1 else { return declared }
        var list = declared
        if !list.contains(where: { $0.type == "Color" && $0.data["srgb"] != nil }) {
            let ink = host.last { $0.type == "Color" }?.data["srgb"]
            let black: IRValue = .object(["r": .double(0), "g": .double(0), "b": .double(0)])
            list.removeAll { $0.type == "Color" }
            list.append(IRProperty(type: "Color", data: .object(["srgb": ink ?? black])))
        }
        return list.map { p in
            guard case .object(var srgb)? = p.data["srgb"] else { return p }
            srgb["a"] = .double((srgb["a"]?.doubleValue ?? 1) * opacity)
            return IRProperty(type: p.type, data: .object(["srgb": .object(srgb)]))
        }
    }

    private static func alpha(_ data: IRValue) -> Double? {
        data.doubleValue ?? data["alpha"]?.doubleValue ?? data["value"]?.doubleValue
    }

    /// How far a member with `vertical-align: middle` is raised: its middle stands half an `x` over the
    /// line's baseline (CSS 2.1 §10.8.1), its own middle is half of ascent minus descent.
    static func middleShift(line: LineAtom.Font, memberPx: CGFloat) -> CGFloat {
        guard line.size > 0 else { return 0 }
        return line.halfX - (line.ascent - line.descent) / line.size * memberPx / 2
    }
}
