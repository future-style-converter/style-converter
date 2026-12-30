//
//  CalcEvaluator.swift
//  StyleEngine/core/variables — wave 6 (dynamic values, issue #32).
//
//  Small css-values-3 §8 calc() evaluator over the PRESERVED original
//  expression string (the converter ships var()/calc() verbatim —
//  schema/spec/02-values.md). Grammar subset:
//
//    sum     := product (('+'|'-') product)*
//    product := unary (('*'|'/') unary)*
//    unary   := ['-'|'+'] term
//    term    := NUMBER unit? | 'env(' NAME (',' sum)? ')' | 'pi' | 'e' | 'infinity' | 'NaN' | '(' sum ')' | 'calc(' sum ')'
//             | ('min(' | 'max(' | 'clamp(') sum (',' sum)* ')'      (wave 60)
//             | ('round(' | 'mod(' | 'rem(' | 'abs(' | 'sign(' | 'hypot(') …   (wave 61, CalcFunctions)
//
//  Terms are typed: a LENGTH (canonical px), a bare NUMBER, and since wave 61
//  an ANGLE, a TIME or a SHARE without a basis. §8.1 type checking: +/- need matching types, * needs at least one number,
//  / needs a number divisor — anything else evaluates to nil so the
//  caller treats the declaration as unresolvable (→ unset), never as a
//  guessed pixel value.
//
//  EvalContext mirrors the wave-6 design: percent resolves against the
//  containing-block width channel (wave 3), em against the inherited /
//  element font-size (inheritance channel), rem against the 16px root
//  default the web harness uses, viewport units against the
//  environment-supplied viewport (#39).
//

import Foundation

enum CalcEvaluator {

    /// Everything a calc() term can need to become absolute pixels.
    /// Built by DynamicValueResolver from the renderer's channels.
    struct EvalContext {
        /// em basis — the element's font size (which IS the inherited
        /// size unless the element declares its own, css-values-4 §6.1).
        var fontSizePx: Double = 16.0
        /// rem basis — root font size; 16 to match the web harness root.
        var rootFontSizePx: Double = 16.0
        /// % basis — containing-block width in px (wave-3 channel).
        /// nil = indefinite → any % term makes the whole calc nil.
        var percentBasisPx: Double? = nil
        /// vw / vh bases — environment-supplied viewport (#39).
        var viewportWidth: Double = 390.0
        var viewportHeight: Double = 844.0
        /// `cqw` / `cqi` basis — the content width of the size container; nil = none.
        var containerWidthPx: Double? = nil
        /// Units whose basis the caller has not got: a term with one makes the whole nil
        /// (wave 61: ComputedLengths runs before the size of the page is known).
        var unknownUnits: Set<String> = []
        /// Asked about a unit that counts from the font (wave 61: `ch`, `lh`, …); nil = not known.
        var perUnit: ((String) -> Double?)? = nil
    }

    /// What a value is (§8.1): a length in pixels, an angle in degrees, a time in milliseconds,
    /// or a share in per cent that has no basis here.
    enum Kind { case number, length, angle, time, share }

    struct Value {
        var v: Double
        var kind: Kind
        static func px(_ v: Double) -> Value { Value(v: v, kind: .length) }
    }

    /// The value of `calc(10deg + 20deg)`, `max(1, 2)`, `50%`, … with its type; nil when it has none.
    static func result(_ expr: String, ctx: EvalContext = EvalContext()) -> Value? {
        // Tokenless scanner state: work on a whitespace-tolerant cursor.
        var s = Scanner(text: expr)
        // Parse one full sum, then require end-of-input (trailing junk
        // means we mis-parsed — refuse rather than half-apply).
        guard let value = parseSum(&s, ctx: ctx), s.atEnd else { return nil }
        if value.kind == .length { return .px(held(value.v)) }
        return value.v.isFinite ? value : nil
    }

    /// A length without an end is the longest there is, and one that is no number is 0 (css-values-4 §10.9.1, §10.12).
    static func held(_ px: Double) -> Double {
        if px.isFinite { return px }
        return px.isNaN ? 0 : px > 0 ? longest : -longest
    }

    /// As on Compose, whose layout holds no more on every device.
    static let longest = 8190.0

