// StylePageBodyBox.kt
// Page — wave 60: the body's padding and margin, which the sheet spends round
// the flow. Moved verbatim out of the test app's composed canvas. Twin:
// SwiftUI StylePageBodyBox.swift.
package com.styleconverter.runtime.page

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.WPT_CANVAS_FRAME_DP
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * wave-24 B-RC5 — the composed canvas's resolved per-side pad. PHYSICAL
 * sides (not start/end): the WPT canvas is always LTR-framed, so naming the
 * sides left/right keeps this readable against the ref CSS and against the
 * web/iOS twins. Built by [resolveComposedCanvasPadding].
 *
 * wave-25 round 3: each side is now FRAME + AUTHOR, where the frame is the
 * unconditional image-space canvas frame ([WPT_CANVAS_FRAME_DP]) and the
 * author part is whatever the document's body-root declares (default 0).
 * See [resolveComposedCanvasPadding] for why the two stopped being the same
 * number.
 */
internal data class CanvasPadding(
    val top: Dp, val right: Dp, val bottom: Dp, val left: Dp,
) {
    /** The horizontal inset the canvas content box loses — the number the
     *  runtime's containing-block channel needs (390 − left − right = 358 at
     *  the default), replacing the old uniform `padding * 2`. */
    val horizontal: Dp get() = left + right

    companion object {
        /** The bare canvas FRAME on all four sides — what every document
         *  without a padding-declaring body-root gets. Equal to the old
         *  wave-24 default (16dp), so those captures are byte-identical;
         *  what changed is that a body-root declaring `padding: 0` no longer
         *  removes it (wave-25 round 3). */
        val DEFAULT = CanvasPadding(
            WPT_CANVAS_FRAME_DP.dp, WPT_CANVAS_FRAME_DP.dp,
            WPT_CANVAS_FRAME_DP.dp, WPT_CANVAS_FRAME_DP.dp,
        )
    }
}
/**
 * wave-52 lane L2 (M1) — the composed canvas's resolved BODY MARGIN per
 * physical side (see [resolveComposedCanvasMargin]). Split into the two
 * halves the Column can express: positive sides become extra inset beside
 * the resolved padding, negative top/left become an offset.
 */
internal data class CanvasMargin(
    val top: Dp, val right: Dp, val bottom: Dp, val left: Dp,
) {
    /** The positive part of a side — spent as Column inset (0 for a negative side). */
    private fun pos(d: Dp): Dp = if (d.value > 0f) d else 0.dp
    /** The negative part of a side — spent as an offset (0 for a positive side). */
    private fun neg(d: Dp): Dp = if (d.value < 0f) d else 0.dp
    val insetTop: Dp get() = pos(top)
    val insetRight: Dp get() = pos(right)
    val insetBottom: Dp get() = pos(bottom)
    val insetLeft: Dp get() = pos(left)
    /** Negative top/left pull the flow stack up/left without shrinking it
     *  (no corpus body carries one after the CSS 2.1 §8.3 guard:
     *  s-11-1-1b-005's −15 top sits on a table-cell body). A
     *  negative right/bottom would WIDEN the body in CSS; no corpus body
     *  declares one, and it is deliberately not emulated (kept 0). */
    val offsetX: Dp get() = neg(left)
    val offsetY: Dp get() = neg(top)
    /** The horizontal inset the body's content box loses to its margin —
     *  feeds the containing-block width beside the padding's `horizontal`. */
    val insetHorizontal: Dp get() = insetLeft + insetRight

    companion object {
        /** No body-root, or one declaring no concrete margin — every
         *  pre-wave-52 capture: byte-identical (all four sides 0). */
        val ZERO = CanvasMargin(0.dp, 0.dp, 0.dp, 0.dp)
    }
}
/**
 * wave-24 B-RC5 — the composed canvas's per-side pad, in dp. The native twin
 * of the web harness's `resolveCanvasPadding` and iOS's
 * `ComposedCaptureCanvas.resolvedPadding`.
 *
 * WHY (wave 24): capture-browser-ref.mjs used to frame every reference page
 * with a ZERO-specificity `:where(body) { padding: 16px }`. Per CSS Selectors
 * L4 §17 `:where()` contributes no specificity, so a ref declaring its OWN
 * `body { padding: 0 }` (0,0,1) WON and rendered with no body pad. This
 * canvas hardcoded 16dp, so every such test rendered at a (+16,+16) offset
 * against its ref — MEASURED as the ENTIRE divergence of
 * css-masking/clip-path-circle-007, whose test and ref both open with
 * `body, div { padding: 0; margin: 0 }`.
 *
 * WHY IT CHANGED (wave 25 round 3): at CAL-RC1 the ref pipeline stopped
 * injecting that padding entirely. The page renders at 358 wide with
 * `padding: 0` and the 16px frame is memcpy'd around the finished PNG
 * (capture-browser-ref.mjs padPngBuffer). So the two halves that wave 24
 * conflated have SPLIT:
 *   * the FRAME ([frame]) is unconditional — no author rule can
 *     cancel an image-space translation, so a `body { padding: 0 }` ref now
 *     renders its content at (+16,+16) like every other ref;
 *   * the AUTHOR body padding is an ADDITIONAL inset INSIDE that frame,
 *     defaulting to ZERO (the ref's injected value is now 0).
 * Hence each side resolves to `frame + declared`. Concretely: no declaration
 * → 16 (unchanged, so every wave-24-era capture without a body pad is
 * byte-identical); `padding: 0` → 16 (wave 24 gave 0 — that is the stale
 * calibration this round repairs); `padding: 40px` → 56.
 *
 * PER SIDE, because the cascade is per-longhand: a ref declaring only
 * `padding-left: 0` leaves the other three sides at the frame alone. Only
 * CONCRETE px are honored — the converter emits a runtime-dependent length
 * (`em`, `%`, `calc()`) with no absolute value, and this canvas has no honest
 * answer for it, so that side keeps the bare frame rather than guessing.
 *
 * @param frame the white border of the test pictures; an app's page has none.
 */
