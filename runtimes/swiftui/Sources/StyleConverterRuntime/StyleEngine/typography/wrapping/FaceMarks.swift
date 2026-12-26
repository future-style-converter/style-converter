//
//  FaceMarks.swift
//  StyleEngine/typography/wrapping — wave 58 (item 58.37).
//
//  Lets the greedy pre-break measure a bold word as bold. The line fold hands
//  its measurer bare strings, so a word in another face was measured in the
//  paragraph's: too narrow, and TextKit then broke the line it ends once more.
//  Here each letter of such a word is swapped for a private-use character that
//  names the letter AND the face; the fold moves whole words and never looks
//  at letters, and `unmark` puts them back. Twin: FaceMarks.kt.
//
//  Only letters and digits are swapped, and the signs of a monospaced word
//  (`get()`), which are as wide as its letters: every character the fold breaks
//  at stays itself.
//

import Foundation

struct FaceMarks {
    /// The text to fold; as many characters as the text it was made from.
    let text: String
    private let faces: [InlineSpanRing.Style]

    /// One stretch of a marked string with one face; nil = the paragraph's.
    /// `extra`: the strips that stand beside its letters (wave 59).
    struct Piece: Equatable {
        let text: String
        var face: InlineSpanRing.Style?
        var extra: CGFloat = 0
    }

    /// Supplementary Private Use Area-A, cut into blocks of one face each.
    private static let base: UInt32 = 0xF0000
    private static let block: UInt32 = 0x0590
    private static let maxFaces: UInt32 = 46

    /// Nil when no span changes the face, so nothing needs swapping.
    init?(text: String, original: String?, spans: [InlineRunFlow.Span]?) {
        guard let original, let spans, !spans.isEmpty else { return nil }
        // The page's own private-use letters could not be told from ours.
        guard !text.unicodeScalars.contains(where: { Self.faceIndex($0) != nil }) else { return nil }
        let changing = spans.filter { Self.changesFace($0.style) || Self.hasStrips($0.style) }
        guard !changing.isEmpty,
              let map = InlineSpanRing.alignment(original: original, transformed: text)
        else { return nil }
        var faces: [InlineSpanRing.Style] = []
        func index(of face: InlineSpanRing.Style) -> UInt32 {
            if let i = faces.firstIndex(of: face) { return UInt32(i) }
            faces.append(face)
            return UInt32(faces.count - 1)
        }
        var chars = Array(text)
        for span in changing {
            guard span.start >= 0, span.end < map.count, span.start < span.end else { continue }
            let from = map[span.start]
            let to = map[span.end]
            guard from < to else { continue }
            let face = Self.face(of: span.style)
            // A side strip is measured with the first or the last letter: that
            // keeps it on the line of the word it touches.
            let letters = (from..<to).filter { Self.marked(chars[$0], face: 0, signs: face.mono) != chars[$0] }
            for i in Self.changesFace(span.style) ? letters : [letters.first, letters.last].compactMap({ $0 }) {
                var own = face
                if i == letters.first { own.leadPx = span.style.leadPx }
                if i == letters.last { own.trailPx = span.style.trailPx }
                if own.isPlain { continue }
                let c = Self.unmark(String(chars[i]))
                chars[i] = Self.marked(Character(c), face: index(of: own), signs: face.mono)
            }
        }
        guard !faces.isEmpty, faces.count <= Int(Self.maxFaces) else { return nil }
        self.text = String(chars)
        self.faces = faces
    }

    /// The stretches of a marked string, letters restored, in order.
    func pieces(_ marked: String) -> [Piece] {
        var out: [Piece] = []
        var marks: [Int?] = []
        var run = ""
        var runFace: Int?
        func close() {
            guard !run.isEmpty else { return }
            let face = runFace.map { faces[$0] }
            // Every strip stands once, also beside equal neighbours.
            let extra = (face?.leadPx ?? 0) + (face?.trailPx ?? 0)
            let plain = face.map { Self.face(of: $0) }
            out.append(Piece(text: run, face: plain?.isPlain == true ? nil : plain, extra: extra * CGFloat(run.count)))
            marks.append(runFace)
            run = ""
        }
        for c in marked {
            let index = c.unicodeScalars.first.flatMap(Self.faceIndex)
            if index != runFace { close(); runFace = index }
            run += Self.unmark(String(c))
        }
        close()
        for i in out.indices.dropFirst().dropLast() where marks[i] == nil {
            out[i].face = between(marks[i - 1], marks[i + 1])
        }
        return out
    }

    /// The face of what stands between two marks: a space inside a monospaced
    /// box is as wide as its letters. Nil outside of one box.
    private func between(_ left: Int?, _ right: Int?) -> InlineSpanRing.Style? {
        guard let left, let right, faces[left].trailPx <= 0, faces[right].leadPx <= 0 else { return nil }
        let face = Self.face(of: faces[left])
        return face.mono && face == Self.face(of: faces[right]) ? face : nil
    }

    /// The readable text of a marked one.
    static func unmark(_ marked: String) -> String {
        var out = String.UnicodeScalarView()
        for scalar in marked.unicodeScalars {
            guard let index = faceIndex(scalar) else { out.append(scalar); continue }
            let code = scalar.value - base - UInt32(index) * block
            out.append(Unicode.Scalar(code) ?? scalar)
        }
        return String(out)
    }

    private static func marked(_ c: Character, face: UInt32, signs: Bool) -> Character {
        // One scalar only: a letter with a combining mark keeps its own shape.
        guard c.unicodeScalars.count == 1, let scalar = c.unicodeScalars.first,
              scalar.value < block, c.isLetter || c.isNumber || (signs && Self.signs.contains(c)),
              let swapped = Unicode.Scalar(base + face * block + scalar.value) else { return c }
        return Character(swapped)
    }

    /// ASCII signs without the hyphen, where a line breaks, and the two stops, which may hang.
    private static let signs = Set<Character>("!\"#$%&'()*+/:;<=>?@[\\]^_`{|}~")

    private static func faceIndex(_ scalar: Unicode.Scalar) -> Int? {
        guard scalar.value >= base, scalar.value < base + block * maxFaces else { return nil }
        return Int((scalar.value - base) / block)
    }

    private static func changesFace(_ s: InlineSpanRing.Style) -> Bool {
        s.fontWeight != nil || s.fontSizePx != nil || s.fontSizeEm != nil || s.italic || s.mono
    }

    private static func hasStrips(_ s: InlineSpanRing.Style) -> Bool { s.leadPx > 0 || s.trailPx > 0 }

    /// The attributes that change an advance; ink and lines do not.
    private static func face(of s: InlineSpanRing.Style) -> InlineSpanRing.Style {
        var out = InlineSpanRing.Style()
        out.fontSizePx = s.fontSizePx
        out.fontSizeEm = s.fontSizeEm
        out.fontWeight = s.fontWeight
        out.italic = s.italic
        out.mono = s.mono
        return out
    }
}