    /// Evaluate a preserved expression ("calc(100% - 40px)", "64px",
    /// "calc(calc(100% - 20px) / 2)") to absolute pixels. nil when any
    /// term is unresolvable in `ctx` — caller decides the degrade path.
    static func evaluatePx(_ expr: String, ctx: EvalContext) -> Double? {
        // A bare number is not a length — "calc(2 * 3)" can't size a box.
        guard let value = result(expr, ctx: ctx), value.kind == .length else { return nil }
        return value.v
    }

    // MARK: - Recursive-descent parser

    /// sum := product (('+'|'-') product)*   — additive terms must be
    /// of one type (css-values-3 §8.1 type check).
    private static func parseSum(_ s: inout Scanner, ctx: EvalContext) -> Value? {
        guard var acc = parseProduct(&s, ctx: ctx) else { return nil }
        while let op = s.peekOperator(["+", "-"]) {
            s.consumeOperator()
            guard let rhs = parseProduct(&s, ctx: ctx) else { return nil }
            // Mixed length ± number is a type error per §8.1.
            guard acc.kind == rhs.kind else { return nil }
            acc.v = op == "+" ? acc.v + rhs.v : acc.v - rhs.v
        }
        return acc
    }

    /// product := unary (('*'|'/') unary)* — * needs ≥1 number side,
    /// / needs a non-zero number divisor (§8.1).
    private static func parseProduct(_ s: inout Scanner, ctx: EvalContext) -> Value? {
        guard var acc = parseUnary(&s, ctx: ctx) else { return nil }
        while let op = s.peekOperator(["*", "/"]) {
            s.consumeOperator()
            guard let rhs = parseUnary(&s, ctx: ctx) else { return nil }
            if op == "*" {
                // length × number (either order) scales the length;
                // length × length has no CSS type (§8.1) — refuse.
                guard acc.kind == .number || rhs.kind == .number else { return nil }
                acc = Value(v: acc.v * rhs.v, kind: rhs.kind == .number ? acc.kind : rhs.kind)
            } else {
                // Division: divisor must be a number and non-zero (§8.1).
                guard rhs.kind == .number, rhs.v != 0 else { return nil }
                acc.v /= rhs.v
            }
        }
        return acc
    }

    /// unary := ['-'|'+'] term — sign folds into the value.
    private static func parseUnary(_ s: inout Scanner, ctx: EvalContext) -> Value? {
        let negative = s.consumeSign()
        guard let term = parseTerm(&s, ctx: ctx) else { return nil }
        return negative ? Value(v: -term.v, kind: term.kind) : term
    }

    /// term := NUMBER unit? | '(' sum ')' | 'calc(' sum ')' — nesting
    /// (`calc(calc(100% - 20px) / 2)`) recurses through parseSum.
    private static func parseTerm(_ s: inout Scanner, ctx: EvalContext) -> Value? {
        s.skipSpace()
        // Nested calc( — css-values-3 §8: calc() inside calc() is legal
        // and equivalent to plain parens.
        if s.consume(keyword: "calc(") || s.consume(keyword: "(") {
            guard let inner = parseSum(&s, ctx: ctx), s.consume(keyword: ")")
            else { return nil }
            return inner
        }
        if s.consume(keyword: "env(") { return environment(&s, ctx: ctx) }
        for name in ["min", "max", "clamp"] + CalcFunctions.names where s.consume(keyword: name + "(") {
            return function(name, &s, ctx: ctx)
        }
        // Otherwise: a dimension token — number + optional unit.
        guard let n = s.consumeNumber() else { return s.consumeNamed().map { Value(v: $0, kind: .number) } }
        let unit = s.consumeUnit()
        return typed(value: n, unit: unit, ctx: ctx)
    }

    /// `env(safe-area-inset-top, 4px)` (css-env-1 §3). A page is laid out inside the safe area of the screen, so what
    /// the notch takes of the page is 0, as in a browser window. A name nobody knows is its fallback.
    private static func environment(_ s: inout Scanner, ctx: EvalContext) -> Value? {
        s.skipSpace()
        let name = s.rest.prefix { $0.isLetter || $0.isNumber || $0 == "-" }
        s.rest = s.rest[name.endIndex...]
        let fallback = s.consume(keyword: ",") ? parseSum(&s, ctx: ctx) : nil
        guard let value = safeArea.contains(String(name)) ? .px(0) : fallback, s.consume(keyword: ")") else { return nil }
        return value
    }

