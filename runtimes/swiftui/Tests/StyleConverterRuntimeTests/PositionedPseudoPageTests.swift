import XCTest
@testable import StyleConverterRuntime

/// Wave 57 L15, U7 and U8 together — a generated box with a position (U8) and
/// nothing positioned around it belongs to the page (U7). In a file of its own
/// because it needs both units: whoever takes one of them back takes this file
/// back first, and neither unit's own test class turns red.
final class PositionedPseudoPageTests: XCTestCase {

    /// The second box of anchor-function-chain-pseudo-elements, on a host whose
    /// ancestors are all static.
    func testABoxWithNothingAroundItGoesToThePage() throws {
        let chain = ##""position":"absolute","left":"60px","top":"0px","anchor-name":"--box","width":"50px","height":"50px","content":"\"\"","background-color":"#99cf99""##
        let json = #"{"id":"root","name":"root","properties":[],"children":[{"id":"host","name":"host","properties":[],"pseudos":{"before":{"properties":{\#(chain)}}}}]}"#
        let root = try JSONDecoder().decode(IRComponent.self, from: Data(json.utf8))
        XCTAssertEqual(FixedHoist.split(roots: [root]).hoisted.map(\.id), ["host::before"])
    }
}
