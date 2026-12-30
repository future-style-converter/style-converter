//
//  DecorationRangeOverlay.swift
//  StyleEngine/typography/decoration — wave 57, lane L3.
//
//  Draws the lines DecorationRanges placed. SwiftUI's Text does not say where
//  its glyphs are, so the edges come from measuring the pieces of each line
//  with the faces they are drawn in (the Compose runtime asks its layout
//  result instead: DecorationRangePaint.kt).
//

import SwiftUI

/// The advances of the drawn string, piece by piece: a folded member can have
/// its own size, weight or slant.
struct DecorationRunMeasurer {
    /// Character ranges with their own face; the rest uses `base`.
    let pieces: [(range: Range<Int>, measure: (String) -> CGFloat)]
    let base: (String) -> CGFloat
    /// The strips beside members with side space (MemberSideSpace): `lead` in
    /// front of the letters at an offset, `trail` behind the letters before it.
    let strips: [(at: Int, lead: CGFloat, trail: CGFloat)]
    /// Room in front of a whole line, by the offset of its first letter (FirstLineIndent): part of no letter's cell.
    let lineLeads: [Int: CGFloat]
    private let chars: [Character]

    init(drawn: String, pieces: [(range: Range<Int>, measure: (String) -> CGFloat)],
         strips: [(at: Int, lead: CGFloat, trail: CGFloat)] = [], lineLeads: [Int: CGFloat] = [:],
         base: @escaping (String) -> CGFloat) {
        self.chars = Array(drawn)
        self.pieces = pieces
        self.strips = strips
        self.lineLeads = lineLeads
        self.base = base
    }

    /// The strips of `spans`, their offsets mapped into the drawn string.
    static func strips(of spans: [InlineRunFlow.Span], mapOffset: (Int) -> Int) -> [(at: Int, lead: CGFloat, trail: CGFloat)] {
        var out: [(at: Int, lead: CGFloat, trail: CGFloat)] = []
        for span in spans {
            // Wave 60: a box on the line is room without letters.
            if let atom = span.style.atom { out.append((mapOffset(span.start), atom.width, 0)) }
            if span.style.leadPx > 0 { out.append((mapOffset(span.start), span.style.leadPx, 0)) }
            if span.style.trailPx > 0 { out.append((mapOffset(span.end), 0, span.style.trailPx)) }
        }
        return out
    }

    /// Left edge of the letter at `at`, from the left edge of its line.
    func x(_ lineStart: Int, _ at: Int) -> CGFloat {
        var total = width(lineStart, at) + (lineLeads[lineStart] ?? 0)
        for s in strips {
            if s.at >= lineStart, s.at <= at { total += s.lead }
            if s.at > lineStart, s.at <= at { total += s.trail }
        }
        return total
    }

    /// Where the cell of the letter at `at` begins, the room in front of it included.
    func cellStart(_ lineStart: Int, _ at: Int) -> CGFloat {
        x(lineStart, at) - strips.filter { $0.at == at && $0.at >= lineStart }.reduce(0) { $0 + $1.lead }
    }

    /// From the left edge of the letter at `from` to the right edge of the one before `to`.
    func advance(_ from: Int, _ to: Int) -> CGFloat {
        var total = width(from, to)
        for s in strips where s.at > from && s.at < to { total += s.lead + s.trail }
        return total
    }

    /// The whole line, the strips at its ends included.
    func lineWidth(_ start: Int, _ end: Int) -> CGFloat {
        var total = width(start, end) + (lineLeads[start] ?? 0)
        for s in strips {
            if s.at >= start, s.at < end { total += s.lead }
            if s.at > start, s.at <= end { total += s.trail }
        }
        return total
    }

    /// The characters of from..<to.
    func text(_ from: Int, _ to: Int) -> [Character] { Array(chars[from..<to]) }

    /// Characters in the drawn string.
    var count: Int { chars.count }