internal fun resolveComposedCanvasPadding(
    roots: List<IRComponent>,
    frame: Dp = WPT_CANVAS_FRAME_DP.dp,
): CanvasPadding {
    // Same lookup rule as resolveComposedCanvasBackground — one body per doc.
    val bodyRoot = roots.firstOrNull { it.role == "body-root" }
        ?: return CanvasPadding(frame, frame, frame, frame)
    // One reader for all four sides: find the longhand, extract it through the
    // SAME ValueExtractors.extractDp path the renderer's appliers use, and add
    // it to the frame when it resolved to a concrete Dp (null ⇒ property
    // absent OR runtime-dependent ⇒ this side keeps the bare frame).
    fun side(type: String): Dp {
        val dp = bodyRoot.properties.firstOrNull { it.type == type }
            ?.data?.let { ValueExtractors.extractDp(it) }
            ?: return frame
        // CSS 2.1 §8.4 forbids negative padding; clamp defensively so a
        // malformed IR can never pull content outside the canvas frame.
        return frame + (if (dp.value < 0f) 0.dp else dp)
    }
    return CanvasPadding(
        top    = side("PaddingTop"),
        right  = side("PaddingRight"),
        bottom = side("PaddingBottom"),
        left   = side("PaddingLeft"),
    )
}

/**
 * wave-52 lane L2 (M1) — the composed canvas's resolved BODY MARGIN, in
 * CSS px per PHYSICAL side (zero default), the twin of
 * [resolveComposedCanvasPadding] for the margin half of the body's box.
 *
 * WHY: the extractor emits html+body as ONE synthetic `body-root` whose
 * element children are SIBLINGS (extract-fixture.mjs: "a non-inherited root
 * declaration (background, margin, …) changes nothing for the children"),
 * and the three composed canvases read that root for background and PADDING
 * only — a DECLARED `body { margin-left: 200px }` never reached the flow
 * stack on any platform. The ref keeps it: capture-browser-ref.mjs injects
 * `:where(html, body) { margin: 0 }` at specificity 0, so the author's
 * `body { margin: 0 0 0 200px }` (0,0,1) wins there. css-gaps/flex/
 * flex-gap-decorations-027's whole web page sat exactly 200 px left of the
 * ref (wave51-fix web f 0.9012; natives f 0.9030/0.9085 with two more
 * defects on top). Census over the 1435 per-test IRs
 * (tools/titan/results/wave52-composed-canvas/composed-canvas.census.mjs):
 * 9 tests carry a non-zero concrete body-root margin, 8 after the §8.3
 * table-internal guard below (24 cells); `auto` / `em` leaves (11 tests)
 * stay 0.
 *
 * WHERE IT IS SPENT: on the IN-FLOW root stack only (the composed Column),
 * never on canvas-hoisted abspos/fixed roots — CSS 2.1 §10.1: a static body
 * is no containing block, those anchor at the ICB, so the margin moves only
 * in-flow content (the same lesson as CAL-RC1's padding). Positive sides add
 * to the Column's inset next to the resolved padding (margin lies outside
 * padding, but both are additive offsets on one axis, so the sum places
 * content exactly where Chrome does); a NEGATIVE top/left rides an offset
 * (padding cannot pull content UP). Vertical: the ref's body is a
 * `display: flow-root` BFC, so the declared margin REPLACES today's
 * collapse of the body-root box's own margins into the root-stack fold —
 * which is why [withCanvasOwnedBodyMargin] strips the sides the canvas owns
 * from that box (one owner, never applied twice). CSS 2.1 §8.3: a
 * table-internal body (`display: table-cell`, s-11-1-1b-005) has no used
 * margin at all → ZERO. Only CONCRETE px are honoured — `auto`, `em`, `%`,
 * `calc()` have no absolute value here and keep 0 (documented contract, not
 * a silent fallthrough). Twins: web `resolveCanvasMargin`, iOS
 * `ComposedCaptureCanvas.resolvedMargin`; JVM pins in ComposedCanvasMarginTest.
 */
