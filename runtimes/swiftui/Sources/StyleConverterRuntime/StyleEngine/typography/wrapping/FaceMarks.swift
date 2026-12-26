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
//  Only letters and digits are swapped: every character the fold breaks at
//  stays itself.
//

import Foundation

struct FaceMarks {
    /// The text to fold; as many characters as the text it was made from.
    let text: String
    private let faces: [InlineSpanRing.Style]

    /// One stretch of a marked string with one face; nil = the paragraph's.
    struct Piece: Equatable {
        let text: String
        let face: InlineSpanRing.Style?
    }

    /// Private Use Area of the BMP, cut into blocks of one face each.
    private static let base: UInt32 = 0xE000
    private static let block: UInt32 = 0x0590
    private static let maxFaces: UInt32 = 4

    /// Nil when no span changes the face, so nothing needs swapping.
    init?(text: String, original: String?, spans: [InlineRunFlow.Span]?) {
        guard let original, let spans, !spans.isEmpty else { return nil }
        // The page's own private-use letters could not be told from ours.
        guard !text.unicodeScalars.contains(where: { Self.faceIndex($0) != nil }) else { return nil }
        let changing = spans.filter { Self.changesFace($0.style) }
        var faces: [InlineSpanRing.Style] = []
        for span in changing where !faces.contains(Self.face(of: span.style)) {
            faces.append(Self.face(of: span.style))
        }
        guard !faces.isEmpty, faces.count <= Int(Self.maxFaces),
              let map = InlineSpanRing.alignment(original: original, transformed: text)
        else { return nil }
        var chars = Array(text)
        for span in changing {
            guard span.start >= 0, span.end < map.count, span.start < span.end,
                  let index = faces.firstIndex(of: Self.face(of: span.style)) else { continue }
            let from = map[span.start]
            let to = map[span.end]
            guard from < to else { continue }
            for i in from..<to {
                chars[i] = Self.marked(chars[i], face: UInt32(index))
            }
        }
        self.text = String(chars)
        self.faces = faces
    }

    /// The stretches of a marked string, letters restored, in order.
    func pieces(_ marked: String) -> [Piece] {
        var out: [Piece] = []
        var run = ""
        var runFace: Int?
        func close() {
            guard !run.isEmpty else { return }
            out.append(Piece(text: run, face: runFace.map { faces[$0] }))
            run = ""
        }
        for c in marked {
            let index = c.unicodeScalars.first.flatMap(Self.faceIndex)
            if index != runFace { close(); runFace = index }
            run += Self.unmark(String(c))
        }
        close()
        return out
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

    private static func marked(_ c: Character, face: UInt32) -> Character {
        // One scalar only: a letter with a combining mark keeps its own shape.
        guard c.unicodeScalars.count == 1, let scalar = c.unicodeScalars.first,
              scalar.value < block, c.isLetter || c.isNumber,
              let swapped = Unicode.Scalar(base + face * block + scalar.value) else { return c }
        return Character(swapped)
    }

    private static func faceIndex(_ scalar: Unicode.Scalar) -> Int? {
        guard scalar.value >= base, scalar.value < base + block * maxFaces else { return nil }
        return Int((scalar.value - base) / block)
    }

    private static func changesFace(_ s: InlineSpanRing.Style) -> Bool {
        s.fontWeight != nil || s.fontSizePx != nil || s.fontSizeEm != nil || s.italic
    }

    /// The attributes that change an advance; ink and lines do not.
    private static func face(of s: InlineSpanRing.Style) -> InlineSpanRing.Style {
        var out = InlineSpanRing.Style()
        out.fontSizePx = s.fontSizePx
        out.fontSizeEm = s.fontSizeEm
        out.fontWeight = s.fontWeight
        out.italic = s.italic
        return out
    }
}
