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
//  Letters, digits and the ASCII signs are swapped (wave 60: the comma that ends a
//  line of code is as wide as its letters), but not the hyphen and the space: every
//  character the fold breaks at stays itself.
//

import Foundation

struct FaceMarks {
    /// The text to fold; as many characters as the text it was made from.
    let text: String
    private let faces: [InlineSpanRing.Style]
    /// The span of each face, when that span has a space (wave 60).
    private let owners: [Owner?]

    /// Wave 61: `opens` and `closes` say that a space of the span stands before its first letter, or behind its last one.
    private struct Owner: Equatable {
        let span: Int
        var opens = false
        var closes = false
    }

    /// One stretch of a marked string with one face; nil = the paragraph's.
    /// `extra`: the strips that stand beside its letters (wave 59).
    struct Piece: Equatable {
        var text: String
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
        // With the spans told apart first; a text with too many of them only by their faces.
        for owned in [true, false] {
            guard let made = Self.swapped(text, map, changing, owned: owned) else { continue }
            (self.text, self.faces, self.owners) = made
            return
        }
        return nil
    }

    /// The text with its letters swapped. `owned`: a span of several words is a face of its own, so that
    /// the spaces between two of its letters are known to be its own, too.
    private static func swapped(_ text: String, _ map: [Int], _ changing: [InlineRunFlow.Span],
                                owned: Bool) -> (String, [InlineSpanRing.Style], [Owner?])? {
        var faces: [InlineSpanRing.Style] = []
        var owners: [Owner?] = []
        func index(of face: InlineSpanRing.Style, _ owner: Owner?) -> UInt32 {
            if let i = faces.indices.first(where: { faces[$0] == face && owners[$0] == owner }) { return UInt32(i) }
            faces.append(face)
            owners.append(owner)
            return UInt32(faces.count - 1)
        }
        var chars = Array(text)
        for (number, span) in changing.enumerated() {
            guard span.start >= 0, span.end < map.count, span.start < span.end else { continue }
            let from = map[span.start]
            let to = map[span.end]
            guard from < to else { continue }
            let face = Self.face(of: span.style)
            // Wave 60: a box on the line is as wide as it was measured, and has no letters.
            if let atom = span.style.atom {
                var own = InlineSpanRing.Style()
                own.leadPx = atom.width
                if let swapped = Unicode.Scalar(Self.base + index(of: own, nil) * Self.block + LineAtom.faceCode) {
                    chars[from] = Character(swapped)
                }
                continue
            }
            // A side strip is measured with the first or the last letter: that
            // keeps it on the line of the word it touches.
            let letters = (from..<to).filter { Self.marked(chars[$0], face: 0, signs: true) != chars[$0] }
            let changes = Self.changesFace(span.style)
            let owner = owned && changes && chars[from..<to].contains(where: \.isWhitespace) ? Owner(span: number) : nil
            for i in changes ? letters : [letters.first, letters.last].compactMap({ $0 }) {
                var own = face
                if i == letters.first { own.leadPx = span.style.leadPx }
                if i == letters.last { own.trailPx = span.style.trailPx }
                if own.isPlain { continue }
                let c = Self.unmark(String(chars[i]))
                var place = owner
                if i == letters.first { place?.opens = i > from && chars[from..<i].allSatisfy(\.isWhitespace) }
                if i == letters.last { place?.closes = i + 1 < to && chars[(i + 1)..<to].allSatisfy(\.isWhitespace) }
                let face = index(of: own, place)
                guard face < Self.maxFaces else { return nil }
                chars[i] = Self.marked(Character(c), face: face, signs: true)
            }
        }
        guard !faces.isEmpty, faces.count <= Int(Self.maxFaces) else { return nil }
        return (String(chars), faces, owners)
    }

    /// The stretches of a marked string, letters restored, in order.
    func pieces(_ marked: String) -> [Piece] {
        // Runs of one mark first; nil = no mark.
        var runs: [(mark: Int?, text: String)] = []
        for c in marked {
            let mark = c.unicodeScalars.first.flatMap(Self.faceIndex)
            if runs.isEmpty || runs[runs.count - 1].mark != mark { runs.append((mark, "")) }
            runs[runs.count - 1].text += Self.unmark(String(c))
        }
        var out: [Piece] = []
        for (i, run) in runs.enumerated() {
            guard let mark = run.mark else {
                out += unswapped(run.text, i > 0 ? runs[i - 1].mark : nil, i + 1 < runs.count ? runs[i + 1].mark : nil)
                continue
            }
            // Every strip stands once, also beside equal neighbours.
            let extra = (faces[mark].leadPx + faces[mark].trailPx) * CGFloat(run.text.count)
            let plain = Self.face(of: faces[mark])
            let letters = run.text.filter { $0 != LineAtom.mark }
            // Wave 61: an end of a span has a mark of its own; its word is still measured whole.
            if i > 0, let before = runs[i - 1].mark, owners[mark] != nil, owners[before]?.span == owners[mark]?.span,
               let last = out.indices.last, out[last].face == plain {
                out[last].text += letters
                out[last].extra += extra
            } else {
                out.append(Piece(text: letters, face: plain.isPlain ? nil : plain, extra: extra))
            }
        }
        return out
    }

