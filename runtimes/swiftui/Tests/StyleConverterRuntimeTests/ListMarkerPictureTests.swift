//
//  ListMarkerPictureTests.swift
//  Wave 60, round 8. The picture of `list-style-image` and the line it stands on.
//

import XCTest
@testable import StyleConverterRuntime

final class ListMarkerPictureTests: XCTestCase {

    /// a list whose items are 36 px high, with a picture as the marker (its url left out)
    private let list = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-29-with__0__12__0-2975","name":"gallery-29-with__0__12__0","properties":[{"type":"Width","data":{"type":"length","px":90}},{"type":"PaddingLeft","data":{"px":60}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]}],"meta":{"sourceTag":"ul"}},
{"id":"gallery-29-with__0__12__0__0-2976","name":"gallery-29-with__0__12__0__0","properties":[{"type":"LineHeight","data":{"original":{"type":"length","px":36}}},{"type":"Height","data":{"type":"length","px":36}}],"slot":{"parent":"gallery-29-with__0__12__0-2975"},"text":"Apples","meta":{"sourceTag":"li"}}]}
"""##

    /// Chrome puts "Apples" 26 px lower under a picture of 48 px: 36 px line, baseline at 22.
    func testPictureMarkerPushesTheLineByItsOwnHeight() throws {
        let box = try PageExcerpts.root(list)
        let item = try XCTUnwrap(box.children?.first)
        let read = InheritedText.merge(own: item.properties, inherited: InheritedText.inheritable(from: box.properties))
        XCTAssertEqual(ListMarkerPicture.drop(height: 48, baseline: ListMarkerPicture.baseline(read)), 26, accuracy: 0.5)
    }
}