internal fun resolveComposedCanvasMargin(roots: List<IRComponent>): CanvasMargin {
    // Same lookup rule as the background/padding resolvers — one body per doc.
    val bodyRoot = roots.firstOrNull { it.role == "body-root" }
        ?: return CanvasMargin.ZERO
    // CSS 2.1 §8.3 "Applies to: all elements except elements with table
    // display types other than table-caption, table and inline-table".
    if (bodyMarginDoesNotApply(bodyRoot)) return CanvasMargin.ZERO
    // One reader for all four sides (see bodyMarginLeafPx); absent or
    // runtime-dependent ⇒ 0 for that side.
    fun side(type: String): Dp = bodyMarginLeafPx(bodyRoot, type)?.dp ?: 0.dp
    return CanvasMargin(
        top    = side("MarginTop"),
        right  = side("MarginRight"),
        bottom = side("MarginBottom"),
        left   = side("MarginLeft"),
    )
}

/** The four physical body-margin longhands the composed canvas owns. */
private val CANVAS_MARGIN_TYPES = listOf("MarginTop", "MarginRight", "MarginBottom", "MarginLeft")

/** css-display-3 table-internal boxes — CSS 2.1 §8.3: margins do not apply. */
private val TABLE_INTERNAL_DISPLAYS = setOf(
    "TABLE_CELL", "TABLE_ROW", "TABLE_ROW_GROUP", "TABLE_HEADER_GROUP",
    "TABLE_FOOTER_GROUP", "TABLE_COLUMN", "TABLE_COLUMN_GROUP",
)

/** True when the body-root's `Display` enum leaf is table-internal (§8.3). */
private fun bodyMarginDoesNotApply(bodyRoot: IRComponent): Boolean =
    (bodyRoot.properties.firstOrNull { it.type == "Display" }?.data as? JsonPrimitive)
        ?.contentOrNull?.uppercase() in TABLE_INTERNAL_DISPLAYS

/**
 * The raw ABSOLUTE-px leaf of one body-root margin longhand: the two shapes
 * the wire carries — top-level `{"px": N}` and the typed-wrapper
 * `{"original": {"px": N}}` — read directly, the way the iOS twin reads
 * them. Deliberately NOT ValueExtractors.extractDp: that reader resolves
 * `em` at a fixed 16 px/em, which would make Android alone move the four
 * em-margin bodies (first-letter-exclude-*, inline-box-border-vlr) that web
 * and iOS keep at 0 — the three resolvers must agree. Null for anything
 * else (`auto`, `em`, `%`, `calc`). Negative values are kept: CSS allows
 * negative margins; §8.4 forbids only negative padding.
 */
private fun bodyMarginLeafPx(bodyRoot: IRComponent, type: String): Double? {
    // The first declaration of that longhand, as a JSON object leaf.
    val d = bodyRoot.properties.firstOrNull { it.type == type }?.data
        as? kotlinx.serialization.json.JsonObject ?: return null
    // `{px:N}` first, then the wrapped `{original:{px:N}}`.
    return (d["px"] as? JsonPrimitive)?.doubleOrNull
        ?: ((d["original"] as? kotlinx.serialization.json.JsonObject)?.get("px") as? JsonPrimitive)
            ?.doubleOrNull
}

/**
 * wave-52 lane L2 (M1) — ONE OWNER for the body margin. The body-root
 * component ALSO renders as the first composed root, and its declared block
 * margins fed the root-stack fold (stripped from the box, emitted as gap
 * Spacers) — so once the Column carries the margin, leaving them on that
 * root would apply it TWICE (collapsed-border-*-rtl-overflow: the fold's
 * 60 + 60 already put the table at 136 where the ref has 76; the Column's
 * 60 on top would make it 196). Returns [roots] with exactly the sides
 * [resolveComposedCanvasMargin] resolved (concrete px leaves) removed from
 * the body-root; `auto`/`em` sides stay on the box (never the canvas's).
 * Identity — the SAME list instance — when the canvas owns no margin, so
 * every other document composes the exact objects it always did.
 */
internal fun withCanvasOwnedBodyMargin(roots: List<IRComponent>, margin: CanvasMargin): List<IRComponent> {
    // No margin owned ⇒ untouched list (byte-identical captures).
    if (margin == CanvasMargin.ZERO) return roots
    return roots.map { root ->
        // Only the synthetic html+body bag is rewritten.
        if (root.role != "body-root") return@map root
        // The longhands the resolver read (a concrete px leaf on that side).
        val owned = CANVAS_MARGIN_TYPES.filter { bodyMarginLeafPx(root, it) != null }.toSet()
        // A data-class copy minus those declarations; id/meta ride verbatim,
        // so every id-keyed channel (hoist band suppression …) is unchanged.
        root.copy(properties = root.properties.filterNot { it.type in owned })
    }
}
