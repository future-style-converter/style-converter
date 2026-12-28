//
//  ObjectViewBoxTests.swift
//  Wave 60, round 8. The rectangle of a picture that stands for the whole.
//

import XCTest
@testable import StyleConverterRuntime

final class ObjectViewBoxTests: XCTestCase {

    private let view = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-15-with__0__3__0-1627","name":"gallery-15-with__0__3__0","properties":[{"type":"Display","data":"BLOCK"},{"type":"Width","data":{"type":"length","px":150}},{"type":"Height","data":{"type":"length","px":84}},{"type":"ObjectViewBox","data":{"type":"inset","top":{"original":{"v":25,"u":"PERCENT"}},"right":{"original":{"v":25,"u":"PERCENT"}},"bottom":{"original":{"v":25,"u":"PERCENT"}},"left":{"original":{"v":25,"u":"PERCENT"}}}}],"meta":{"sourceTag":"img","attrs":{"src":"css/ordinary-pages/support/landscape.png"}}}]}
"""##

    /// `object-view-box: inset(25%)` takes the middle half of a picture (css-images-5 §3.1).
    func testViewBoxTakesTheMiddleOfAPicture() throws {
        let box = try PageExcerpts.root(view)
        XCTAssertEqual(ObjectViewBox.of(box.properties, size: CGSize(width: 640, height: 360)),
                       CGRect(x: 160, y: 90, width: 320, height: 180))
    }
}
