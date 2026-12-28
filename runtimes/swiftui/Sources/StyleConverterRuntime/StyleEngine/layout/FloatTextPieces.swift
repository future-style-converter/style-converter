//
//  FloatTextPieces.swift
//  StyleEngine/layout — wave 60 (floats, step S3).
//
//  Cuts a paragraph into pieces of equally long lines (CSS 2.1 §9.5: "the current
//  and subsequent line boxes … are shortened"). Every piece is drawn as an ordinary
//  text of its own, so the letters, links and boxes in it need no new code.
//
//  The caller breaks the lines: the measured face, the marks of boxes and the
//  heights of its lines belong to the text, not to the floats.
//
//  Twin: layout/FloatTextPieces.kt on Compose, same names.
//

import Foundation

enum FloatTextPieces {

    /// One broken line. Offsets into the whole text; `end` is before the spaces at the line's
    /// end, `next` is where the next line starts.
    struct Line: Equatable {
        var start: Int, end: Int, next: Int
        /// Width of its letters: wider than the room means a word that does not fit.
        var width: Double
        /// Nil: the paragraph's line height.
        var height: Double?
    }

    struct Piece: Equatable {
        var start: Int, end: Int
        /// The room of its lines, from the paragraph's content corner.
        var x: Double, y: Double, width: Double
        var lines: [Line]
        var height: Double
    }

    struct Cut: Equatable {
        var pieces: [Piece]
        /// The paragraph with the gaps a long word leaves beside a float.
        var height: Double
    }

    /// - Parameter lines: the lines from an offset on at a width, all of them or only the first
    ///   ones; empty when nothing is left.
    static func cut(lineHeight: Double, band: FloatBand, lines: (Int, Double) -> [Line]) -> Cut {
        let unit = FloatBand.units(lineHeight)
        var pieces: [Piece] = []
        var y = 0.0, at = 0
        var broken: (room: FloatBand.Room, rest: ArraySlice<Line>)?      // still valid for this room

        while true {
            var room = band.lineRoom(y, unit)
            if broken?.room != room || broken?.rest.isEmpty != false { broken = (room, lines(at, room.width)[...]) }
            guard var line = broken?.rest.first else { break }
            var height = line.height.map(FloatBand.units) ?? unit
            // A line made higher by a box in it can reach a float the plain line did not.
            if height > unit, band.lineRoom(y, height) != room {
                room = band.lineRoom(y, height)
                broken = (room, lines(at, room.width)[...])
                guard let again = broken?.rest.first else { break }
                line = again
                height = line.height.map(FloatBand.units) ?? unit
            }
            // §9.5: a shortened line too small for its first word moves down until it fits or no float is left.
            if line.width > room.width + 0.01, let next = band.nextRoom(y, height), next > y {
                y = next
                broken = nil
                continue
            }
            if let last = pieces.last, last.x == room.left, last.width == room.width, abs(last.y + last.height - y) < 1e-6 {
                pieces[pieces.count - 1].lines.append(line)
                pieces[pieces.count - 1].end = line.end
                pieces[pieces.count - 1].height += height
            } else {
                pieces.append(Piece(start: line.start, end: line.end, x: room.left, y: y, width: room.width,
                                    lines: [line], height: height))
            }
            y += height
            at = line.next
            broken?.rest.removeFirst()
            if broken?.rest.isEmpty == true { broken = nil }
        }
        return Cut(pieces: pieces, height: y)
    }
}
