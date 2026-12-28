//
//  WrittenRubyTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class WrittenRubyTests: XCTestCase {

    @MainActor
    func testRuby() throws {
        try assertPlace(WrittenRubyExcerpts.rubyText061, nil, (3, 5, 151, 27))  // ruby-overhang: none
        try assertPlace(WrittenRubyExcerpts.rubyText062, nil, (1, 17, 46, 51))  // ruby-position: under
    }
}