    private static let safeArea = Set(["top", "right", "bottom", "left"].map { "safe-area-inset-" + $0 })

    /// `min()`, `max()`, `clamp(MIN, VAL, MAX)` = `max(MIN, min(VAL, MAX))` (css-values-4 §10.2)
    /// and the functions of CalcFunctions. The arguments are all of one type.
    private static func function(_ name: String, _ s: inout Scanner, ctx: EvalContext) -> Value? {
        var args: [Value] = []
        let strategy = name == "round" ? CalcFunctions.strategies.first { s.consume(keyword: $0) } : nil
        if strategy != nil, !s.consume(keyword: ",") { return nil }
        repeat {
            guard let arg = parseSum(&s, ctx: ctx) else { return nil }
            args.append(arg)
        } while s.consume(keyword: ",")
        guard s.consume(keyword: ")"), let kind = args.first?.kind, args.allSatisfy({ $0.kind == kind }) else { return nil }
        let all = args.map(\.v)
        let result: Double?
        switch name {
        case "min": result = all.min()
        case "max": result = all.max()
        case "clamp": result = all.count == 3 ? max(all[0], min(all[1], all[2])) : nil
        // `round(1.4)` alone is to the next whole number; a length needs its step.
        default: result = CalcFunctions.value(name, strategy, kind == .number && name == "round" && all.count == 1 ? all + [1] : all)
        }
        // An endless length may end in another function: `min(1e400px, 80px)`.
        guard let result, result.isFinite || kind == .length else { return nil }
        // The sign of a length is a number (§10.6); that of a share is not known without its basis.
        if name == "sign" { return kind == .share ? nil : Value(v: result, kind: .number) }
        return Value(v: result, kind: kind)
    }

    /// Dimension → typed Value using the context bases. nil = a unit we
    /// can't resolve statically (unknown unit, % with no basis).
    private static func typed(value: Double, unit written: String,
                              ctx: EvalContext) -> Value? {
        let unit = pageUnit(written)
        if ctx.unknownUnits.contains(unit) { return nil }
        switch unit {
        // Unitless — a number term (multiplier / divisor).
        case "":     return Value(v: value, kind: .number)
        // css-values-4 §7.1 and §7.2.
        case "deg":  return Value(v: value, kind: .angle)
        case "grad": return Value(v: value * 0.9, kind: .angle)
        case "rad":  return Value(v: value * 180 / Double.pi, kind: .angle)
        case "turn": return Value(v: value * 360, kind: .angle)
        case "s":    return Value(v: value * 1000, kind: .time)
        case "ms":   return Value(v: value, kind: .time)
        // Absolute units at the converter's 96dpi baseline
        // (schema/spec/02-values.md normalization table).
        case "px":   return .px(value)
        case "pt":   return .px(value * 4.0 / 3.0)
        case "pc":   return .px(value * 16.0)
        case "in":   return .px(value * 96.0)
        case "cm":   return .px(value * 96.0 / 2.54)
        case "mm":   return .px(value * 96.0 / 25.4)
        case "q":    return .px(value * 96.0 / 25.4 / 4.0)
        // Font-relative — the wave-6 EvalContext bases.
        case "em":   return .px(value * ctx.fontSizePx)
        case "rem":  return .px(value * ctx.rootFontSizePx)
        // Percent — containing-block width channel; without one it is a
        // share, and no length (the declaration degrades to unset/auto).
        case "%":
            guard let basis = ctx.percentBasisPx else { return Value(v: value, kind: .share) }
            return .px(value / 100.0 * basis)
        // Viewport units — environment-supplied geometry (#39).
        case "vw":   return .px(value / 100.0 * ctx.viewportWidth)
        case "vh":   return .px(value / 100.0 * ctx.viewportHeight)
        case "vmin": return .px(value / 100.0 * min(ctx.viewportWidth, ctx.viewportHeight))
        case "vmax": return .px(value / 100.0 * max(ctx.viewportWidth, ctx.viewportHeight))
        // Without a container these count from the page (css-contain-3 §5.1).
        case "cqw", "cqi": return ctx.containerWidthPx.map { .px(value / 100.0 * $0) } ?? typed(value: value, unit: "vw", ctx: ctx)
        case "cqh", "cqb": return typed(value: value, unit: "vh", ctx: ctx)
        case "cqmin": return typed(value: value, unit: "vmin", ctx: ctx)
        case "cqmax": return typed(value: value, unit: "vmax", ctx: ctx)
        // Font units have a basis when the caller knows the font; anything
        // else (fr/…) is refused, never guessed.
        default:     return ctx.perUnit?(unit).map { .px(value * $0) }
        }
    }

