//
//  KeptSpaceLines.swift
//  StyleEngine/typography/inline — wave 60, round 7 (a-float-beside-pre-wrap-text).
//
//  The lines of a text that keeps its spaces. With `white-space: pre` only the written
//  line breaks end a line; with `pre-wrap` a line may also end behind a run of spaces,
//  which hangs and does not have to fit (css-text-3 §4.1.3). GreedyLineBreaker makes
//  one space out of every run, so it cannot serve here.
//

import CoreGraphics

enum KeptSpaceLines {

    /// - Parameter maxWidth: nil for a text that does not wrap.
    /// A break takes the place of the last space before it, as in GreedyLineBreaker.
    static func lines(_ text: String, maxWidth: CGFloat?, measure: (String) -> CGFloat) -> [String] {
        let written = text.components(separatedBy: "\n")
        guard let maxWidth else { return written }
        return written.flatMap { wrapped($0, maxWidth, measure) }
    }

    private static func wrapped(_ line: String, _ maxWidth: CGFloat, _ measure: (String) -> CGFloat) -> [String] {
        var out: [String] = [], current = ""
        for piece in pieces(line) {
            let next = current + piece
            // Only what stands before the hanging spaces has to fit.
            let solid = String(next.reversed().drop { $0 == " " }.reversed())
            if !current.isEmpty, current.last == " ", measure(solid) > maxWidth {
                out.append(String(current.dropLast()))
                current = piece
            } else {
                current = next
            }
        }
        return out + [current]
    }

    /// Words, each with the spaces behind it.
    private static func pieces(_ line: String) -> [String] {
        var out: [String] = [], word = ""
        for letter in line {
            if letter != " ", word.last == " " { out.append(word); word = "" }
            word.append(letter)
        }
        return word.isEmpty ? out : out + [word]
    }
}
