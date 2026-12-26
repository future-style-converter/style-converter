// Wave 58 L19: the Max* sizing serializer's spelling of fit-content.
import XCTest
@testable import StyleConverterRuntime

final class Wave58FitContentShapeTests: XCTestCase {
    func testMaxSizeFitContentShapeIsRead() {
        // css-position/position-absolute-fit-content
        let wire = IRValue.object(["type": .string("fit-content"), "maxSize": .null])
        guard case .intrinsic(let kind) = extractLength(wire),
              case .fitContent(let bound) = kind else { return XCTFail("not fit-content") }
        XCTAssertNil(bound)
    }
}