    /// `svw`, `dvh`, `vi` … on the four page units: one page size counts here (css-values-4 §6.1.2.2).
    static func pageUnit(_ unit: String) -> String {
        var name = unit
        if name.count > 2, let first = name.first, "sld".contains(first), name.dropFirst().first == "v" { name.removeFirst() }
        return name == "vi" ? "vw" : name == "vb" ? "vh" : name
    }

    // MARK: - Character scanner

    /// Minimal cursor over the expression string. Kept private — the
    /// public surface is evaluatePx only.
    private struct Scanner {
        /// Remaining unparsed input.
        var rest: Substring
        init(text: String) { rest = Substring(text) }

        /// True when only whitespace remains.
        var atEnd: Bool {
            rest.allSatisfy(\.isWhitespace)
        }

        /// Drop leading whitespace.
        mutating func skipSpace() {
            while let c = rest.first, c.isWhitespace {
                rest = rest.dropFirst()
            }
        }

        /// Peek (don't consume) the next operator if it's in `ops`.
        func peekOperator(_ ops: [Character]) -> Character? {
            var copy = self
            copy.skipSpace()
            guard let c = copy.rest.first, ops.contains(c) else { return nil }
            return c
        }

        /// Consume the operator peeked above (single char).
        mutating func consumeOperator() {
            skipSpace()
            rest = rest.dropFirst()
        }

        /// Consume a leading sign on a term. Returns true for '-'.
        /// NOTE: css-values-3 requires whitespace around binary +/- ;
        /// the parser structure already disambiguates because signs are
        /// only consumed where a TERM is expected.
        mutating func consumeSign() -> Bool {
            skipSpace()
            if rest.first == "-" { rest = rest.dropFirst(); return true }
            if rest.first == "+" { rest = rest.dropFirst() }
            return false
        }

        /// Case-insensitive keyword consume ("calc(", "(", ")").
        mutating func consume(keyword: String) -> Bool {
            skipSpace()
            guard rest.prefix(keyword.count).lowercased() == keyword else { return false }
            rest = rest.dropFirst(keyword.count)
            return true
        }

        /// Consume a decimal number ("100", "1.5", ".5"). nil when the
        /// cursor isn't at a digit or dot.
        mutating func consumeNumber() -> Double? {
            skipSpace()
            var digits = ""
            while let c = rest.first, c.isNumber || c == "." {
                digits.append(c)
                rest = rest.dropFirst()
            }
            // An exponent (css-syntax-3 §4.3.12), not the first letter of `em`.
            let tail = rest.dropFirst().first.map { $0 == "+" || $0 == "-" } == true ? rest.dropFirst(2) : rest.dropFirst()
            if !digits.isEmpty, rest.first?.lowercased() == "e", tail.first?.isNumber == true {
                let power = tail.prefix(while: \.isNumber)
                digits += rest[rest.startIndex..<power.endIndex]
                rest = rest[power.endIndex...]
            }
            return digits.isEmpty ? nil : Double(digits)
        }

        /// Consume `pi`, `e`, `infinity` or `NaN`, which are numbers (css-values-4 §10.7).
        mutating func consumeNamed() -> Double? {
            let word = rest.prefix(while: \.isLetter)
            guard let value = ["pi": Double.pi, "e": M_E, "infinity": Double.infinity, "nan": Double.nan][word.lowercased()] else { return nil }
            rest = rest[word.endIndex...]
            return value
        }

        /// Consume a trailing unit token ("px", "em", "%", …) — letters
        /// or the percent sign, lowercased for the unit table.
        mutating func consumeUnit() -> String {
            if rest.first == "%" { rest = rest.dropFirst(); return "%" }
            var unit = ""
            while let c = rest.first, c.isLetter {
                unit.append(c)
                rest = rest.dropFirst()
            }
            return unit.lowercased()
        }
    }
}
