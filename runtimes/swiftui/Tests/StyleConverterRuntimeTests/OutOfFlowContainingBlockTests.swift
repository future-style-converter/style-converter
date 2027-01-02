//
//  OutOfFlowContainingBlockTests.swift
//  Wave 54 (lane L4, unit OOF-ios) — pins for OutOfFlowContainingBlock (the
//  non-transform containing-block rule table) and the three FixedHoist call
//  sites it feeds (:309 the OR, :347 the fixed strip's inset clause, :115
//  FIXED joins the static-position class). Twin of Compose
//  runtimes/compose/src/test/java/com/styleconverter/runtime/layout/
//  position/OutOfFlowContainingBlockTest.kt — same rows, same order.
//
//    P1  the rule table, on the wire shapes the converter emits;
//    P3  FixedHoist.split over VERBATIM per-test IR (three payloads inline;
//        the whole wave53-final corpus when present locally), compared with
//        the census of the UNCHANGED code executed before the rule table
//        existed: tools/titan/results/wave54-oof-layout/census-swift.base.txt.
//

import XCTest
@testable import StyleConverterRuntime

final class OutOfFlowContainingBlockTests: XCTestCase {

    // One wire property from a JSON literal (the converter's exact shapes).
    private func prop(_ type: String, _ json: String) throws -> IRProperty {
        try JSONDecoder().decode(IRProperty.self, from: Data(#"{"type":"\#(type)","data":\#(json)}"#.utf8))
    }

    // The rule table over a one-property list.
    private func est(_ type: String, _ json: String) throws -> Bool {
        OutOfFlowContainingBlock.establishes([try prop(type, json)])
    }

    // A document's composed roots (IRDocument's decoder already composes slots).
    private func roots(_ json: String) throws -> [IRComponent] {
        try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components
    }

    // MARK: - P1: the rule table

    func testP1ContainLayoutPaintStrictContentEstablish() throws {
        // css-contain-2 §3.2 / §3.4; strict and content include both.
        for k in ["PAINT", "STRICT", "CONTENT", "LAYOUT"] { XCTAssertTrue(try est("Contain", #"["\#(k)"]"#), k) }
    }

    func testP1ContainSizeInlineSizeStyleNoneDoNot() throws {
        // Neither layout nor paint containment: no containing block.
        for k in ["SIZE", "INLINE_SIZE", "STYLE", "NONE"] { XCTAssertFalse(try est("Contain", #"["\#(k)"]"#), k) }
    }

    func testP1FilterBackdropFilterAndWillChangeHintsEstablish() throws {
        // filter-effects-1 §5 / filter-effects-2 §2 / css-will-change-1 §3.
        XCTAssertTrue(try est("Filter", #"[{"fn":"invert","v":100}]"#))
        XCTAssertTrue(try est("BackdropFilter", #"[{"fn":"blur","r":{"px":10}}]"#))
        XCTAssertTrue(try est("WillChange", #"[{"type":"property-name","name":"backdrop-filter"}]"#))
        XCTAssertTrue(try est("WillChange", #"[{"type":"property-name","name":"filter"}]"#))
        XCTAssertTrue(try est("WillChange", #"[{"type":"property-name","name":"contain"}]"#))
    }

    func testP1NoneFormsAndWillChangeOpacityDoNotEstablish() throws {
        // The converter's none shapes: "none" for filter, [] for backdrop-filter.
        XCTAssertFalse(try est("Filter", #""none""#))
        XCTAssertFalse(try est("BackdropFilter", "[]"))
        // opacity creates no containing block; transform is the twin table's.
        XCTAssertFalse(try est("WillChange", #"[{"type":"property-name","name":"opacity"}]"#))
        XCTAssertFalse(try est("WillChange", #"[{"type":"property-name","name":"transform"}]"#))
    }

    func testP1PositionedEstablisherWithholdsTheClaim() throws {
        // backdrop-filter-clip-rect's container shape: ABSOLUTE + backdrop-filter.
        XCTAssertFalse(OutOfFlowContainingBlock.establishes(
            [try prop("Position", #""ABSOLUTE""#), try prop("BackdropFilter", #"[{"fn":"blur","r":{"px":10}}]"#)]))
        // FIXED is withheld too; RELATIVE still claims.
        XCTAssertFalse(OutOfFlowContainingBlock.establishes([try prop("Position", #""FIXED""#), try prop("Contain", #"["PAINT"]"#)]))
        XCTAssertTrue(OutOfFlowContainingBlock.establishes([try prop("Position", #""RELATIVE""#), try prop("Contain", #"["PAINT"]"#)]))
    }

    func testP1DeclaredInsets() throws {
        // css-position-3 §3.5.3: only all-auto insets give the static position.
        XCTAssertFalse(OutOfFlowContainingBlock.declaresAnyInset([try prop("Position", #""FIXED""#)]))
        XCTAssertFalse(OutOfFlowContainingBlock.declaresAnyInset([try prop("Top", #""auto""#)]))
        XCTAssertTrue(OutOfFlowContainingBlock.declaresAnyInset([try prop("Top", #"{"px":0}"#)]))
        // anchor-center-safe-rtl `__4-480` verbatim: unresolvable, still declared.
        XCTAssertTrue(OutOfFlowContainingBlock.declaresAnyInset([
            try prop("Top", #"{"expr":"calc(anchor(right) + 5px)"}"#),
            try prop("Right", #"{"expr":"calc(anchor(left) + 5px)"}"#)]))
    }

    // MARK: - P3: split over verbatim payloads (CI-resident)
    // tools/titan/runs/wave53-final/sections/<sec>/per-test-ir/<file>,
    // byte-identical to wave54-open (cmp).

    /// CSS2/…static-fixed-inside-abspos.json (sha1 d6cc16b49924976b00c6d6fce2f0fcd4fe48831a).
    private let staticFixedInsideAbspos = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css2__abspos__static-fixed-inside-abspos__0-015","name":"wpt__CSS2__abspos__static-fixed-inside-abspos__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css2__abspos__static-fixed-inside-abspos__1-016","name":"wpt__CSS2__abspos__static-fixed-inside-abspos__1","properties":[{"type":"Generic","data":{"propertyName":"display","rawValue":"absolute","_unmapped":true}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}]},{"id":"abspos__static-fixed-inside-abspos__1__0-017","name":"abspos__static-fixed-inside-abspos__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}},{"type":"MarginLeft","data":{"px":50}},{"type":"MarginTop","data":{"px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css2__abspos__static-fixed-inside-abspos__1-016"}},{"id":"abspos__static-fixed-inside-abspos__1__0__0-018","name":"abspos__static-fixed-inside-abspos__1__0__0","properties":[{"type":"Position","data":"FIXED"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"abspos__static-fixed-inside-abspos__1__0-017"}}]}"#

    /// filter-effects/…backdrop-filter-containing-block.json (sha1 20d48b00652c95a8cc30e30c4fee2c1d9d989282).
    private let backdropContainingBlock = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__filter-effects__backdrop-filter-containing-block__0-087","name":"wpt__filter-effects__backdrop-filter-containing-block__0","properties":[],"text":"Expected: one green square and one red square, both 200px by 200px.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__filter-effects__backdrop-filter-containing-block__1-088","name":"wpt__filter-effects__backdrop-filter-containing-block__1","properties":[{"type":"Width","data":{"type":"length","px":200}},{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]}]},{"id":"backdrop-filter-containing-block__1__0-089","name":"backdrop-filter-containing-block__1__0","properties":[{"type":"Position","data":"FIXED"},{"type":"Top","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":200}}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-containing-block__1-088"},"meta":{"role":"ws-after"}},{"id":"backdrop-filter-containing-block__1__1-090","name":"backdrop-filter-containing-block__1__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":210}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":200}}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-containing-block__1-088"}}]}"#

    /// css-position/…position-relative-003.json (sha1 456044b91e90339d84191fc455c0e961920d80e1).
    private let positionRelative003 = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__position-relative-003__0-197","name":"wpt__css-position__position-relative-003__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-position__position-relative-003__1-198","name":"wpt__css-position__position-relative-003__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"position-relative-003__1__0-199","name":"position-relative-003__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":100},{"type":"Left","data":100}],"slot":{"parent":"wpt__css-position__position-relative-003__1-198"},"meta":{"sourceTag":"span"}},{"id":"position-relative-003__1__0__0-200","name":"position-relative-003__1__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":-100}},{"type":"Left","data":{"px":-100}}],"slot":{"parent":"position-relative-003__1__0-199"},"meta":{"sourceTag":"span"}},{"id":"position-relative-003__1__0__0__0-201","name":"position-relative-003__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Position","data":"FIXED"}],"slot":{"parent":"position-relative-003__1__0__0-200"}}]}"#

    func testP3TheCarriersHoistNothing() throws {
        // M1 (all-auto fixed) and M2 (backdrop-filter): no fixed box is
        // stripped to the canvas any more; each stays in its parent's overlay.
        for doc in [staticFixedInsideAbspos, backdropContainingBlock, positionRelative003] {
            let split = FixedHoist.split(roots: try roots(doc))
            XCTAssertTrue(split.hoisted.isEmpty)
            XCTAssertEqual(split.flow.count, 2)
        }
    }

    // MARK: - P3 over the whole corpus (local-only: tools/titan/runs is gitignored)

    // One line per document, the base file's exact format.
    private func censusLine(_ name: String, _ roots: [IRComponent]) -> String {
        let split = FixedHoist.split(roots: roots)
        let statics = roots.filter { FixedHoist.rendersInFlowAsStaticPosition($0) }.map(\.id)
        var kept: [String] = []
        func walk(_ c: IRComponent, depth: Int) {
            if depth > 0 && FixedHoist.isFixed(c) { kept.append(c.id) }
            (c.children ?? []).forEach { walk($0, depth: depth + 1) }
        }
        (split.flow + split.hoisted).forEach { walk($0, depth: 0) }
        return "OOFCENSUS \(name) flow=\(split.flow.map(\.id)) hoisted=\(split.hoisted.map(\.id)) static=\(statics) keptFixed=\(kept)"
    }

    func testP3TheCorpusMovesInExactlyTheFiveOOFiosCarriers() throws {
        let fm = FileManager.default
        // The corpus run of record (CorpusRun.swift: tools/titan/corpus-run-of-record.txt); skipped only where absent.
        try CorpusRun.skipUnlessPresent()
        // Every per-test IR document, sorted by name (the base file's order).
        let files = CorpusRun.documents().sorted { $0.lastPathComponent < $1.lastPathComponent }
        let raw = try files.map { f in
            censusLine(f.lastPathComponent, try JSONDecoder().decode(IRDocument.self, from: Data(contentsOf: f)).components)
        }
        // Written beside the build products, serials kept, so a red run can be read line by line.
        try (raw.joined(separator: "\n") + "\n").write(
            to: fm.temporaryDirectory.appendingPathComponent("oof-census-swift.now.txt"), atomically: true, encoding: .utf8)
        // The base is the PRE-UNIT census, cut on wave53-final's documents. Wave 54's bakes shifted the id serials of
        // later documents (`-NNN`, a per-section counter — never a decision), so both sides are read without serials:
        // a component is still named by its tree path. Record: tools/titan/results/wave56-corpus-run/_note.md.
        let now = raw.map(CorpusRun.withoutIdSerials)
        let base = try String(contentsOf: CorpusRun.repoRoot.appendingPathComponent(
            "tools/titan/results/wave54-oof-layout/census-swift.base.txt"), encoding: .utf8)
            .split(separator: "\n").map { CorpusRun.withoutIdSerials(String($0)) }
        XCTAssertEqual(now.count, 1435)
        XCTAssertEqual(base.count, now.count)
        // The documents whose split moved, by file name.
        let moved = zip(base, now).filter { $0 != $1 }.map { $0.1.split(separator: " ")[1] }
        // Not a decision change: wave 56 re-extracted these documents (shadow trees, settled view transitions, counter spans, bidi runs):
        // their content differs from the base's, so their lines do. Checked against wave56-open's documents in
        // tools/titan/results/wave56-corpus-run/_note.md ("The closing run").
        let reExtracted: Set<String> = [
            "wpt__css-cascade__scope-shadow-sharing.json",
            "wpt__css-display__display-contents-shadow-host-whitespace.json",
            "wpt__css-lists__counter-001.json",
            "wpt__css-lists__counter-002.json",
            "wpt__css-lists__counter-003.json",
            "wpt__css-lists__counter-004.json",
            "wpt__css-position__position-absolute-root-element-flex.json",
            "wpt__css-position__position-absolute-root-element-grid.json",
            "wpt__css-position__position-fixed-root-element-flex.json",
            "wpt__css-position__position-fixed-root-element-grid.json",
            "wpt__css-tables__baseline-vertical.json",
            "wpt__css-text__hyphens__hyphens-vertical-001.json",
            "wpt__css-ui__caret-color-block-shape-text-color-001.json",
            "wpt__css-values__attr-style-sharing-2.json",
            "wpt__css-values__calc-size__calc-size-no-body-height-quirk-001.json",
            "wpt__css-view-transitions__capture-with-visibility-mixed-descendants.json",
            "wpt__css-view-transitions__class-specificity.json",
            "wpt__css-view-transitions__clip-path-larger-than-border-box-on-child-of-named-element.json",
            "wpt__css-view-transitions__column-span-during-transition-doesnt-skip.json",
            "wpt__css-view-transitions__content-with-child-with-transparent-background.json",
            "wpt__css-view-transitions__content-with-transform-old-image.json",
            "wpt__css-writing-modes__direction-propagation-body-contain-root.json",
            "wpt__css-writing-modes__inline-box-border-vlr-001.json",
        ]
        XCTAssertEqual(reExtracted.subtracting(moved.map(String.init)), [], "every re-extracted document still differs from the base")
        // Wave 57 (lane L15, U7): a nested absolute box with no containing block around it goes to the page
        // (AbsposPageHoist), as Compose already did. These documents hold one.
        let toThePage: Set<String> = [
            "wpt__CSS2__abspos__remove-block-between-inline-and-abspos.json",
            "wpt__CSS2__css21-errata__s-11-1-1b-005.json",
            "wpt__css-anchor-position__anchor-name-005.json",
            "wpt__css-anchor-position__anchor-position-005.json",
            "wpt__css-anchor-position__anchor-position-multicol-008.json",
            "wpt__css-display__display-contents-state-change-001.json",
            "wpt__css-flexbox__abspos__flexbox_absolute-atomic.json",
        ]
        XCTAssertEqual(toThePage.subtracting(moved.map(String.init)), [], "every one of them still moves")
        // Not a decision change either: wave 57 re-extracted these documents (twelve levels instead of five, joined texts,
        // view transitions with names the browser gives). On wave56-final's documents, which hold the old form, the same
        // code left all of them alone.
        let reExtracted57: Set<String> = [
            "wpt__css-color__clip-opacity-out-of-flow.json",
            "wpt__css-display__display-contents-details.json",
            "wpt__css-display__display-contents-fieldset.json",
            "wpt__css-text__boundary-shaping__boundary-shaping-001.json",
            "wpt__css-text__boundary-shaping__boundary-shaping-002.json",
            "wpt__css-text__boundary-shaping__boundary-shaping-003.json",
            "wpt__css-text__boundary-shaping__boundary-shaping-004.json",
            "wpt__css-text__boundary-shaping__boundary-shaping-005.json",
            "wpt__css-text__boundary-shaping__boundary-shaping-006.json",
            "wpt__css-text__boundary-shaping__boundary-shaping-007.json",
            "wpt__css-text__boundary-shaping__boundary-shaping-008.json",
            "wpt__css-text__boundary-shaping__boundary-shaping-010.json",
            "wpt__css-values__attr-style-sharing-1.json",
            "wpt__css-view-transitions__auto-name.json",
            "wpt__css-view-transitions__auto-name-from-id.json",
            "wpt__css-view-transitions__auto-name-from-id-shadow.json",
        ]
        XCTAssertEqual(reExtracted57.subtracting(moved.map(String.init)), [], "every one of them still differs from the base")
        // Wave 58 (lane L1, U2): `display: contents` makes no box, so `position` does nothing on it (css-display-3 §2.5):
        // the relative element of these two is no containing block any more.
        let contentsHosts: Set<String> = [
            "wpt__css-display__display-contents-oof-001.json", "wpt__css-display__display-contents-oof-002.json",
        ]
        XCTAssertEqual(contentsHosts.subtracting(moved.map(String.init)), [], "both still move")
        // Nor these: wave 58 re-extracted them (scrolled and scripted pages with their live positions, top layers).
        // On wave57-final's documents, which hold the old form, the same code left all of them alone.
        let reExtracted58: Set<String> = [
            "wpt__css-anchor-position__anchor-center-scroll-001.json",
            "wpt__css-anchor-position__anchor-fieldset-001.json",
            "wpt__css-anchor-position__anchor-scroll-chained-001.json",
            "wpt__css-anchor-position__anchor-scroll-chained-002.json",
            "wpt__css-anchor-position__anchor-scroll-chained-003.json",
            "wpt__css-anchor-position__anchor-scroll-chained-004.json",
            "wpt__css-anchor-position__anchor-scroll-chained-fallback.json",
            "wpt__css-position__overlay__author-overlay-top-layer-removal.json",
            "wpt__css-position__overlay__overlay-button-appearance.json",
            "wpt__css-position__overlay__overlay-transition-backdrop-entry.json",
            "wpt__css-position__overlay__overlay-transition-backdrop.json",
            "wpt__css-position__overlay__overlay-transition-dialog.json",
            "wpt__css-pseudo__backdrop-animate-002.json",
            "wpt__css-pseudo__first-letter-of-html-root-refcrash.json",
            "wpt__css-text-decor__text-decoration-propagation-04.json",
            "wpt__css-view-transitions__dialog-in-top-layer-during-transition-new.json",
            "wpt__css-view-transitions__dialog-in-top-layer-during-transition-old.json",
            "wpt__css-view-transitions__empty-render-target-capture.json",
            "wpt__css-view-transitions__escaped-name.json",
            "wpt__css-view-transitions__hit-test-unpainted-element.json",
            "wpt__css-view-transitions__hit-test-unrelated-element.json",
            "wpt__css-view-transitions__inline-child-with-overflow-shadow.json",
            "wpt__selectors__caret-color-visited-inheritance.json",
        ]
        XCTAssertEqual(reExtracted58.subtracting(moved.map(String.init)), [], "every one of them still differs from the base")
        // Nor this one: wave 59 re-extracted it (generated text beside a `display: contents` element is one text with runs).
        // On wave58-final's documents, which hold the old form, the same code left it alone.
        let reExtracted59: Set<String> = ["wpt__css-display__display-contents-before-after-003.json"]
        XCTAssertEqual(reExtracted59.subtracting(moved.map(String.init)), [], "it still differs from the base")
        // Nor these: wave 60 re-extracted them (`<html>` keeps its own position; a line that ends in `<br>` is one text with runs).
        // On wave59-final's documents the same code left both alone.
        let reExtracted60: Set<String> = [
            "wpt__css-view-transitions__html-becomes-fixed.json", "wpt__css-writing-modes__baseline-with-orthogonal-flow-001.json",
        ]
        XCTAssertEqual(reExtracted60.subtracting(moved.map(String.init)), [], "both still differ from the base")
        // Nor this one: wave 64 gives a hidden input no box (HTML §15.3.1), so the page has one root less.
        let hiddenInput: Set<String> = ["wpt__css-ui__appearance-auto-input-non-widget-001.json"]
        XCTAssertEqual(hiddenInput.subtracting(moved.map(String.init)), [], "it still differs from the base")
        // Nor these: wave 64 re-extracted them (a body or html that lays out its content is a box that holds it, so there is a
        // line more and the rest hangs under it). On wave63-final's documents the same code left all of them alone.
        let reExtracted64: Set<String> = [
            "wpt__CSS2__abspos__static-inside-inline-block.json",
            "wpt__CSS2__css-e-notation-test-2.json",
            "wpt__CSS2__css21-errata__s-11-1-1b-006.json",
            "wpt__css-anchor-position__anchor-center-overflow-005.json",
            "wpt__css-cascade__scope-pseudo-element.json",
            "wpt__css-color__color-layers-no-blend-mode.json",
            "wpt__css-contain__contain-body-dir-001.json",
            "wpt__css-contain__contain-body-dir-002.json",
            "wpt__css-contain__contain-body-dir-003.json",
            "wpt__css-contain__contain-body-dir-004.json",
            "wpt__css-contain__contain-body-w-m-001.json",
            "wpt__css-contain__contain-body-w-m-002.json",
            "wpt__css-contain__contain-body-w-m-003.json",
            "wpt__css-contain__contain-body-w-m-004.json",
            "wpt__css-contain__contain-html-dir-001.json",
            "wpt__css-contain__contain-html-dir-002.json",
            "wpt__css-contain__contain-html-dir-003.json",
            "wpt__css-contain__contain-html-dir-004.json",
            "wpt__css-contain__contain-html-w-m-001.json",
            "wpt__css-contain__contain-html-w-m-002.json",
            "wpt__css-contain__contain-html-w-m-003.json",
            "wpt__css-contain__contain-html-w-m-004.json",
            "wpt__css-multicol__baseline-008.json",
            "wpt__css-position__position-absolute-semi-replaced-stretch-input.json",
            "wpt__css-position__position-absolute-semi-replaced-stretch-other.json",
            "wpt__css-pseudo__first-letter-exclude-block-child-marker.json",
            "wpt__css-pseudo__first-letter-exclude-inline-child-marker.json",
            "wpt__css-pseudo__first-letter-exclude-inline-marker.json",
            "wpt__css-ui__box-sizing-007.json",
            "wpt__css-ui__box-sizing-008.json",
            "wpt__css-ui__box-sizing-009.json",
            "wpt__css-ui__box-sizing-010.json",
            "wpt__css-ui__box-sizing-011.json",
            "wpt__css-ui__box-sizing-013.json",
            "wpt__css-ui__box-sizing-014.json",
            "wpt__css-ui__box-sizing-015.json",
            "wpt__css-ui__box-sizing-016.json",
            "wpt__css-ui__box-sizing-017.json",
            "wpt__css-ui__box-sizing-018.json",
            "wpt__css-ui__box-sizing-019.json",
            "wpt__css-ui__box-sizing-020.json",
            "wpt__css-ui__box-sizing-021.json",
            "wpt__css-ui__box-sizing-022.json",
            "wpt__css-ui__box-sizing-024.json",
            "wpt__css-ui__box-sizing-025.json",
        ]
        XCTAssertEqual(reExtracted64.subtracting(moved.map(String.init)), [], "every one of them still differs from the base")
        let known = reExtracted.union(hiddenInput).union(reExtracted64).union(toThePage).union(reExtracted57).union(reExtracted58).union(reExtracted59).union(reExtracted60)
            .union(contentsHosts)
        XCTAssertEqual(moved.map(String.init).filter { !known.contains($0) }, [
            "wpt__CSS2__abspos__static-fixed-inside-abspos.json",
            "wpt__css-position__change-insets-inside-strict-containment-nested.json",
            // position-fixed-scroll-nested-fixed was here until wave 58 re-extracted it: its new form decides as the base did.
            "wpt__css-position__position-relative-003.json",
            "wpt__css-position__position-relative-004.json",
            "wpt__filter-effects__backdrop-filter-containing-block.json",
        ])
    }
}
