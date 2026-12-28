//
//  MarkerLettersTests.swift
//  Wave 60, round 8. The number of an item is written in the letters of the item.
//

import XCTest
@testable import StyleConverterRuntime

final class MarkerLettersTests: XCTestCase {

    /// a list with a large and a small item
    private let numbers = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__p8-marks__1-002","name":"wpt__ordinary-pages__p8-marks__1","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":12}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingLeft","data":{"px":40}},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"LineHeight","data":{"original":{"type":"length","px":24}}}],"meta":{"sourceTag":"ol","role":"ws-after","lang":"en"}},
{"id":"p8-marks__0__0-003","name":"p8-marks__0__0","properties":[],"slot":{"parent":"wpt__ordinary-pages__p8-marks__1-002"},"text":"plain one","meta":{"sourceTag":"li","markerText":"1.","lang":"en"}},
{"id":"p8-marks__0__1-004","name":"p8-marks__0__1","properties":[{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"LineHeight","data":{"original":{"type":"length","px":32}}}],"slot":{"parent":"wpt__ordinary-pages__p8-marks__1-002"},"text":"large one","meta":{"sourceTag":"li","markerText":"2.","lang":"en"}},
{"id":"p8-marks__0__2-005","name":"p8-marks__0__2","properties":[{"type":"FontSize","data":{"px":12,"original":{"type":"length","px":12}}}],"slot":{"parent":"wpt__ordinary-pages__p8-marks__1-002"},"text":"small one","meta":{"sourceTag":"li","markerText":"3.","lang":"en"}}]}
"""##

    /// "2." of a 24px item is 24px high Arial, the others keep the 16px of the list; the room behind it is its space.
    func testNumberHasTheSizeAndTheFaceOfItsItem() throws {
        let list = try PageExcerpts.root(numbers)
        let items = try XCTUnwrap(list.children)
        let handed = InheritedText.inheritable(from: list.properties)
        let read = items.map { MarkerLetters.of($0, inherited: handed, listSize: 16, enabled: true) }
        XCTAssertEqual(read.map(\.size), [16, 24, 12])
        XCTAssertEqual(Set(read.map(\.face)).count, 1)
        XCTAssertTrue(read[0].face?.hasPrefix("Arial") == true)
        XCTAssertEqual(read[1].gap(4, .decimal), 6.67, accuracy: 0.1)
        XCTAssertEqual(read[1].gap(4, .disc), 4)
    }
}
