//
//  CorpusRun.swift
//  StyleConverterRuntimeTests — wave 56.
//
//  The gate run the local-only corpus tests read: the SwiftUI reader of
//  tools/titan/corpus-run-of-record.txt.
//
//  WHY THIS EXISTS: two census tests in this suite walk every per-test IR
//  document of a gate run under tools/titan/runs/<id>/ (gitignored). Each
//  named a run id of its own (wave52-ship, wave53-final) and skipped when
//  that run was absent — right on CI, where no run exists. On 2026-11-17 a
//  disk cleanup pruned the runs to "current + previous gate": both went
//  quiet, and a third file (IRDecodeSeamTests, no skip guard) failed, with
//  nothing to say why until the next full sweep counted skips
//  (tools/titan/results/wave56-gate/_note.md). The run id is now ONE tracked
//  fact; tools/titan/corpus-run.test.mjs fails when a test names a run of
//  its own, and when the named run is missing from a machine that carries
//  other runs.
//
//  Twins: tools/titan/corpus-run.mjs (tooling), CorpusRun.kt (Compose).
//

import Foundation
import XCTest

enum CorpusRun {

    /// The repo root. Compile-time path hop, the idiom ConformanceTests uses:
    /// this file sits at …/runtimes/swiftui/Tests/StyleConverterRuntimeTests/,
    /// so five hops up is the root.
    static let repoRoot: URL = URL(fileURLWithPath: #filePath)
        .deletingLastPathComponent()   // StyleConverterRuntimeTests/
        .deletingLastPathComponent()   // Tests/
        .deletingLastPathComponent()   // swiftui/
        .deletingLastPathComponent()   // runtimes/
        .deletingLastPathComponent()   // repo root

    /// What is wrong with a pointer; thrown so the asking test fails.
    struct PointerError: Error, CustomStringConvertible { let description: String }

    /// The run id in pointer text: the first line that is neither blank nor a
    /// `#` comment. Throws when there is none or it is not `wave<N>-<suffix>`
    /// (the rule of corpus-run.mjs `parseCorpusRunPointer`): a typo would
    /// otherwise name a missing directory, and every census would skip.
    static func parse(_ text: String) throws -> String {
        // Trim each line; take the first that carries text and is not a comment.
        guard let line = text.split(whereSeparator: \.isNewline)
            .map({ $0.trimmingCharacters(in: .whitespaces) })
            .first(where: { !$0.isEmpty && !$0.hasPrefix("#") })
        else { throw PointerError(description: "corpus-run-of-record.txt names no run id") }
        // Anchored at both ends: the whole line must have the shape.
        guard line.range(of: #"^wave\d+-[a-z0-9][a-z0-9-]*$"#, options: .regularExpression) != nil else {
            throw PointerError(description: "corpus-run-of-record.txt: \"\(line)\" is not a run id (wave<N>-<suffix>)")
        }
        return line
    }

    /// The tracked pointer, read and checked. An unreadable file throws too.
    static func pointedRun() throws -> String {
        try parse(String(contentsOf: repoRoot.appendingPathComponent("tools/titan/corpus-run-of-record.txt"), encoding: .utf8))
    }

    /// The run of record; nil when the pointer is bad (`skipUnlessPresent` reports why).
    static let id: String? = try? pointedRun()

    /// The one gate a corpus test calls: THROWS (the test fails) on a bad
    /// pointer, SKIPS only when the named run is not on this machine.
    static func skipUnlessPresent() throws {
        // The pointer first, so a typo can never read as an absent run.
        _ = try pointedRun()
        try XCTSkipUnless(sections != nil, absentReason)
    }

    /// tools/titan/runs/<id>/sections, or nil when the run is not on this
    /// machine — the one condition a corpus test may skip on.
    static let sections: URL? = {
        guard let id else { return nil }
        let url = repoRoot.appendingPathComponent("tools/titan/runs/\(id)/sections", isDirectory: true)
        // Present means a directory, not a stray file of that name.
        var isDirectory: ObjCBool = false
        let exists = FileManager.default.fileExists(atPath: url.path, isDirectory: &isDirectory)
        return exists && isDirectory.boolValue ? url : nil
    }()

    /// The skip reason every corpus test prints, naming the run it wanted.
    static var absentReason: String { "corpus run of record (\(id ?? "unreadable pointer")) not present" }

    /// Every per-test IR document of the run, unsorted (each census sorts by
    /// its own base file's order). Empty when the run is absent.
    static func documents() -> [URL] {
        guard let sections else { return [] }
        let fm = FileManager.default
        // One per-test-ir directory per section; only the .json documents.
        let sectionDirs = (try? fm.contentsOfDirectory(at: sections, includingPropertiesForKeys: nil)) ?? []
        return sectionDirs.flatMap { sec -> [URL] in
            let dir = sec.appendingPathComponent("per-test-ir")
            return ((try? fm.contentsOfDirectory(at: dir, includingPropertiesForKeys: nil)) ?? [])
                .filter { $0.pathExtension == "json" }
        }
    }

    /// A census line without its id SERIALS. A wire id is `<path>-<serial>`
    /// (`…__1__0-253`): the path names the component in its tree; the serial
    /// is a per-section counter, so a bake that adds a component to one
    /// document shifts it for every later document of that section. It is
    /// never a decision. Stripped where an id ends — before `,` or `]` (a
    /// Kotlin list) or `"` (a Swift array) — so a document NAME's own
    /// `-003.json` is left alone.
    static func withoutIdSerials(_ line: String) -> String {
        line.replacingOccurrences(of: #"-\d+(?=[,\]"])"#, with: "", options: .regularExpression)
    }
}
