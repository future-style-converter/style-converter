//
//  MemberCase.swift
//  StyleEngine/typography/inline — wave 60.
//
//  `text-transform` in a folded line. The label applies the line's keyword to the
//  whole merged string, and then neither the members' ranges nor a member's own
//  `none` survive, so the fold refused every such line. Upper and lower case look
//  at one letter at a time (css-text-3 §2.1): the fold writes them into each
//  piece, and the label is told that it is done.
//

enum MemberCase: Equatable {
    case asWritten, upper, lower
    /// `capitalize` and the width keywords.
    case refused
    /// `capitalize` in LineFold, which cuts the line into words itself.
    case capitalized

    /// As `of`, with `capitalize`; a width keyword is dropped, and that is logged.
    static func lenient(_ properties: [IRProperty], over outer: MemberCase = .asWritten) -> MemberCase {
        let read = of(properties, over: outer)
        guard read == .refused, let prop = properties.last(where: { $0.type == "TextTransform" }) else { return read }
        if ValueExtractors.normalize(ValueExtractors.extractKeyword(prop.data)) == "CAPITALIZE" { return .capitalized }
        LenientMember.dropped("TextTransform")
        return outer
    }

    /// What `properties` declare, else `outer`.
    static func of(_ properties: [IRProperty], over outer: MemberCase = .asWritten) -> MemberCase {
        guard let prop = properties.last(where: { $0.type == "TextTransform" }) else { return outer }
        if InertInitialValue.holds(prop) { return .asWritten }
        switch ValueExtractors.extractKeyword(prop.data).map(ValueExtractors.normalize) {
        case "UPPERCASE": return .upper
        case "LOWERCASE": return .lower
        case "NONE": return .asWritten
        default: return .refused
        }
    }

    /// `text` behind the letter `before`: `capitalize` leaves the rest of a word that began there alone.
    func apply(_ text: String, after before: Character) -> String {
        guard self == .capitalized, before.isLetter || before.isNumber else { return apply(text) }
        let rest = text.prefix { $0.isLetter || $0.isNumber }
        return rest + apply(String(text.dropFirst(rest.count)))
    }

    func apply(_ text: String) -> String {
        switch self {
        case .upper: return text.uppercased()
        case .lower: return text.lowercased()
        case .capitalized: return TextTransformApplier.renderString(text, textCase: nil, capitalize: true)
        case .asWritten, .refused: return text
        }
    }
}
