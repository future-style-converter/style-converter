//
//  PictureCache.swift
//  StyleEngine/images — wave 60: the decoded pictures, up to a limit.
//
//  Decoded pictures are large (four bytes a pixel) and a document may carry them in itself (`data:`), so an app that
//  shows one document after the other needs a limit: the picture that was not asked for the longest goes first. What
//  could not be decoded is remembered, too, or its line would be in the log at every look; those notes are few and go
//  the same way. Twin rule: SHARED-9, "Page view, after the check".
//

import Foundation

final class PictureCache<Picture> {

    /// The name of a picture. A `data:` name is the picture itself, up to megabytes: only its length and a few places of
    /// it are hashed, and comparing it with itself is free, because the document hands out the same string each time.
    struct Name: Hashable {
        let text: String

        /// Without the white space around it; a name that has none is not copied.
        init(_ text: String) {
            let isSpace = { (c: Character?) -> Bool in c?.isWhitespace ?? false }
            let needsTrim = isSpace(text.first) || isSpace(text.last)
            self.text = needsTrim ? text.trimmingCharacters(in: .whitespacesAndNewlines) : text
        }

        var isData: Bool { text.prefix(5).lowercased() == "data:" }

        func hash(into hasher: inout Hasher) {
            let bytes = text.utf8
            let count = bytes.count
            hasher.combine(count)
            guard count > 256 else { return hasher.combine(text) }
            // The head names the kind and the size, the end the last pixels; between them a byte in every 64th part.
            for at in stride(from: 0, to: count, by: max(1, count / 64)) { hasher.combine(bytes[bytes.index(bytes.startIndex, offsetBy: at)]) }
            for byte in bytes.suffix(32) { hasher.combine(byte) }
        }
    }

    private struct Entry { let picture: Picture?, bytes: Int, file: Date?; var used: Int }

    private let limit: Int
    private let mostMisses: Int
    private var entries: [Name: Entry] = [:]
    private var clock = 0
    private let lock = NSLock()
    /// What the pictures take together.
    private(set) var bytes = 0

    init(limitBytes: Int = 64 << 20, mostMisses: Int = 64) {
        limit = limitBytes
        self.mostMisses = mostMisses
    }

    var count: Int { lock.withLock { entries.count } }

    /// nil: never asked for, or forgotten since. `.some(nil)`: it could not be decoded.
    ///
    /// `file` is the date of the file `name` stands for, nil without one, and is asked for only where nothing was decoded:
    /// a file that came or changed since then is read again.
    func find(_ name: Name, file: () -> Date? = { nil }) -> Picture?? {
        lock.withLock {
            guard var hit = entries[name] else { return nil }
            if hit.picture == nil, !name.isData, hit.file != file() {
                drop(name)
                return nil
            }
            clock += 1
            hit.used = clock
            entries[name] = hit
            return .some(hit.picture)
        }
    }

    func keep(_ picture: Picture?, bytes size: Int, as name: Name, file: Date? = nil) {
        lock.withLock {
            clock += 1
            bytes += size - (entries[name]?.bytes ?? 0)
            entries[name] = Entry(picture: picture, bytes: size, file: file, used: clock)
            // The newest one stays, whatever its size: it is about to be drawn.
            while bytes > limit, let oldest = oldest(where: { $0.picture != nil }), oldest != name { drop(oldest) }
            if picture == nil, entries.values.lazy.filter({ $0.picture == nil }).count > mostMisses,
               let oldest = oldest(where: { $0.picture == nil }) { drop(oldest) }
        }
    }

    func removeAll() {
        lock.withLock {
            entries.removeAll()
            bytes = 0
        }
    }

    private func oldest(where fits: (Entry) -> Bool) -> Name? {
        entries.filter { fits($0.value) }.min { $0.value.used < $1.value.used }?.key
    }

    private func drop(_ name: Name) {
        bytes -= entries.removeValue(forKey: name)?.bytes ?? 0
    }
}

extension URL {
    /// When the file was last written; nil without a file.
    var fileDate: Date? { (try? FileManager.default.attributesOfItem(atPath: path))?[.modificationDate] as? Date }
}

#if canImport(UIKit)
import UIKit

extension UIImage {
    /// The room of the picture once it is decoded.
    var decodedBytes: Int {
        let pixels = size.width * scale * size.height * scale
        return cgImage.map { $0.bytesPerRow * $0.height } ?? Int(pixels) * 4
    }
}
#endif
