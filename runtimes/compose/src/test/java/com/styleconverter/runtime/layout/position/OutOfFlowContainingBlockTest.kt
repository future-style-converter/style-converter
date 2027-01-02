package com.styleconverter.runtime.layout.position

// Wave 54 (lane L4, unit OOF-android) — pins for OutOfFlowContainingBlock (the
// non-transform containing-block rule table) and for the two hoist call sites
// it feeds (CanvasRootHoist :222 OR, :340 FIXED inset clause, :389 FIXED RC1).
// Twin: runtimes/swiftui/Tests/StyleConverterRuntimeTests/
// OutOfFlowContainingBlockTests.swift — same rows, same order.
//
//   P1  the rule table, on the wire shapes the converter emits;
//   P3  the pure walks over VERBATIM per-test IR (four payloads inline for CI;
//       the whole wave53-final corpus when present locally);
//   P4  host activation flips true → false on exactly the 7 hostFlips documents.
// The corpus pin compares against the census of the UNCHANGED code, executed
// before the rule table existed and committed beside the lane note:
// tools/titan/results/wave54-oof-layout/census-compose.base.txt.

import com.styleconverter.runtime.CorpusRun
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class OutOfFlowContainingBlockTest {

    // One wire property from a JSON literal (the converter's exact shapes).
    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))

    // Decode + slot-compose exactly as the harness screen does.
    private fun roots(json: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(json))

    // The rule table over a one-property list.
    private fun est(type: String, json: String) = OutOfFlowContainingBlock.establishes(listOf(prop(type, json)))

    // ── P1: the rule table ─────────────────────────────────────────────────

    @Test fun `P1 contain layout, paint, strict and content establish`() {
        // css-contain-2 §3.2 / §3.4; strict and content include both.
        for (k in listOf("PAINT", "STRICT", "CONTENT", "LAYOUT")) assertTrue(k, est("Contain", """["$k"]"""))
    }

    @Test fun `P1 contain size, inline-size, style and none do not`() {
        // Neither layout nor paint containment: no containing block.
        for (k in listOf("SIZE", "INLINE_SIZE", "STYLE", "NONE")) assertFalse(k, est("Contain", """["$k"]"""))
    }

    @Test fun `P1 filter, backdrop-filter and their will-change hints establish`() {
        // filter-effects-1 §5 / filter-effects-2 §2 / css-will-change-1 §3.
        assertTrue(est("Filter", """[{"fn":"invert","v":100}]"""))
        assertTrue(est("BackdropFilter", """[{"fn":"blur","r":{"px":10}}]"""))
        assertTrue(est("WillChange", """[{"type":"property-name","name":"backdrop-filter"}]"""))
        assertTrue(est("WillChange", """[{"type":"property-name","name":"filter"}]"""))
        assertTrue(est("WillChange", """[{"type":"property-name","name":"contain"}]"""))
    }

    @Test fun `P1 none forms and will-change opacity do not establish`() {
        // The converter's none shapes: "none" for filter, [] for backdrop-filter.
        assertFalse(est("Filter", "\"none\""))
        assertFalse(est("BackdropFilter", "[]"))
        // opacity promotes but creates no containing block; transform is the twin table's.
        assertFalse(est("WillChange", """[{"type":"property-name","name":"opacity"}]"""))
        assertFalse(est("WillChange", """[{"type":"property-name","name":"transform"}]"""))
    }

    @Test fun `P1 a positioned establisher withholds the claim and leaves a breadcrumb`() {
        // backdrop-filter-clip-rect's container shape: ABSOLUTE + backdrop-filter.
        PropertyTracker.reset()
        val abs = listOf(prop("Position", "\"ABSOLUTE\""), prop("BackdropFilter", """[{"fn":"blur","r":{"px":10}}]"""))
        assertFalse(OutOfFlowContainingBlock.establishes(abs))
        assertTrue(PropertyTracker.isUnhandled(OutOfFlowContainingBlock.POSITIONED_ESTABLISHER_BREADCRUMB))
        // FIXED is withheld too; RELATIVE (not absolute/fixed) still claims.
        assertFalse(OutOfFlowContainingBlock.establishes(listOf(prop("Position", "\"FIXED\""), prop("Contain", """["PAINT"]"""))))
        assertTrue(OutOfFlowContainingBlock.establishes(listOf(prop("Position", "\"RELATIVE\""), prop("Contain", """["PAINT"]"""))))
    }

    @Test fun `P1 declared insets - auto and absence are not, px and unresolved expressions are`() {
        // css-position-3 §3.5.3: only all-auto insets give the static position.
        assertFalse(OutOfFlowContainingBlock.declaresAnyInset(listOf(prop("Position", "\"FIXED\""))))
        assertFalse(OutOfFlowContainingBlock.declaresAnyInset(listOf(prop("Top", "\"auto\""))))
        assertTrue(OutOfFlowContainingBlock.declaresAnyInset(listOf(prop("Top", """{"px":0}"""))))
        // anchor-center-safe-rtl `__4-480` verbatim: both insets unresolvable, still declared.
        val anchored = listOf(prop("Top", """{"expr":"calc(anchor(right) + 5px)"}"""), prop("Right", """{"expr":"calc(anchor(left) + 5px)"}"""))
        assertTrue(OutOfFlowContainingBlock.declaresAnyInset(anchored))
        assertFalse(CanvasRootHoist.hasAnyInset(anchored))
    }

    // ── P3: the pure walks on verbatim payloads (CI-resident) ──────────────
    // tools/titan/runs/wave53-final/sections/<sec>/per-test-ir/<file>, byte-
    // identical to wave54-open (cmp), minified only by the converter itself.

    /** css-contain/…contain-content-003.json (sha1 d01c3bcf6713b7e877fb9b82cb908cda5d04ff56). */
    private val containContent003 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-content-003__0-044","name":"wpt__css-contain__contain-content-003__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p"}},{"id":"wpt__css-contain__contain-content-003__1-045","name":"wpt__css-contain__contain-content-003__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Contain","data":["CONTENT"]},{"type":"Height","data":{"type":"length","px":100}}]},{"id":"contain-content-003__1__0-046","name":"contain-content-003__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":50}},{"type":"Position","data":"ABSOLUTE"},{"type":"Right","data":{"px":0}},{"type":"Top","data":{"px":0}}],"slot":{"parent":"wpt__css-contain__contain-content-003__1-045"},"meta":{"role":"ws-after"}},{"id":"contain-content-003__1__1-047","name":"contain-content-003__1__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":50}},{"type":"Position","data":"ABSOLUTE"},{"type":"Right","data":{"px":0}},{"type":"Bottom","data":{"px":0}}],"slot":{"parent":"wpt__css-contain__contain-content-003__1-045"}}]}"""

    /** CSS2/…abspos__static-fixed-inside-abspos.json (sha1 d6cc16b49924976b00c6d6fce2f0fcd4fe48831a). */
    private val staticFixedInsideAbspos = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css2__abspos__static-fixed-inside-abspos__0-015","name":"wpt__CSS2__abspos__static-fixed-inside-abspos__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css2__abspos__static-fixed-inside-abspos__1-016","name":"wpt__CSS2__abspos__static-fixed-inside-abspos__1","properties":[{"type":"Generic","data":{"propertyName":"display","rawValue":"absolute","_unmapped":true}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}]},{"id":"abspos__static-fixed-inside-abspos__1__0-017","name":"abspos__static-fixed-inside-abspos__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}},{"type":"MarginLeft","data":{"px":50}},{"type":"MarginTop","data":{"px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css2__abspos__static-fixed-inside-abspos__1-016"}},{"id":"abspos__static-fixed-inside-abspos__1__0__0-018","name":"abspos__static-fixed-inside-abspos__1__0__0","properties":[{"type":"Position","data":"FIXED"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"abspos__static-fixed-inside-abspos__1__0-017"}}]}"""

    /** filter-effects/…backdrop-filter-containing-block.json (sha1 20d48b00652c95a8cc30e30c4fee2c1d9d989282). */
    private val backdropContainingBlock = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__filter-effects__backdrop-filter-containing-block__0-087","name":"wpt__filter-effects__backdrop-filter-containing-block__0","properties":[],"text":"Expected: one green square and one red square, both 200px by 200px.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__filter-effects__backdrop-filter-containing-block__1-088","name":"wpt__filter-effects__backdrop-filter-containing-block__1","properties":[{"type":"Width","data":{"type":"length","px":200}},{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]}]},{"id":"backdrop-filter-containing-block__1__0-089","name":"backdrop-filter-containing-block__1__0","properties":[{"type":"Position","data":"FIXED"},{"type":"Top","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":200}}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-containing-block__1-088"},"meta":{"role":"ws-after"}},{"id":"backdrop-filter-containing-block__1__1-090","name":"backdrop-filter-containing-block__1__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":210}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":200}}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-containing-block__1-088"}}]}"""

    /** css-position/…position-relative-003.json (sha1 456044b91e90339d84191fc455c0e961920d80e1). */
    private val positionRelative003 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__position-relative-003__0-197","name":"wpt__css-position__position-relative-003__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-position__position-relative-003__1-198","name":"wpt__css-position__position-relative-003__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"position-relative-003__1__0-199","name":"position-relative-003__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":100},{"type":"Left","data":100}],"slot":{"parent":"wpt__css-position__position-relative-003__1-198"},"meta":{"sourceTag":"span"}},{"id":"position-relative-003__1__0__0-200","name":"position-relative-003__1__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":-100}},{"type":"Left","data":{"px":-100}}],"slot":{"parent":"position-relative-003__1__0-199"},"meta":{"sourceTag":"span"}},{"id":"position-relative-003__1__0__0__0-201","name":"position-relative-003__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Position","data":"FIXED"}],"slot":{"parent":"position-relative-003__1__0__0-200"}}]}"""

    @Test fun `P3 the carriers hoist nothing and the M2 hosts stay inactive`() {
        // M2 (contain:content, backdrop-filter) and M1 (all-auto fixed): no box
        // escapes to the canvas any more, so the host takes its identity path…
        for (doc in listOf(containContent003, backdropContainingBlock, positionRelative003)) {
            assertTrue(CanvasRootHoist.collectCanvasHoisted(roots(doc)).isEmpty())
            assertFalse(CanvasRootHoist.hostActivates(roots(doc)))
        }
        // …except static-fixed-inside-abspos, whose abspos parent is RC1 (host
        // active) and whose fixed child now rides PositionedParentFlowSlot.
        val sf = roots(staticFixedInsideAbspos)
        assertTrue(CanvasRootHoist.collectCanvasHoisted(sf).isEmpty())
        assertTrue(CanvasRootHoist.hostActivates(sf))
    }

    // ── P3 / P4 over the whole corpus (local-only: tools/titan/runs is gitignored) ──

    // One line per document: every decision the OOF unit can move (same format as the base file).
    private fun censusLine(name: String, rs: List<IRComponent>): String {
        val h = mutableListOf<String>(); val r = mutableListOf<String>(); val b = mutableListOf<String>()
        val t = mutableListOf<String>(); val s = mutableListOf<String>()
        fun walk(n: IRComponent, pos: Boolean, tf: Boolean, clip: Boolean, mc: Boolean?) {
            if (CanvasRootHoist.shouldHoistToCanvasRoot(n.properties, pos, tf, clip)) h += n.id
            if (CanvasRootHoist.rendersInFlowAsStaticPosition(n.properties, pos, tf, clip)) r += n.id
            val type = PositionExtractor.extractPositionConfig(n.properties.map { it.type to it.data }).type
            val kids = n.children.orEmpty()
            if (type == PositionType.RELATIVE || (CanvasRootHoist.establishesTransformContainingBlock(n.properties) &&
                    kids.any { ComponentRenderer.isOutOfFlowChild(it.properties) })) b += n.id
            if (ComponentRenderer.isOutOfFlowChild(n.properties) && tf) t += n.id
            kids.filter { PositionedParentFlowSlot.applies(it.properties, n.properties) }.forEach { s += it.id }
            val cp = com.styleconverter.runtime.columns.MulticolSpannerContainingBlock.childPositionedAncestor(pos, mc, n.properties)
            val ct = tf || CanvasRootHoist.establishesTransformContainingBlock(n.properties)
            val cc = clip || CanvasRootHoist.establishesUnescapableClip(n.properties)
            val cm = com.styleconverter.runtime.columns.MulticolSpannerContainingBlock.childPositionedAtMulticol(mc, cp, n.properties)
            kids.forEach { walk(it, cp, ct, cc, cm) }
        }
        rs.forEach { walk(it, false, false, false, null) }
        return "$name host=${CanvasRootHoist.hostActivates(rs)} H=$h R=$r B=$b T=$t S=$s"
    }

    @Test fun `P3 P4 the corpus moves in exactly the 9 OOF-android carriers and the host in exactly 7`() {
        // The corpus run of record (CorpusRun: tools/titan/corpus-run-of-record.txt); skipped only where it is absent.
        assumeTrue(CorpusRun.absentReason, CorpusRun.sections != null)
        val root = CorpusRun.repoRoot
        // Every per-test IR document, in the base file's order (file name).
        val files = CorpusRun.documents().sortedBy { it.name }
        // The base is the PRE-UNIT census, cut on wave53-final's documents. Wave 54's bakes shifted the id serials
        // of later documents (`-NNN`, a per-section counter — never a decision), so both sides are read without
        // serials: a component is still named by its tree path. Record: tools/titan/results/wave56-corpus-run/_note.md.
        val base = File(root, "tools/titan/results/wave54-oof-layout/census-compose.base.txt").readLines().map(CorpusRun::withoutIdSerials)
        val raw = files.map { censusLine(it.name, roots(it.readText())) }
        // Written to the build dir, serials kept, so a red run can be read (and a base re-cut) line by line.
        File(root, "runtimes/compose/build/oof-census.now.txt").writeText(raw.joinToString("\n", postfix = "\n"))
        val now = raw.map(CorpusRun::withoutIdSerials)
        assertEquals(1435, now.size)
        assertEquals(base.size, now.size)
        // Documents whose decisions moved, and those whose host turned off.
        val moved = base.indices.filter { base[it] != now[it] }.map { now[it].substringBefore(' ') }
        val hostOff = base.indices.filter { "host=true" in base[it] && "host=false" in now[it] }.map { now[it].substringBefore(' ') }
        // Not a decision change: wave 56 re-extracted these documents (shadow trees, settled view transitions, counter spans, bidi runs):
        // their content differs from the base's, so their lines do. Checked against wave56-open's documents in
        // tools/titan/results/wave56-corpus-run/_note.md ("The closing run").
        val reExtracted = setOf(
            "wpt__css-text__bidi__empty-span-001.json",
            "wpt__css-view-transitions__capture-with-visibility-mixed-descendants.json",
            "wpt__css-view-transitions__class-specificity.json",
            "wpt__css-view-transitions__clip-path-larger-than-border-box-on-child-of-named-element.json",
            "wpt__css-view-transitions__column-span-during-transition-doesnt-skip.json",
            "wpt__css-view-transitions__content-with-child-with-transparent-background.json",
            "wpt__selectors__dir-style-01a.json",
        )
        // Wave 57 (lane L15, U8): an absolute ::after is a child of its host now, so it has a line of its own.
        // (wave 58: a ::before counts the same way.) Wave 59 (lane L6): so does one that is placed by `inset`
        // (anchor-fixed-pos-descendant, its pink strip).
        val positionedPseudos = setOf(
            "wpt__css-anchor-position__anchor-fixed-pos-descendant.json",
            "wpt__css-anchor-position__anchor-name-multicol-003.json", "wpt__css-anchor-position__anchor-position-multicol-002.json",
        )
        // Wave 58 (lane L1, U2): `display: contents` makes no box, so `position` does nothing on it (css-display-3 §2.5):
        // the relative element of these two is no containing block any more.
        val contentsHosts = setOf(
            "wpt__css-display__display-contents-oof-001.json", "wpt__css-display__display-contents-oof-002.json",
        )
        // Not a decision change either: wave 57 re-extracted these documents (twelve levels instead of five, first letters
        // as spans, view transitions with names the browser gives). On wave56-final's documents, which hold the old form,
        // the same code left all of them alone.
        val reExtracted57 = setOf(
            "wpt__css-color__clip-opacity-out-of-flow.json",
            "wpt__css-pseudo__first-letter-exclude-inline-child-marker.json",
            "wpt__css-pseudo__first-letter-exclude-inline-marker.json",
            "wpt__css-view-transitions__auto-name.json",
            "wpt__css-view-transitions__auto-name-from-id.json",
            "wpt__css-view-transitions__auto-name-from-id-shadow.json",
        )
        // Nor these: wave 58 re-extracted them (scrolled and scripted pages with their live positions, top layers, `all`).
        // On wave57-final's documents, which hold the old form, the same code left all of them alone.
        val reExtracted58 = setOf(
            "wpt__CSS2__floats-clear__clear-on-parent-and-child.json",
            "wpt__css-anchor-position__anchor-center-overflow-001.json",
            "wpt__css-anchor-position__anchor-center-overflow-002.json",
            "wpt__css-anchor-position__anchor-center-overflow-003.json",
            "wpt__css-anchor-position__anchor-center-overflow-004.json",
            "wpt__css-anchor-position__anchor-center-scroll-001.json",
            "wpt__css-anchor-position__anchor-center-scroll-002.json",
            "wpt__css-anchor-position__anchor-center-scroll-003.json",
            "wpt__css-anchor-position__anchor-fieldset-001.json",
            "wpt__css-anchor-position__anchor-scope-scroll.json",
            "wpt__css-anchor-position__anchor-scroll-chained-001.json",
            "wpt__css-anchor-position__anchor-scroll-chained-002.json",
            "wpt__css-anchor-position__anchor-scroll-chained-003.json",
            "wpt__css-anchor-position__anchor-scroll-chained-004.json",
            "wpt__css-anchor-position__anchor-scroll-chained-fallback.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-1.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-2.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-3.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-4.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-5.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-6.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-image-1.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-image-2.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-image-3.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-image-4.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-image-5.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-image-6.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-local-positioning-2.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-local-positioning-3.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-local-positioning-4.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-local-positioning-5.json",
            "wpt__css-backgrounds__background-attachment-local__attachment-scroll-positioning-1.json",
            "wpt__css-cascade__all-prop-001.json",
            "wpt__css-overflow__column-style-change-triggers-relayout.json",
            "wpt__css-position__containing-block-change-scrollframe.json",
            "wpt__css-position__overlay__author-overlay-top-layer-removal.json",
            "wpt__css-position__overlay__overlay-transition-backdrop-entry.json",
            "wpt__css-position__overlay__overlay-transition-backdrop.json",
            "wpt__css-position__overlay__overlay-transition-dialog.json",
            "wpt__css-pseudo__backdrop-animate-002.json",
            "wpt__css-view-transitions__capture-with-offscreen-child-translated.json",
            "wpt__css-view-transitions__dialog-in-top-layer-during-transition-new.json",
            "wpt__css-view-transitions__dialog-in-top-layer-during-transition-old.json",
            "wpt__css-view-transitions__element-stops-grouping-after-animation.json",
            "wpt__css-view-transitions__empty-render-target-capture.json",
            "wpt__css-view-transitions__escaped-name.json",
            "wpt__css-view-transitions__hit-test-unpainted-element.json",
            "wpt__css-view-transitions__hit-test-unrelated-element.json",
            "wpt__css-view-transitions__inline-child-with-overflow-shadow.json",
            "wpt__filter-effects__backdrop-filter-edge-behavior.json",
            "wpt__selectors__caret-color-visited-inheritance.json",
        )
        // Nor these: wave 59 re-extracted them (lane L6, U2: Arabic runs that touch are one box). On wave58-final's
        // documents, which hold the old form, the same code left both alone.
        val reExtracted59 = setOf(
            "wpt__css-text__boundary-shaping__boundary-shaping-009.json",
            "wpt__css-text__boundary-shaping__boundary-shaping-010.json",
        )
        // Nor this one: wave 60 re-extracted it (`<html>` keeps its own `position: fixed`). On wave59-final's documents the
        // same code left it alone.
        val reExtracted60 = setOf("wpt__css-view-transitions__html-becomes-fixed.json")
        // Nor these: wave 64 re-extracted them (a body or html that lays out its content is a box that holds it). On wave63-final's
        // documents the same code left all of them alone. overlay-button-appearance reads as the base again.
        val reExtracted64 = setOf(
            "wpt__CSS2__css21-errata__s-11-1-1b-006.json", "wpt__css-anchor-position__anchor-center-overflow-005.json",
            "wpt__css-position__position-absolute-semi-replaced-stretch-input.json",
            "wpt__css-position__position-absolute-semi-replaced-stretch-other.json",
        )
        assertEquals("every document wave 64 re-extracted still differs", emptySet<String>(), reExtracted64 - moved.toSet())
        assertEquals("the document wave 60 re-extracted still differs", emptySet<String>(), reExtracted60 - moved.toSet())
        assertEquals("every document wave 59 re-extracted still differs", emptySet<String>(), reExtracted59 - moved.toSet())
        assertEquals("every document wave 58 re-extracted still differs", emptySet<String>(), reExtracted58 - moved.toSet())
        assertEquals("every document wave 57 re-extracted still differs", emptySet<String>(), reExtracted57 - moved.toSet())
        assertEquals("the generated boxes still count", emptySet<String>(), positionedPseudos - moved.toSet())
        assertEquals("the contents hosts still turn off", emptySet<String>(), contentsHosts - hostOff.toSet())
        assertEquals(listOf(
            "wpt__CSS2__abspos__static-fixed-inside-abspos.json",
            "wpt__css-contain__contain-content-003.json", "wpt__css-contain__contain-content-004.json",
            "wpt__css-contain__contain-content-011.json",
            "wpt__css-position__change-insets-inside-strict-containment-nested.json",
            "wpt__css-position__position-fixed-scroll-nested-fixed.json",
            "wpt__css-position__position-relative-003.json", "wpt__css-position__position-relative-004.json",
            "wpt__filter-effects__backdrop-filter-containing-block.json",
        ), moved - reExtracted - reExtracted57 - reExtracted58 - reExtracted59 - reExtracted60 - reExtracted64 - positionedPseudos - contentsHosts)
        assertEquals("every re-extracted document still differs from the base", emptySet<String>(), reExtracted - moved.toSet())
        assertEquals(moved - reExtracted - reExtracted57 - reExtracted58 - reExtracted59 - reExtracted60 - reExtracted64 - positionedPseudos - contentsHosts - setOf(
            "wpt__CSS2__abspos__static-fixed-inside-abspos.json",
            "wpt__css-position__position-fixed-scroll-nested-fixed.json",
        ), hostOff - contentsHosts - reExtracted58 - reExtracted60 - reExtracted64)
    }
}
