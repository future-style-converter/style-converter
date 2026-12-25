//
//  CorpusRunTests.swift
//  StyleConverterRuntimeTests — wave 56.
//
//  The SwiftUI pointer reader must refuse what corpus-run.mjs refuses, so a
//  typo never reads as "run absent" and skips the censuses.
//

import XCTest

final class CorpusRunTests: XCTestCase {
    func testAMalformedPointerThrowsAndTheTrackedOneParses() throws {
        // Comments and padding are skipped, as in the tooling reader.
        XCTAssertEqual(try CorpusRun.parse("# why\n\n  wave57-open  \n"), "wave57-open")
        // Empty, no suffix, a stray word, a path: each names no run.
        for bad in ["# only a comment\n", "wave55\n", "latest\n", "see wave57-open\n"] {
            XCTAssertThrowsError(try CorpusRun.parse(bad), bad)
        }
        // The real file parses.
        XCTAssertNoThrow(try CorpusRun.pointedRun())
    }
}