    /// What stands between two marks and has none itself: signs of the line, and spaces, which can belong to a span.
    private func unswapped(_ text: String, _ left: Int?, _ right: Int?) -> [Piece] {
        if let face = between(left, right) { return [Piece(text: text, face: face)] }
        var text = text
        var before: [Piece] = [], after: [Piece] = []
        // Wave 61: "…</b> and <big>": the spaces inside the tags are as wide as their words.
        if let left, owners[left]?.closes == true, text.first?.isWhitespace == true {
            before = [Piece(text: String(text.removeFirst()), face: Self.face(of: faces[left]))]
        }
        if let right, owners[right]?.opens == true, text.last?.isWhitespace == true {
            after = [Piece(text: String(text.removeLast()), face: Self.face(of: faces[right]))]
        }
        return before + (text.isEmpty ? [] : [Piece(text: text, face: nil)]) + after
    }

    /// The face of what stands between two marks: a space inside a monospaced
    /// box is as wide as its letters, and inside one span it has the span's size
    /// and weight (wave 60: bold 30px words were measured with 16px spaces).
    /// Nil outside of one box.
    private func between(_ left: Int?, _ right: Int?) -> InlineSpanRing.Style? {
        guard let left, let right else { return nil }
        if let owner = owners[left], owner.span == owners[right]?.span { return Self.face(of: faces[left]) }
        guard faces[left].trailPx <= 0, faces[right].leadPx <= 0 else { return nil }
        let face = Self.face(of: faces[left])
        return face.mono && face == Self.face(of: faces[right]) ? face : nil
    }

    /// The readable text of a marked one.
    static func unmark(_ marked: String) -> String {
        var out = String.UnicodeScalarView()
        for scalar in marked.unicodeScalars {
            guard let index = faceIndex(scalar) else { out.append(scalar); continue }
            let code = scalar.value - base - UInt32(index) * block
            if code == LineAtom.faceCode { out.append(contentsOf: String(LineAtom.mark).unicodeScalars); continue }
            out.append(Unicode.Scalar(code) ?? scalar)
        }
        return String(out)
    }

    /// The dictionary's points of a marked word, as UTF-16 offsets into the marked word: a
    /// marked letter takes two units, the letter it stands for one.
    static func breakOffsets(in word: String, locale: CFLocale) -> [Int] {
        let plain = unmark(word)
        let points = AutoHyphenation.breakOffsets(in: plain, locale: locale)
        guard plain != word, !points.isEmpty else { return points }
        let wanted = Set(points)
        var out: [Int] = [], at = 0, own = 0
        for letter in word {
            if wanted.contains(at) { out.append(own) }
            at += unmark(String(letter)).utf16.count
            own += letter.utf16.count
        }
        return out
    }

    private static func marked(_ c: Character, face: UInt32, signs: Bool) -> Character {
        // One scalar only: a letter with a combining mark keeps its own shape.
        guard c.unicodeScalars.count == 1, let scalar = c.unicodeScalars.first,
              scalar.value < block, c.isLetter || c.isNumber || (signs && Self.signs.contains(c)),
              let swapped = Unicode.Scalar(base + face * block + scalar.value) else { return c }
        return Character(swapped)
    }

    /// ASCII signs without the hyphen, where a line breaks.
    private static let signs = Set<Character>("!\"#$%&'()*+,./:;<=>?@[\\]^_`{|}~")

    /// The code of a swapped letter inside its block, nil for every other one.
    static func code(_ scalar: Unicode.Scalar) -> UInt32? {
        faceIndex(scalar).map { scalar.value - base - UInt32($0) * block }
    }

    /// The letter behind a mark, or the letter itself; a box keeps its mark.
    static func plain(_ scalar: Unicode.Scalar) -> Unicode.Scalar {
        code(scalar).flatMap { $0 == LineAtom.faceCode ? nil : Unicode.Scalar($0) } ?? scalar
    }

    private static func faceIndex(_ scalar: Unicode.Scalar) -> Int? {
        guard scalar.value >= base, scalar.value < base + block * maxFaces else { return nil }
        return Int((scalar.value - base) / block)
    }

    private static func changesFace(_ s: InlineSpanRing.Style) -> Bool {
        s.fontWeight != nil || s.fontSizePx != nil || s.fontSizeEm != nil || s.italic || s.mono
            || s.own.changesWidth
    }

    private static func hasStrips(_ s: InlineSpanRing.Style) -> Bool { s.leadPx > 0 || s.trailPx > 0 || s.atom != nil }

    /// The attributes that change an advance; ink and lines do not.
    private static func face(of s: InlineSpanRing.Style) -> InlineSpanRing.Style {
        var out = InlineSpanRing.Style()
        out.fontSizePx = s.fontSizePx
        out.fontSizeEm = s.fontSizeEm
        out.fontWeight = s.fontWeight
        out.italic = s.italic
        out.mono = s.mono
        out.own = s.own
        out.own.line = nil
        return out
    }
}
