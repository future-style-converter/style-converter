import SwiftUI
import XCTest
@testable import StyleConverterRuntime

/// Wave 56 lane L14 (U3) — pins for `AnonymousTableFixup` on the wave56-open
/// per-test IR of the four css-tables fixup pages (the <p> and the inert
/// properties left out). The Compose twin is AnonymousTableFixupTest.
final class AnonymousTableFixupTests: XCTestCase {

    /// Decode + compose exactly as the harness does; the parent of the parts is the only root.
    private func root(_ componentsJson: String) throws -> IRComponent {
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(
            "{\"irVersion\":2,\"minReaderVersion\":2,\"components\":[\(componentsJson)]}".utf8))
        return try XCTUnwrap(doc.components.first)
    }

    /// fixup-dynamic-anonymous-inline-table-001 — two row groups, one loose cell in each.
    private let inline001 = #"""
        {"id":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-001__1-229","name":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-001__1","properties":[{"type":"Position","data":"STATIC"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"}],"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-001__1__0-230","name":"fixup-dynamic-anonymous-inline-table-001__1__0","properties":[{"type":"Display","data":"TABLE_ROW_GROUP"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-001__1-229"},"meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"fixup-dynamic-anonymous-inline-table-001__1__0__0-231","name":"fixup-dynamic-anonymous-inline-table-001__1__0__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-001__1__0-230"},"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-001__1__0__0__0-232","name":"fixup-dynamic-anonymous-inline-table-001__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-001__1__0__0-231"}},
        {"id":"fixup-dynamic-anonymous-inline-table-001__1__1-233","name":"fixup-dynamic-anonymous-inline-table-001__1__1","properties":[{"type":"Display","data":"TABLE_ROW_GROUP"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-001__1-229"},"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-001__1__1__0-234","name":"fixup-dynamic-anonymous-inline-table-001__1__1__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-001__1__1-233"},"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-001__1__1__0__0-235","name":"fixup-dynamic-anonymous-inline-table-001__1__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-001__1__1__0-234"}}
    """#

    /// fixup-dynamic-anonymous-inline-table-002 — a loose cell, then a row.
    private let inline002 = #"""
        {"id":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-002__1-237","name":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-002__1","properties":[{"type":"Position","data":"STATIC"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"}],"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-002__1__0-238","name":"fixup-dynamic-anonymous-inline-table-002__1__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-002__1-237"},"meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"fixup-dynamic-anonymous-inline-table-002__1__0__0-239","name":"fixup-dynamic-anonymous-inline-table-002__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-002__1__0-238"}},
        {"id":"fixup-dynamic-anonymous-inline-table-002__1__1-240","name":"fixup-dynamic-anonymous-inline-table-002__1__1","properties":[{"type":"Display","data":"TABLE_ROW"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-002__1-237"},"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-002__1__1__0-241","name":"fixup-dynamic-anonymous-inline-table-002__1__1__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-002__1__1-240"},"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-002__1__1__0__0-242","name":"fixup-dynamic-anonymous-inline-table-002__1__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-002__1__1__0-241"}}
    """#

    /// fixup-dynamic-anonymous-inline-table-003 — two loose cells in a <span> in a <div>.
    private let inline003 = #"""
        {"id":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-003__1-244","name":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-003__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Position","data":"STATIC"},{"type":"Height","data":{"type":"length","px":104}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"}]},
        {"id":"fixup-dynamic-anonymous-inline-table-003__1__0-245","name":"fixup-dynamic-anonymous-inline-table-003__1__0","properties":[{"type":"Position","data":"STATIC"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"}],"slot":{"parent":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-003__1-244"},"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-003__1__0__0-246","name":"fixup-dynamic-anonymous-inline-table-003__1__0__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-003__1__0-245"},"meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"fixup-dynamic-anonymous-inline-table-003__1__0__0__0-247","name":"fixup-dynamic-anonymous-inline-table-003__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-003__1__0__0-246"}},
        {"id":"fixup-dynamic-anonymous-inline-table-003__1__0__1-248","name":"fixup-dynamic-anonymous-inline-table-003__1__0__1","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-003__1__0-245"},"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-003__1__0__1__0-249","name":"fixup-dynamic-anonymous-inline-table-003__1__0__1__0","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-003__1__0__1-248"}}
    """#

    /// fixup-dynamic-anonymous-table-001 — two loose cells in a <div>.
    private let table001 = #"""
        {"id":"wpt__css-tables__fixup-dynamic-anonymous-table-001__1-251","name":"wpt__css-tables__fixup-dynamic-anonymous-table-001__1","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"}]},
        {"id":"fixup-dynamic-anonymous-table-001__1__0-252","name":"fixup-dynamic-anonymous-table-001__1__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"}],"slot":{"parent":"wpt__css-tables__fixup-dynamic-anonymous-table-001__1-251"},"meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"fixup-dynamic-anonymous-table-001__1__1-253","name":"fixup-dynamic-anonymous-table-001__1__1","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"}],"slot":{"parent":"wpt__css-tables__fixup-dynamic-anonymous-table-001__1-251"},"meta":{"sourceTag":"span"}}
    """#

    /// The tree as nested display names, the anonymous boxes marked with a star.
    private func shape(_ c: IRComponent) -> String {
        let display = c.properties.last(where: { $0.type == "Display" })?.data.stringValue ?? "?"
        let kids = (c.children ?? []).map(shape).joined(separator: ",")
        return (c.id.contains("#") ? "*" : "") + display + (kids.isEmpty ? "" : "(\(kids))")
    }

    private func fixed(_ parent: IRComponent) -> [String] {
        AnonymousTableFixup.childBoxes(of: parent, parent.children ?? []).map(shape)
    }

    func testPartsAreWrappedInOneTable() throws {
        let cell = "TABLE_CELL(BLOCK)"
        XCTAssertEqual(fixed(try root(inline001)),
                       ["*TABLE(TABLE_ROW_GROUP(*TABLE_ROW(\(cell))),TABLE_ROW_GROUP(*TABLE_ROW(\(cell))))"])
        XCTAssertEqual(fixed(try root(inline002)), ["*TABLE(*TABLE_ROW(\(cell)),TABLE_ROW(\(cell)))"])
        XCTAssertEqual(fixed(try XCTUnwrap(try root(inline003).children?.first)),
                       ["*TABLE(*TABLE_ROW(\(cell),\(cell)))"])
        XCTAssertEqual(fixed(try root(table001)), ["*TABLE(*TABLE_ROW(TABLE_CELL,TABLE_CELL))"])
    }

    func testEverythingElseKeepsItsChildren() throws {
        let div = try root(table001)
        // Real table parents, item containers and boxless parents are not touched.
        for d in ["TABLE", "TABLE_ROW", "TABLE_ROW_GROUP", "TABLE_CELL", "FLEX", "GRID", "CONTENTS"] {
            let parent = IRComponent(id: "p", name: "p", properties: [IRProperty(type: "Display", data: .string(d))],
                                     selectors: nil, media: nil, children: div.children, slot: nil,
                                     text: nil, pseudos: nil, meta: nil)
            XCTAssertEqual(fixed(parent), ["TABLE_CELL", "TABLE_CELL"], d)
        }
        XCTAssertEqual(fixed(try root(inline003)).count, 1)                      // a plain <span>, not a part
        XCTAssertFalse(fixed(try root(inline003))[0].hasPrefix("*"))
    }

    /// RASTER: every reference is one filled 100x100 green square at the parent's corner.
    @MainActor
    func testRasterFourGreenSquares() throws {
        for (name, json) in [("001", inline001), ("002", inline002), ("003", inline003), ("table-001", table001)] {
            let view = ComponentHost(component: try root(json))
                .padding(16)
                .frame(width: 390, height: 200, alignment: .topLeading)
                .background(Color.white)
                .environment(\.wptCaptureMode, true)
                .environment(\.wptBlockFlowFillWidth, 358)
            let r = ImageRenderer(content: view); r.scale = 1
            let cg = try XCTUnwrap(r.cgImage), w = cg.width, h = cg.height
            var buf = [UInt8](repeating: 0, count: w * h * 4)
            let ctx = try XCTUnwrap(CGContext(data: &buf, width: w, height: h, bitsPerComponent: 8,
                                              bytesPerRow: w * 4, space: CGColorSpaceCreateDeviceRGB(),
                                              bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
            ctx.draw(cg, in: CGRect(x: 0, y: 0, width: w, height: h))
            var xs: [Int] = [], ys: [Int] = []
            for y in 0..<h { for x in 0..<w where buf[(y * w + x) * 4] < 40 { xs.append(x); ys.append(y) } }
            XCTAssertEqual([xs.min(), ys.min(), xs.max(), ys.max(), xs.count], [16, 16, 115, 115, 10_000], name)
        }
    }
}
