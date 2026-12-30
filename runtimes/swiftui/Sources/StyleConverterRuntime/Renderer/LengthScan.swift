//
//  LengthScan.swift
//  Renderer — wave 61. The walk over one CSS text for LengthText: tokens of
//  css-syntax-3 §4.3, of which only dimensions and math functions are changed.
//
//  Twin: LengthScan in core/renderer/LengthText.kt on Compose.
//

import Foundation

struct LengthScan {
    private let bytes: [UInt8]
    private let bases: LengthText.Bases
    private var at = 0
    private var out: [UInt8] = []

    static let math: [String] = ["env", "calc", "min", "max", "clamp", "round", "mod", "rem", "abs", "sign", "hypot"]

    init(_ text: String, _ bases: LengthText.Bases) {
        bytes = Array(text.utf8)
        self.bases = bases
    }

    mutating func run() -> String {
        while at < bytes.count {
            let c = bytes[at]
            if c == 0x22 || c == 0x27 {                          // quoted text
                copy(to: endOfQuote(at))
            } else if c == 0x23 {                                // #1e3em is a colour or an id
                copy(to: endOfName(at + 1))
            } else if startsNumber(at) {
                number()
            } else if startsName(at) {
                name()
            } else {
                copy(to: at + 1)
            }
        }
        return String(decoding: out, as: UTF8.self)
    }

    private mutating func copy(to end: Int) {
        let end = min(max(end, at + 1), bytes.count)
        out.append(contentsOf: bytes[at..<end])
        at = end
    }

    private mutating func number() {
        let digits = endOfNumber(at)
        let end = endOfName(digits)
        let unit = string(digits, end)
        guard end > digits, let v = Double(string(at, digits)), let px = bases.pixels(v, unit) else { return copy(to: end) }
        out.append(contentsOf: LengthText.written(px).utf8)
        at = end
    }

    private mutating func name() {
        let end = endOfName(at)
        guard end < bytes.count, bytes[end] == 0x28 else { return copy(to: end) }
        let word = string(at, end).lowercased()
        let close = endOfBrackets(end)
        if word == "url" { return copy(to: close) }
        if Self.math.contains(word) {
            let math = string(at, close)
            let px = LengthText.evaluated(math, bases, percent: nil).map(LengthText.written)
            if let value = px ?? LengthText.plain(math) {
                out.append(contentsOf: value.utf8)
                at = close
                return
            }
        }
        // Another function, or one the layout has to finish: its arguments are read on their own.
        copy(to: end + 1)
    }

    private func string(_ from: Int, _ to: Int) -> String { String(decoding: bytes[from..<to], as: UTF8.self) }

    // MARK: - Tokens

    private func byte(_ i: Int) -> UInt8 { i < bytes.count ? bytes[i] : 0 }
    private func isDigit(_ i: Int) -> Bool { (0x30...0x39).contains(byte(i)) }
    private func isLetter(_ i: Int) -> Bool {
        let c = byte(i)
        return (0x41...0x5A).contains(c & 0xDF) || c == 0x5F || c >= 0x80 || c == 0x5C
    }

    private func startsNumber(_ i: Int) -> Bool {
        let sign = byte(i) == 0x2B || byte(i) == 0x2D ? i + 1 : i
        return isDigit(sign) || byte(sign) == 0x2E && isDigit(sign + 1)
    }

    /// Letters, or a hyphen in front of them.
    private func startsName(_ i: Int) -> Bool { isLetter(i) || byte(i) == 0x2D && (isLetter(i + 1) || byte(i + 1) == 0x2D) }

    private func endOfNumber(_ start: Int) -> Int {
        var i = byte(start) == 0x2B || byte(start) == 0x2D ? start + 1 : start
        while isDigit(i) { i += 1 }
        if byte(i) == 0x2E, isDigit(i + 1) { i += 1; while isDigit(i) { i += 1 } }
        // An exponent, not the first letter of `em`.
        guard byte(i) & 0xDF == 0x45 else { return i }
        let sign = byte(i + 1) == 0x2B || byte(i + 1) == 0x2D ? i + 2 : i + 1
        guard isDigit(sign) else { return i }
        i = sign
        while isDigit(i) { i += 1 }
        return i
    }

    private func endOfName(_ start: Int) -> Int {
        var i = start
        while isLetter(i) || isDigit(i) || byte(i) == 0x2D { i += byte(i) == 0x5C ? 2 : 1 }
        return min(i, bytes.count)
    }

    private func endOfQuote(_ start: Int) -> Int {
        var i = start + 1
        while i < bytes.count, bytes[i] != bytes[start] { i += bytes[i] == 0x5C ? 2 : 1 }
        return min(i + 1, bytes.count)
    }

    /// Behind the bracket that closes the one at `open`.
    private func endOfBrackets(_ open: Int) -> Int {
        var depth = 0, i = open
        while i < bytes.count {
            switch bytes[i] {
            case 0x22, 0x27: i = endOfQuote(i); continue
            case 0x28: depth += 1
            case 0x29: depth -= 1
            default: break
            }
            i += 1
            if depth == 0 { return i }
        }
        return bytes.count
    }

    /// `calc(1em + 2px)` and nothing before or behind it.
    static func isOneFunction(_ text: String) -> Bool {
        let scan = LengthScan(text, .init(em: nil))
        let end = scan.startsName(0) ? scan.endOfName(0) : 0
        return end > 0 && scan.byte(end) == 0x28 && math.contains(scan.string(0, end).lowercased())
            && scan.endOfBrackets(end) == scan.bytes.count
    }
}
