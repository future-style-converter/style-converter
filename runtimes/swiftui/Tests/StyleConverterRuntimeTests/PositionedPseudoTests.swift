import XCTest
@testable import StyleConverterRuntime

/// Wave 57 L15 U8 — a `::before` / `::after` with a position is drawn as a real
/// box (CSS 2.1 §12.1, §9.7). Twin: PositionedPseudoTest.kt, same rows.
final class PositionedPseudoTests: XCTestCase {

    /// The second box of anchor-function-chain-pseudo-elements as the extractor writes it now.
    private let chain = ##""position":"absolute","left":"60px","top":"0px","anchor-name":"--box","width":"50px","height":"50px","content":"\"\"","background-color":"#99cf99""##

    private func claim(_ decls: String) throws -> PseudoBoxBridge.BoxClaim? {
        let bucket = try JSONDecoder().decode(IRValue.self, from: Data(#"{"properties":{\#(decls)}}"#.utf8))
        return PseudoBoxBridge.claim(bucket: bucket, role: "before", hostRole: nil)
    }

    /// A root holding one host with the bucket.
    private func root(_ decls: String, extra: String = "") throws -> IRComponent {
        let json = #"{"id":"root","name":"root","properties":[],"children":[{"id":"host","name":"host","properties":[],"pseudos":{"before":{"properties":{\#(decls)}}\#(extra)}}]}"#
        return try JSONDecoder().decode(IRComponent.self, from: Data(json.utf8))
    }

    func testTheChainBoxIsTypedBlockifiedAndPlaced() throws {
        let props = try XCTUnwrap(claim(chain)).properties
        func data(_ type: String) -> IRValue? { props.last { $0.type == type }?.data }
        XCTAssertEqual(data("Display")?.stringValue, "BLOCK")
        XCTAssertEqual(data("Position")?.stringValue, "ABSOLUTE")
        // Read back through the live extractor, as the applier will.
        let inset = LayoutExtractor.extract(from: props)?.inset
        XCTAssertEqual(inset?.left, 60)
        XCTAssertEqual(inset?.top, 0)
    }

    func testNoBoxWithoutContentUnderDisplayNoneOrWithAnUnreadablePlace() throws {
        XCTAssertNotNil(try claim(chain))
        // before-dynamic-display-none: the word FAIL must not appear.
        XCTAssertNil(try claim(chain + #","display":"none""#))
        XCTAssertNil(try claim(chain.replacingOccurrences(of: #""content":"\"\"","#, with: "")))
        XCTAssertNil(try claim(chain.replacingOccurrences(of: #""\"\"""#, with: #""none""#)))
        // An unresolved anchor, a percentage, a position-area.
        XCTAssertNil(try claim(chain.replacingOccurrences(of: "60px", with: "calc(anchor(--box right) + 10px)")))
        XCTAssertNil(try claim(chain.replacingOccurrences(of: #""left":"60px""#, with: #""left":"50%""#)))
        XCTAssertNil(try claim(chain + #","position-area":"bottom right""#))
        // The same insets on a box in flow stay refused.
        let inFlow = chain.replacingOccurrences(of: "absolute", with: "relative")
        XCTAssertNil(try claim(inFlow + #","display":"block""#))
    }

    /// Wave 59: the pink strip of anchor-fixed-pos-descendant. SEEN FAILING without the `inset` case.
    func testTheInsetShorthandIsFourSides() throws {
        let strip = ##""content":"\"\"","position":"absolute","inset":"0","anchor-name":"--anchor","width":"10px","background-color":"pink""##
        let props = try XCTUnwrap(claim(strip)).properties
        let zero = LayoutExtractor.extract(from: props)?.inset
        XCTAssertEqual([zero?.top, zero?.right, zero?.bottom, zero?.left], [0, 0, 0, 0])
        let four = LayoutExtractor.extract(from: try XCTUnwrap(PositionedPseudo.insets("1px 2px 3px")))?.inset
        XCTAssertEqual([four?.top, four?.right, four?.bottom, four?.left], [1, 2, 3, 2])
        XCTAssertNil(PositionedPseudo.insets("0 auto"))
        XCTAssertNil(PositionedPseudo.insets("0 0 0 0 0"))
        // Which of the two is later is not on the wire: no box, on both runtimes.
        for clash in [strip + #","bottom":"10px""#, #""top":"7px","# + strip] { XCTAssertNil(try claim(clash)) }
    }

    func testTheBoxIsAChildOfItsHostBeforeAnythingIsRendered() throws {
        let tree = PositionedPseudo.mounted(
            try root(chain, extra: ##","after":{"properties":{"background-color":"#99cf99"}}"##))
        let host = try XCTUnwrap(tree.children?.first)
        XCTAssertEqual(host.children?.map(\.id), ["host::before"])
        // Used up, so the renderer's fold cannot draw it twice; the other stays.
        XCTAssertEqual(host.pseudos?.objectValue.map { Array($0.keys) }, ["after"])
        // A box in flow is still the renderer's own business.
        let inFlow = PositionedPseudo.mounted(
            try root(#""content":"\"\"","display":"block","background":"green""#))
        XCTAssertNil(inFlow.children?.first?.children)
    }
}