    /// The advance of from..<to, every part measured with its own face.
    func width(_ from: Int, _ to: Int) -> CGFloat {
        var total: CGFloat = 0
        var at = from
        while at < to {
            // The piece this offset is in, or the plain run up to the next one.
            let piece = pieces.first { $0.range.contains(at) }
            let next = pieces.map(\.range.lowerBound).filter { $0 > at }.min() ?? to
            let end = min(to, piece?.range.upperBound ?? next)
            let letters = String(chars[at..<end].filter { $0 != LineAtom.mark }), measure = piece?.measure ?? base
            // The size of a right-to-left text leaves its last spaces out; a full stop behind them keeps them in.
            let hangs = letters.last == " " && MemberBidi.hasRightToLeft(letters)
            total += hangs ? measure(letters + ".") - measure(".") : measure(letters)
            at = end
        }
        return total
    }
}

struct DecorationRangeOverlay: View {
    let requests: [DecorationColorOps.DecorationLine]
    let lines: [DecorationRanges.VisualLine]
    let paragraph: DecorationRanges.Paragraph
    let measurer: DecorationRunMeasurer
    /// The words an underline leaves free.
    let lowered: [DecorationInkSkip.Word]
    /// The face of the letter at an offset, for the gaps around descenders; nil
    /// where the line has none.
    let inkFont: (Int) -> UIFont?
    /// Offsets of the run's text → offsets of the drawn string.
    let mapOffset: (Int) -> Int
    /// Top of each line box in the text's own space.
    let lineTop: (Int) -> CGFloat
    /// Where `text-align` puts a line that is shorter than the box.
    let alignment: Alignment
    /// The text's own colour: `currentColor` of a box without a colour.
    let textColor: Color
    /// The paragraph's `text-decoration-color`, for its own line.
    let paragraphColor: Color
    /// SwiftUI mirrors the frames of a right-to-left box, not a Canvas.
    @Environment(\.layoutDirection) private var direction

    /// The width of a whole line, spaces at its ends included.
    private func lineWidth(_ i: Int) -> CGFloat {
        let end = i + 1 < lines.count ? lines[i + 1].start - 1 : measurer.count
        return measurer.lineWidth(lines[i].start, end)
    }

    /// Left and right edge of from..<to, from the left edge of its line.
    private func spanX(_ line: Int, _ from: Int, _ to: Int) -> (left: CGFloat, right: CGFloat) {
        let before = measurer.x(lines[line].start, from)
        let own = measurer.advance(from, to)
        guard direction == .rightToLeft else { return (before, before + own) }
        // The text starts at the right edge.
        let stop = line + 1 < lines.count ? lines[line + 1].start - 1 : measurer.count
        let band = from < to ? BidiCells.band(from, to, start: lines[line].start, stop: stop, measurer) : (near: before, far: before + own)
        return (lineWidth(line) - band.far, lineWidth(line) - band.near)
    }

    private func color(_ request: DecorationColorOps.DecorationLine) -> Color {
        guard let c = request.color else { return request.extent == nil ? paragraphColor : textColor }
        return Color(.sRGB, red: Double(c.r), green: Double(c.g), blue: Double(c.b), opacity: Double(c.a))
    }

    var body: some View {
        ZStack(alignment: .topLeading) {
            ForEach(Array(requests.enumerated()), id: \.offset) { _, request in
                let bands = DecorationRanges.bands(request: request, lines: lines, paragraph: paragraph,
                                                   rtl: direction == .rightToLeft, lowered: lowered,
                                                   mapOffset: mapOffset, spanX: spanX)
                ForEach(Array(bands.enumerated()), id: \.offset) { _, band in
                    row(band, color: color(request))
                }
            }
        }
    }

    private func gaps(_ band: DecorationRanges.Band) -> [DecorationInkGaps.Edges] {
        guard band.kind == .underline else { return [] }
        let start = lines[band.line].start
        return DecorationInkGaps.gaps(
            line: measurer.text(start, lines[band.line].to), span: (band.left, band.left + band.width),
            top: band.top - paragraph.ascentPx.rounded(), thickness: band.thickness, style: band.style,
            font: { inkFont(start + $0) }, width: { $0 == 0 ? measurer.x(start, start + $1) : measurer.advance(start + $0, start + $1) })
    }

    private func row(_ band: DecorationRanges.Band, color: Color) -> some View {
        DecorationLineCanvas(left: band.left, width: band.width, gaps: gaps(band), top: lineTop(band.line) + band.top,
                             thickness: band.thickness, style: band.style, kind: band.kind, color: color,
                             textWidth: lineWidth(band.line), alignment: alignment)
    }
}
