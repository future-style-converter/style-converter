import SwiftUI
import XCTest
@testable import StyleConverterRuntime

/// Wave 57 L15 U9 — the ordinary 100 × 50 item of
/// css-flexbox/alignment/flex-align-baseline-column-vert-{lr,rl}-rtl-wrap-reverse
/// stands at the bottom of its 100 px box. Compose twin, same rows.
final class VerticalColumnBaselineTests: XCTestCase {

    private func p(_ type: String, _ value: String) -> IRProperty {
        IRProperty(type: type, data: .string(value))
    }
    private func px(_ type: String, _ value: Double) -> IRProperty {
        IRProperty(type: type, data: .object(["type": .string("length"), "px": .double(value)]))
    }

    /// The box as the converter writes it, `change` on top.
    private func box(_ change: IRProperty...) -> [IRProperty] {
        let base = [p("Display", "FLEX"), px("Width", 100), px("Height", 100),
                    p("AlignItems", "BASELINE"), p("FlexDirection", "COLUMN"),
                    p("WritingMode", "VERTICAL_LR"), p("Direction", "RTL"),
                    p("FlexWrap", "WRAP_REVERSE"), p("Position", "RELATIVE")]
        let changed = Set(change.map(\.type))
        return base.filter { !changed.contains($0.type) } + change
    }

    private func item(_ extra: IRProperty...) -> IRComponent {
        component([px("Width", 100), px("Height", 50)] + extra)
    }

    private func component(_ properties: [IRProperty], children: [IRComponent]? = nil) -> IRComponent {
        IRComponent(id: "c", name: "c", properties: properties, selectors: nil, media: nil,
                    children: children, slot: nil, text: nil, pseudos: nil, meta: nil)
    }

    func testTheItemDropsToTheBottomInBothVerticalModes() {
        XCTAssertEqual(VerticalColumnBaseline.drop(box(), inFlow: [item()], hasText: false), 50)
        XCTAssertEqual(VerticalColumnBaseline.drop(box(p("WritingMode", "VERTICAL_RL")),
                                                   inFlow: [item()], hasText: false), 50)
    }

    /// VerticalFlexAxes (L6 U3) places the same item by turning the axes: read after it, no second move.
    func testATurnedContainerDoesNotDropAgain() {
        let turned = VerticalFlexAxes.turned(component(box(), children: [item()]), box())
        XCTAssertNil(VerticalColumnBaseline.drop(turned, inFlow: [item()], hasText: false))
    }

    func testEveryOtherBoxKeepsItsPlace() {
        func none(_ c: [IRProperty], _ i: IRComponent..., line: UInt = #line) {
            XCTAssertNil(VerticalColumnBaseline.drop(c, inFlow: i, hasText: false), line: line)
        }
        // flex-align-baseline-column-rtl-direction: horizontal writing.
        none(box(p("WritingMode", "HORIZONTAL_TB")), item())
        none(box(p("Direction", "LTR")), item())
        // wrap-reverse would send a stretched item to the other edge.
        none(box(p("AlignItems", "STRETCH")), item())
        // flex-gap-decorations-006 is a row, with six items.
        none(box(p("FlexDirection", "ROW")), item())
        none(box(), item(), item())
        none(box(), item(p("AlignSelf", "FLEX_END")))
        none(box(p("Height", "auto")), item())
        XCTAssertNil(VerticalColumnBaseline.drop(box(), inFlow: [item()], hasText: true))
    }

    /// The picture itself: the item paints the bottom half of its box.
    @MainActor
    func testThePictureOfTheItem() throws {
        let green = IRProperty(type: "BackgroundColor", data: .object(
            ["srgb": .object(["r": .double(0), "g": .double(0.5019607843137255), "b": .double(0)])]))
        let tree = component(box(), children: [item(green)])
        let view = ComponentRenderer(component: tree).environment(\.wptCaptureMode, true)
            .frame(width: 100, height: 100, alignment: .topLeading)
        let image = try XCTUnwrap(ImageRenderer(content: view).cgImage)
        XCTAssertEqual(try alpha(image, x: 50, y: 25), 0)
        XCTAssertEqual(try alpha(image, x: 50, y: 75), 255)
    }

    /// The alpha byte at one point, y from the top.
    private func alpha(_ image: CGImage, x: Int, y: Int) throws -> UInt8 {
        var pixel: [UInt8] = [0, 0, 0, 0]
        let context = try XCTUnwrap(CGContext(
            data: &pixel, width: 1, height: 1, bitsPerComponent: 8, bytesPerRow: 4,
            space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        context.draw(image, in: CGRect(x: -x, y: y - image.height + 1, width: image.width, height: image.height))
        return pixel[3]
    }
}
