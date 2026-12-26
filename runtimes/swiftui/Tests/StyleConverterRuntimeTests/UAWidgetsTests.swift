//
//  UAWidgetsTests.swift
//  StyleConverterRuntimeTests — lane W2 (wave 20).
//
//  The iOS half of the CROSS-PLATFORM PIN TABLE: per-widget paint-plan
//  pins (geometry + palette as language-neutral op strings). The Kotlin
//  twin (UAWidgetsGeometryTest.kt / UAWidgetsResolveTest.kt) asserts
//  the IDENTICAL expected strings — a change moving one side but not
//  the other fails one of the two suites (the drift defense). Plus:
//  meta.attrs wire decode, widget identity, accent resolution, and a
//  raster pin per painted-op family through the real UAWidgetView.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class UAWidgetsTests: XCTestCase {

    /// Deterministic width probe: 7px per char — matches the Kotlin twin
    /// so label-dependent plans pin the same strings on both natives.
    private let measure: (String) -> CGFloat = { CGFloat($0.count) * 7 }

    /// Pin helper: plan → op pin strings.
    private func pins(_ spec: UAWidgetsGeometry.Spec) -> [String] {
        UAWidgetsGeometry.plan(spec: spec, measure: measure).map(\.pin)
    }

    // MARK: - Pin table (byte-identical to the Kotlin twin's asserts)

    func testUncheckedCheckboxPins() {
        // 13x13 white rrect + half-pixel-inset #767676 border.
        XCTAssertEqual(pins(.init(kind: .checkbox)), [
            "fillRRect 0 0 13 13 2 #FFFFFFFF",
            "strokeRRect 0.5 0.5 12 12 2 #FF767676",
        ])
    }

    func testCheckedCheckboxPins() {
        // The accent-color-visited target: accent box + white check.
        XCTAssertEqual(pins(.init(kind: .checkbox, checked: true)), [
            "fillRRect 0 0 13 13 2 #FF0075FF",
            "polyline 2.6 6.5 5.2 9.1 10.4 2.6 2 #FFFFFFFF",
        ])
        // accent-color: red — the fill takes the resolved accent.
        XCTAssertEqual(pins(.init(kind: .checkbox, checked: true, accent: 0xFFFF0000)).first,
                       "fillRRect 0 0 13 13 2 #FFFF0000")
    }

    func testRadioPins() {
        // Unchecked ring, checked donut (three concentric fills).
        XCTAssertEqual(pins(.init(kind: .radio)), [
            "fillCircle 6.5 6.5 6.5 #FFFFFFFF",
            "strokeCircle 6.5 6.5 6 #FF767676",
        ])
        XCTAssertEqual(pins(.init(kind: .radio, checked: true)), [
            "fillCircle 6.5 6.5 6.5 #FF0075FF",
            "fillCircle 6.5 6.5 5.5 #FFFFFFFF",
            "fillCircle 6.5 6.5 3.9 #FF0075FF",
        ])
    }

    func testButtonTextfieldTextareaPins() {
        // Button hugs its label: "button" (6×7 fake) + 2×8 chrome band
        // = 58 wide. Wave 22 (A-RC2/A-RC4): pad 8 (border 1 + padding 7)
        // and the label anchors on the ref BASELINE 15, in the 'ua' face.
        XCTAssertEqual(pins(.init(kind: .button, label: "button")), [
            "fillRRect 0 0 58 21 2 #FFEFEFEF",
            "strokeRRect 0.5 0.5 57 20 2 #FF767676",
            "label 'button' 8 15 13.33 ua #FF000000",
        ])
        // 153x21 field with left-aligned value.
        XCTAssertEqual(pins(.init(kind: .textfield, label: "input-text")), [
            "fillRRect 0 0 153 21 2 #FFFFFFFF",
            "strokeRRect 0.5 0.5 152 20 2 #FF767676",
            "label 'input-text' 4 15 13.33 ua #FF000000",
        ])
        // 183x36 (the wave-22 ref-probed W3 atom box) area + MONOSPACE
        // content on baseline 15 + the resize grip's ten pixels (wave 58).
        XCTAssertEqual(pins(.init(kind: .textarea, label: "textarea")), [
            "fillRRect 0 0 183 36 2 #FFFFFFFF",
            "strokeRRect 0.5 0.5 182 35 2 #FF767676",
            "label 'textarea' 3 15 13.33 mono #FF000000",
            "fillRect 173 32 1 1 #FF666666",
            "fillRect 174 31 1 1 #FF666666",
            "fillRect 175 30 1 1 #FF666666",
            "fillRect 176 29 1 1 #FF666666",
            "fillRect 177 28 1 1 #FF666666",
            "fillRect 178 27 1 1 #FF666666",
            "fillRect 179 26 1 1 #FF666666",
            "fillRect 177 32 1 1 #FF666666",
            "fillRect 178 31 1 1 #FF666666",
            "fillRect 179 30 1 1 #FF666666",
        ])
    }

    func testRangeProgressMeterPins() {
        // A-RC3 — 129x21 atom box now carrying the UA 2px margins, so
        // the track ink sits at (x1,y6) inside it: with the box at abs
        // x18 the ink lands abs x19..146 × y134..142, exactly the ref
        // bands. f=0.5 → thumb left = 1 + 0.5×111 = 56.5, on a whole
        // pixel 57 → centre 65. The half-transparent edge paints OVER
        // the accent fill (wave 58).
        XCTAssertEqual(pins(.init(kind: .range, fraction: 0.5)), [
            "fillRRect 1 6 127 8 4 #FFEFEFEF",
            "fillRRect 1 6 64 8 4 #FF0075FF",
            "strokeRRect 1.5 6.5 126 7 4 #80767676",
            "fillCircle 65 10 8 #FF0075FF",
        ])
        // Progress (160x16 gauge box, ink centered y4): value=0.5 → 80px
        // of accent with a square end, the half-transparent edge over it;
        // nil → bare stroked track.
        XCTAssertEqual(pins(.init(kind: .progress, fraction: 0.5)), [
            "fillRRect 0 4 160 8 4 #FFEFEFEF",
            "fillRRect 0 4 8 8 4 #FF0075FF",
            "fillRect 4 4 76 8 #FF0075FF",
            "strokeRRect 0.5 4.5 159 7 4 #80767676",
        ])
        XCTAssertEqual(pins(.init(kind: .progress)), [
            "fillRRect 0 4 160 8 4 #FFEFEFEF",
            "strokeRRect 0.5 4.5 159 7 4 #80767676",
        ])
        // Meter is not accent-driven — optimum green in the 80x16 box, 1px
        // inside its own lighter edge.
        XCTAssertEqual(pins(.init(kind: .meter, fraction: 0.5, accent: 0xFFFF0000)), [
            "fillRRect 0 4 80 8 4 #FFEFEFEF",
            "fillRRect 1 5 6 6 3 #FF107C10",
            "fillRect 4 5 36 6 #FF107C10",
            "strokeRRect 0.5 4.5 79 7 4 #FFCBCBCB",
        ])
    }

    func testColorMenulistListboxPins() {
        // 50x27 (the W3 atom box) chrome frame + black 38x13 swatch with
        // its own 1px edge (wave 58).
        XCTAssertEqual(pins(.init(kind: .color)), [
            "fillRRect 0 0 50 27 2 #FFEFEFEF",
            "strokeRRect 0.5 0.5 49 26 2 #FF767676",
            "fillRect 5 6 40 15 #FF767676",
            "fillRect 6 7 38 13 #FF000000",
        ])
        // Menulist: ceil("select" = 42 fake) + 5 inset + 13 arrow band = 60;
        // the arrow is one mitred 2px stroke that ends 3px from the edge.
        XCTAssertEqual(pins(.init(kind: .menulist, label: "select")), [
            "fillRRect 0 0 60 19 2 #FFFFFFFF",
            "strokeRRect 0.5 0.5 59 18 2 #FF767676",
            "label 'select' 5 14 13.33 ua #FF000000",
            "polyline 49 7 53 11 57 7 2 #FF000000",
        ])
        // The box is as wide as the widest option, not the shown one.
        let wide = UAWidgetsGeometry.Spec(kind: .menulist, label: "one", options: ["one", "longer"])
        XCTAssertEqual(UAWidgetsGeometry.intrinsicSize(spec: wide, measure: measure).w, 60)
        // Listbox: widest option + 6; height 70 (W3 box); rows advance 17.
        XCTAssertEqual(pins(.init(kind: .listbox, options: ["aa", "bbbb", "c", "dd", "eee"])), [
            "fillRRect 0 0 34 70 2 #FFFFFFFF",
            "strokeRRect 0.5 0.5 33 69 1.5 #FF767676",
            "label 'aa' 3 13 13.33 ua #FF000000",
            "label 'bbbb' 3 30 13.33 ua #FF000000",
            "label 'c' 3 47 13.33 ua #FF000000",
            "label 'dd' 3 64 13.33 ua #FF000000",
        ])
    }

    func testFileImageHiddenPins() {
        // File: "Choose File" (11×7=77 fake) + 16 = 93 button; status
        // one FILE_GAP later at 97.
        XCTAssertEqual(pins(.init(kind: .file)), [
            "fillRRect 0 0 93 21 2 #FFEFEFEF",
            "strokeRRect 0.5 0.5 92 20 2 #FF767676",
            "label 'Choose File' 8 15 13.33 ua #FF000000",
            "label 'No file chosen' 97 15 13.33 ua #FF000000",
        ])
        // Image: the broken-image icon, then the alt/value text (wave 58);
        // hidden: nothing at all.
        let image = pins(.init(kind: .image, label: "def"))
        XCTAssertEqual(image.first, "fillRect 0 0 11 1 #FF949494")      // the frame's top edge
        XCTAssertEqual(image.last, "label 'def' 16 12 13.33 ua #FF000000")
        XCTAssertEqual(pins(.init(kind: .hidden)), [])
        let hidden = UAWidgetsGeometry.intrinsicSize(spec: .init(kind: .hidden), measure: measure)
        XCTAssertEqual(hidden.w, 0); XCTAssertEqual(hidden.h, 0)
    }

    /// The references of wave 58 in whole pixels: css-ui/appearance-auto-001 has
    /// the select at x 258..310 (53 wide) and the file input of
    /// appearance-auto-input-non-widget-001 is 253 wide whatever it says.
    func testNaturalSizesWithTheRealControlFontAreChromiums() {
        func size(_ spec: UAWidgetsGeometry.Spec) -> [CGFloat] {
            let s = UAWidgetsGeometry.intrinsicSize(spec: spec, measure: UAWidgetView.measureLabel)
            return [s.w, s.h]
        }
        XCTAssertEqual(size(.init(kind: .menulist, label: "select", options: ["select"])), [53, 19])
        XCTAssertEqual(size(.init(kind: .menulist, label: "i", options: ["i", "a longer one"])), [93, 19])
        XCTAssertEqual(size(.init(kind: .file)), [253, 21])
    }

    // MARK: - Widget identity (resolve twin table)

    /// Standalone-component decode helper (the lenient path tests use
    /// wire-shaped JSON so identity pins run against real decode output).
    private func comp(_ json: String) throws -> IRComponent {
        try JSONDecoder().decode(IRComponent.self, from: Data(json.utf8))
    }

    // MARK: - wave 52 lane L8 (M-G): the zero-used-box gate
    // MUTATION EXECUTED (2026-10-05, isolated HEAD export, restored byte-exact,
    // sha-256 verified — _mutations-swift.log S5): the `if hasZeroUsedBox(…)`
    // gate disabled → `testZeroBoxPaintsNoAtom` fails (a .range Spec ≠ nil).

    func testZeroBoxPaintsNoAtom() throws {
        let range = try comp(#"{"id":"r","name":"r","meta":{"sourceTag":"input","attrs":{"type":"range"}}}"#)
        // The exact post-load shapes of wave51-fix css-writing-modes/forms/
        // input-range-zero-inline-size: the four vertical parents' ranges
        // carry Width 16 × Height 0, the horizontal one's Width 0 × Height 16.
        let vertical = [try prop("Width", #"{"type":"length","px":16}"#),
                        try prop("Height", #"{"type":"length","px":0}"#)]
        let horizontal = [try prop("Width", #"{"type":"length","px":0}"#),
                          try prop("Height", #"{"type":"length","px":16}"#)]
        XCTAssertNil(UAWidgetsResolve.resolve(component: range, properties: vertical))
        XCTAssertNil(UAWidgetsResolve.resolve(component: range, properties: horizontal))
        // The gate is about the BOX, not the kind: a zero-height button goes too.
        let button = try comp(#"{"id":"b","name":"b","text":"b","meta":{"sourceTag":"button"}}"#)
        XCTAssertNil(UAWidgetsResolve.resolve(component: button, properties: horizontal))
        // Falsifiers: an unsized range keeps its atom, and a NON-ZERO declared
        // box (the UA 129×21) keeps it too — the gate reads exact zero only.
        XCTAssertEqual(UAWidgetsResolve.resolve(component: range, properties: [])?.kind, .range)
        let ua = [try prop("Width", #"{"type":"length","px":129}"#),
                  try prop("Height", #"{"type":"length","px":21}"#)]
        XCTAssertEqual(UAWidgetsResolve.resolve(component: range, properties: ua)?.kind, .range)
        // A relative or keyword size is not a zero box (it resolves at layout).
        XCTAssertFalse(UAWidgetsResolve.hasZeroUsedBox([try prop("Width", #""auto""#)]))
        XCTAssertFalse(UAWidgetsResolve.hasZeroUsedBox(
            [try prop("Width", #"{"type":"length","original":{"v":0,"u":"PERCENT"}}"#)]))
    }

    /// Wave 58 (L2 U11), css-position/containing-block-change-button: a button
    /// around a green square. Must fail with `holdsBoxes` answering false.
    func testAButtonWithElementsIsABox() throws {
        let purple = try prop("BackgroundColor",
                              #"{"srgb":{"r":0.5,"g":0,"b":0.5},"original":{"r":128,"g":0,"b":128}}"#)
        let box = try comp(#"{"id":"b","name":"b","meta":{"sourceTag":"button"},"children":[{"id":"o","name":"o"}]}"#)
        XCTAssertNil(UAWidgetsResolve.resolve(component: box, properties: [purple]))
        // A label alone, and a button whose look the page leaves open, stay widgets.
        let label = try comp(#"{"id":"l","name":"l","text":"b","meta":{"sourceTag":"button"}}"#)
        XCTAssertEqual(UAWidgetsResolve.resolve(component: label, properties: [purple])?.kind, .button)
        XCTAssertEqual(UAWidgetsResolve.resolve(component: box, properties: [])?.kind, .button)
    }

    func testKindTableFromWireShapes() throws {
        // <a> is no widget — normal text path (appearance-checkbox-001's
        // first child renders plain "a" even with appearance: checkbox).
        let a = try comp(#"{"id":"a","name":"a","text":"a","meta":{"sourceTag":"a"}}"#)
        XCTAssertNil(UAWidgetsResolve.resolve(component: a, properties: []))
        // input type=checkbox checked (accent-color-visited's only ink).
        let cb = try comp(#"{"id":"c","name":"c","meta":{"sourceTag":"input","attrs":{"type":"checkbox","checked":true}}}"#)
        let cbSpec = try XCTUnwrap(UAWidgetsResolve.resolve(component: cb, properties: []))
        XCTAssertEqual(cbSpec.kind, .checkbox)
        XCTAssertTrue(cbSpec.checked)
        XCTAssertEqual(cbSpec.accent, 0xFF0075FF) // default accent
        // select multiple → listbox; plain select → menulist labeled by
        // its first option child.
        let sel = try comp(#"{"id":"s","name":"s","meta":{"sourceTag":"select"},"children":[{"id":"o","name":"o","text":"select","meta":{"sourceTag":"option"}}]}"#)
        let selSpec = try XCTUnwrap(UAWidgetsResolve.resolve(component: sel, properties: []))
        XCTAssertEqual(selSpec.kind, .menulist)
        XCTAssertEqual(selSpec.label, "select")
        let multi = try comp(#"{"id":"m","name":"m","meta":{"sourceTag":"select","attrs":{"multiple":true}}}"#)
        XCTAssertEqual(UAWidgetsResolve.resolve(component: multi, properties: [])?.kind, .listbox)
        // meter value=0.5 rides the numeric channel.
        let meter = try comp(#"{"id":"mt","name":"mt","meta":{"sourceTag":"meter","attrs":{"value":0.5}}}"#)
        XCTAssertEqual(UAWidgetsResolve.resolve(component: meter, properties: [])?.fraction, 0.5)
    }

    /// Property helper: type + wire-shaped data JSON.
    private func prop(_ type: String, _ dataJson: String) throws -> IRProperty {
        IRProperty(type: type, data: try JSONDecoder().decode(IRValue.self, from: Data(dataJson.utf8)))
    }

    func testAppearanceGate() throws {
        let cb = try comp(#"{"id":"c","name":"c","meta":{"sourceTag":"input","attrs":{"type":"checkbox"}}}"#)
        // appearance: none → devolved (no widget).
        XCTAssertNil(UAWidgetsResolve.resolve(component: cb,
            properties: [try prop("Appearance", #"{"type":"none"}"#)]))
        // auto + every compat alias → native (alias-to-auto tests).
        for v in ["auto", "button", "checkbox", "listbox", "menulist", "square-button", "textfield"] {
            XCTAssertEqual(UAWidgetsResolve.resolve(component: cb,
                properties: [try prop("Appearance", #"{"type":"\#(v)"}"#)])?.kind,
                .checkbox, "appearance:\(v) must stay native")
        }
        // `initial` computes to the initial value `none` → devolved.
        XCTAssertNil(UAWidgetsResolve.resolve(component: cb,
            properties: [try prop("Appearance", #"{"type":"keyword","keyword":"initial"}"#)]))
        // Non-widget input types ignore appearance entirely.
        let img = try comp(#"{"id":"i","name":"i","meta":{"sourceTag":"input","attrs":{"type":"image","value":"def"}}}"#)
        let imgSpec = try XCTUnwrap(UAWidgetsResolve.resolve(component: img,
            properties: [try prop("Appearance", #"{"type":"auto"}"#)]))
        XCTAssertEqual(imgSpec.kind, .image)
        XCTAssertEqual(imgSpec.label, "def") // alt absent → value fallback
    }

    func testAccentResolution() throws {
        let cb = try comp(#"{"id":"c","name":"c","meta":{"sourceTag":"input","attrs":{"type":"checkbox","checked":true}}}"#)
        // Explicit srgb red.
        XCTAssertEqual(UAWidgetsResolve.resolve(component: cb, properties: [
            try prop("AccentColor", #"{"srgb":{"r":1,"g":0,"b":0},"original":"red"}"#),
        ])?.accent, 0xFFFF0000)
        // currentColor resolves against the element's used color (the
        // merged list — accent-color-parent-currentcolor's red chain).
        XCTAssertEqual(UAWidgetsResolve.resolve(component: cb, properties: [
            try prop("AccentColor", #"{"type":"color","original":"currentColor"}"#),
            try prop("Color", #"{"srgb":{"r":1,"g":0,"b":0},"original":"red"}"#),
        ])?.accent, 0xFFFF0000)
    }

    func testFractionEdgeCasesStayFiniteAndTwinAligned() throws {
        // Wave-20 skeptic pins (Kotlin twin: fractionEdgeCases_...).
        // "NaN" parses via Double.init but is NOT a valid HTML float
        // (§2.3.4.3) — must fall back to the midpoint, never NaN.
        let nan = try comp(#"{"id":"r","name":"r","meta":{"sourceTag":"input","attrs":{"type":"range","value":"NaN"}}}"#)
        XCTAssertEqual(UAWidgetsResolve.resolve(component: nan, properties: [])?.fraction, 0.5)
        // Degenerate travel (min == max) → midpoint, not 0/0 NaN.
        let deg = try comp(#"{"id":"d","name":"d","meta":{"sourceTag":"input","attrs":{"type":"range","value":"5","min":5,"max":5}}}"#)
        XCTAssertEqual(UAWidgetsResolve.resolve(component: deg, properties: [])?.fraction, 0.5)
        // progress max=0 — HTML §4.10.13 pins max > 0, so a zero wire
        // max falls back to 1.0 (0.5/0.0 was NaN plan geometry before).
        let p0 = try comp(#"{"id":"p","name":"p","meta":{"sourceTag":"progress","attrs":{"value":0.5,"max":0}}}"#)
        XCTAssertEqual(UAWidgetsResolve.resolve(component: p0, properties: [])?.fraction, 0.5)
        // meter max <= min stays guarded at 0.
        let mg = try comp(#"{"id":"m","name":"m","meta":{"sourceTag":"meter","attrs":{"value":1,"min":2,"max":2}}}"#)
        XCTAssertEqual(UAWidgetsResolve.resolve(component: mg, properties: [])?.fraction, 0)
    }

    func testMetaAttrsTypedChannelsNeverCoerceStrings() throws {
        // Twin-alignment pin (wave-20 skeptic): quoted strings must stay
        // on the string channel only — matching the Compose decoder's
        // non-string gate — so an off-contract writer decodes the same
        // on both natives.
        let c = try comp(#"{"id":"a","name":"a","meta":{"sourceTag":"input","attrs":{"type":"range","value":"50","min":"5","max":"10","checked":"true"}}}"#)
        XCTAssertEqual(c.meta?.attrs?.value, "50") // verbatim string
        XCTAssertNil(c.meta?.attrs?.valueNumber)   // numbers-only channel
        XCTAssertNil(c.meta?.attrs?.min)
        XCTAssertNil(c.meta?.attrs?.max)
        XCTAssertNil(c.meta?.attrs?.checked)       // booleans-only channel
    }

    // MARK: - The unset-Color merge refinement (css-cascade-4 §7.3)

    func testUnsetColorDoesNotBlockInheritance() throws {
        // Own `color: unset` must let the ancestor's red flow in — the
        // accent-color-parent-currentcolor chain (checkbox turns red).
        let own = [try prop("Color", #"{"original":"unset"}"#)]
        let inherited = [try prop("Color", #"{"srgb":{"r":1,"g":0,"b":0},"original":"red"}"#)]
        let merged = InheritedText.merge(own: own, inherited: inherited)
        // The keyword entry is gone; the inherited red is the only Color.
        XCTAssertEqual(merged.filter { $0.type == "Color" }.count, 1)
        XCTAssertEqual(extractColor(merged.first { $0.type == "Color" }?.data),
                       .srgb(r: 1, g: 0, b: 0, a: 1))
        // AccentColor now rides the inheritance channel (css-ui-4 §7.1).
        XCTAssertTrue(InheritedText.inheritedTypes.contains("AccentColor"))
    }

    // MARK: - meta.attrs wire decode (strict v2 reader)

    func testMetaAttrsStrictWireDecode() throws {
        // A live-wire-shaped v2 document exercising every attrs type
        // class: strings, booleans, numbers (meter value/min/max).
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data("""
        {"irVersion":2,"minReaderVersion":2,"components":[
          {"id":"a","name":"a","properties":[],
           "meta":{"sourceTag":"input","attrs":{"type":"checkbox","checked":true}}},
          {"id":"b","name":"b","properties":[],
           "meta":{"sourceTag":"meter","attrs":{"value":0.5,"min":0,"max":1}}},
          {"id":"c","name":"c","properties":[],
           "meta":{"sourceTag":"select","attrs":{"multiple":true,"size":"4"}}}
        ]}
        """.utf8))
        // Flat wire order preserved; every capsule decodes typed.
        let flat = try XCTUnwrap(doc.flatComponents)
        XCTAssertEqual(flat[0].meta?.attrs?.checked, true)
        XCTAssertEqual(flat[0].meta?.attrs?.type, "checkbox")
        XCTAssertEqual(flat[1].meta?.attrs?.valueNumber, 0.5)
        XCTAssertEqual(flat[1].meta?.attrs?.min, 0)
        XCTAssertEqual(flat[1].meta?.attrs?.max, 1)
        XCTAssertEqual(flat[2].meta?.attrs?.multiple, true)
        XCTAssertEqual(flat[2].meta?.attrs?.size, "4") // string per contract
    }

    func testMetaAttrsUnknownKeyIsLoud() {
        // Strict envelope posture: a key outside the pinned ten errors.
        XCTAssertThrowsError(try JSONDecoder().decode(IRDocument.self, from: Data("""
        {"irVersion":2,"minReaderVersion":2,"components":[
          {"id":"a","name":"a","properties":[],
           "meta":{"sourceTag":"input","attrs":{"pattern":"x"}}}]}
        """.utf8)))
    }

    // MARK: - Raster pins (real UAWidgetView pixels)

    /// Rasterize a widget view at scale 1 on white (harness conditions).
    @MainActor
    private func render<V: View>(_ view: V) throws -> (px: [UInt8], w: Int, h: Int) {
        // White stage: "nothing painted" is an assertable color.
        let renderer = ImageRenderer(content: view.background(Color.white))
        renderer.scale = 1 // one buffer pixel per CSS px, like the harness
        let cg = try XCTUnwrap(renderer.cgImage, "ImageRenderer produced no image")
        let w = cg.width, h = cg.height
        var buf = [UInt8](repeating: 0, count: w * h * 4)
        let ctx = try XCTUnwrap(CGContext(
            data: &buf, width: w, height: h, bitsPerComponent: 8,
            bytesPerRow: w * 4, space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        ctx.draw(cg, in: CGRect(x: 0, y: 0, width: w, height: h))
        return (buf, w, h)
    }

    /// RGB triple at a raster point (RGBA8 buffer from render above).
    private func rgb(_ img: (px: [UInt8], w: Int, h: Int), _ x: Int, _ y: Int) -> (Int, Int, Int) {
        let i = (y * img.w + x) * 4
        return (Int(img.px[i]), Int(img.px[i + 1]), Int(img.px[i + 2]))
    }

    @MainActor
    func testCheckedCheckboxRaster() throws {
        // The accent-color-visited ink: a 13x13 accent-filled box.
        let img = try render(UAWidgetView(spec: .init(kind: .checkbox, checked: true)))
        // Geometry pin: the intrinsic frame IS the raster size.
        XCTAssertEqual(img.w, 13); XCTAssertEqual(img.h, 13)
        // Palette pin: interior accent #0075FF sampled at (2,3) — inside
        // the fill (r2 corners end at y2) and clear of the check-mark
        // stroke AND its round start cap (which grazes (2,6): the cap
        // circle around (3.25,6.75) r0.8 antialiases into that pixel —
        // the first sample point tried, half-white blended).
        let c = rgb(img, 2, 3)
        XCTAssertLessThanOrEqual(abs(c.0 - 0x00), 24)
        XCTAssertLessThanOrEqual(abs(c.1 - 0x75), 24)
        XCTAssertLessThanOrEqual(abs(c.2 - 0xFF), 24)
        // The white check mark exists somewhere in the interior: count
        // near-white pixels over the box (single-pixel sampling is AA-
        // fragile; the polyline covers ≥6 px of ink at stroke 1.6).
        var whiteish = 0
        for y in 2..<11 {
            for x in 2..<11 {
                let m = rgb(img, x, y)
                // near-white = every channel bright (the accent field
                // keeps red ≈ 0, so this can only be check-mark ink).
                if m.0 > 180 && m.1 > 180 && m.2 > 180 { whiteish += 1 }
            }
        }
        XCTAssertGreaterThanOrEqual(whiteish, 3, "check mark ink missing")
    }

    @MainActor
    func testUncheckedCheckboxRaster() throws {
        // Wave-20 skeptic pin — the unchecked side of the checked raster
        // below: 13x13 white interior + #767676 hairline border.
        let img = try render(UAWidgetView(spec: .init(kind: .checkbox)))
        XCTAssertEqual(img.w, 13); XCTAssertEqual(img.h, 13)
        // Interior is white (indistinguishable from the stage — the ink
        // assertion is the border ring around it).
        let interior = rgb(img, 6, 6)
        XCTAssertGreaterThan(interior.0 + interior.1 + interior.2, 720)
        // Top border row: the 1px stroke centered at y0.5 fully covers
        // pixel row 0 at mid-width → #767676 within AA tolerance.
        let edge = rgb(img, 6, 0)
        XCTAssertLessThanOrEqual(abs(edge.0 - 0x76), 40)
        XCTAssertLessThanOrEqual(abs(edge.1 - 0x76), 40)
        XCTAssertLessThanOrEqual(abs(edge.2 - 0x76), 40)
    }

    @MainActor
    func testButtonRaster() throws {
        // Wave-20 skeptic pin — the button replica through the REAL
        // UAWidgetView (real measureLabel, not the fake 7px probe):
        // label-hugging chrome slab, hairline border, black label ink.
        let img = try render(UAWidgetView(spec: .init(kind: .button, label: "button")))
        XCTAssertEqual(img.h, 21)
        // The raster width IS the intrinsic width from the live probe.
        // A-RC2: the probe is now the pinned Arial table and the chrome
        // band is 2×8, so "button" rasters at 37.07 + 16 ≈ 53pt.
        // (±1 for the rasteriser's fractional-size rounding of 53.07pt)
        XCTAssertLessThanOrEqual(
            abs(CGFloat(img.w) - (UAWidgetView.measureLabel("button") + 16)), 1)
        // Chrome interior left of the label inset (x3, mid-height).
        let chrome = rgb(img, 3, 10)
        XCTAssertLessThanOrEqual(abs(chrome.0 - 0xEF), 24)
        XCTAssertLessThanOrEqual(abs(chrome.1 - 0xEF), 24)
        XCTAssertLessThanOrEqual(abs(chrome.2 - 0xEF), 24)
        // Hairline border on the top edge (mid-width, straight segment).
        let border = rgb(img, img.w / 2, 0)
        XCTAssertLessThanOrEqual(abs(border.0 - 0x76), 40)
        XCTAssertLessThanOrEqual(abs(border.1 - 0x76), 40)
        // Label ink exists: count near-black pixels over the label band
        // (single-pixel glyph sampling is AA/kerning-fragile).
        var dark = 0
        for y in 4..<18 {
            for x in 7..<(img.w - 7) {
                let m = rgb(img, x, y)
                if m.0 < 90 && m.1 < 90 && m.2 < 90 { dark += 1 }
            }
        }
        XCTAssertGreaterThanOrEqual(dark, 5, "button label ink missing")
    }

    @MainActor
    func testRangeRaster() throws {
        // Default range: the 129x21 atom box; thumb mid-travel at x≈64.
        let img = try render(UAWidgetView(spec: .init(kind: .range, fraction: 0.5)))
        XCTAssertEqual(img.w, 129); XCTAssertEqual(img.h, 21)
        // Thumb center is accent; right track end is chrome #EFEFEF.
        let thumb = rgb(img, 64, 10)
        XCTAssertLessThanOrEqual(abs(thumb.1 - 0x75), 24)
        XCTAssertLessThanOrEqual(abs(thumb.2 - 0xFF), 24)
        let track = rgb(img, 120, 10)
        XCTAssertLessThanOrEqual(abs(track.0 - 0xEF), 24)
        XCTAssertLessThanOrEqual(abs(track.1 - 0xEF), 24)
    }

    @MainActor
    func testProgressRaster() throws {
        // Half progress: the 160x16 gauge box, 8px ink centered — accent
        // left half, chrome right half at the box midline.
        let img = try render(UAWidgetView(spec: .init(kind: .progress, fraction: 0.5)))
        XCTAssertEqual(img.w, 160); XCTAssertEqual(img.h, 16)
        let fill = rgb(img, 40, 8)   // inside the accent chunk
        XCTAssertLessThanOrEqual(abs(fill.2 - 0xFF), 24)
        let track = rgb(img, 120, 8) // inside the chrome remainder
        XCTAssertLessThanOrEqual(abs(track.0 - 0xEF), 24)
        // Above the ink band (y1) the box is unpainted → the white stage.
        let stage = rgb(img, 80, 1)
        XCTAssertGreaterThan(stage.0 + stage.1 + stage.2, 700)
    }
}
