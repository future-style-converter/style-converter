// StylePageBackground.kt
// Page — wave 60: what is painted behind the blocks. Moved verbatim out of the
// test app's composed canvas. Twin: SwiftUI StylePageBackground.swift.
package com.styleconverter.runtime.page

import androidx.compose.ui.graphics.Color
import com.styleconverter.runtime.background.RootBackgroundPropagation
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.composedCanvasBackground
import com.styleconverter.runtime.core.renderer.containmentBlocksCanvasPropagation
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Resolve the composed canvas background (FIX 3, TITAN Round 4b) — the native
 * twin of the web harness's `resolveCanvasBackground`. Find the document's
 * `meta.role == 'body-root'` component (a document has one body) and read its
 * BackgroundColor through the SAME [ValueExtractors.extractColor] the renderer
 * uses, so the painted color matches what the runtime would render. When there
 * is no body-root, or it declares no background, fall back to the WPT canvas
 * default — WHITE since the corpus-v4 boundary ([WPT_CANVAS_BACKGROUND]; the
 * composed path is WPT-ONLY, so unlike the per-component canvas there is no
 * dark-stage branch here). An author body background still wins, exactly as
 * it beats the ref's zero-specificity `:where()` injection.
 *
 * Wave 15 (NATIVES-ALPHA): the extracted color is ALPHA-COMPOSITED over the
 * white canvas rather than painted verbatim — the ref's page canvas blends a
 * translucent `body{background}` source-over onto white, so `rgba(0,0,0,0)`
 * must yield WHITE (verbatim it darkened the opaque capture PNG — the iOS
 * 0.000 on background-color-transparent-animation-in-body had the same
 * verbatim bug here). The pure decision is the runtime's
 * [composedCanvasBackground] (unit-pinned in WptCanvasBackgroundTest,
 * twinned by iOS WPTCanvas.composedBackground).
 *
 * wave-27 A-RC1: the propagation is now GATED on containment. css-contain-2
 * §3.5 removes a contained root/body from css-backgrounds-3 §2.11.2's
 * propagation path, so the canvas keeps the UA white and the body-root paints
 * its own box (contain-body-bg-001..004 flooded red at ~0.62 before this).
 * The decision itself is the runtime's pure
 * [containmentBlocksCanvasPropagation] so all three canvases share one rule.
 */
internal fun resolveComposedCanvasBackground(roots: List<IRComponent>): Color {
    // A document has one body — first `body-root` wins, same as web/iOS.
    val bodyRoot = roots.firstOrNull { it.role == "body-root" }
    // Extract the body-root's own background through the SAME extractor the
    // renderer uses (null when no body-root / no declared background) …
    val bg = bodyRoot
        ?.properties?.firstOrNull { it.type == "BackgroundColor" }
        ?.data?.let { ValueExtractors.extractColor(it) }
    // … read its `Contain` leaf as the keyword list the converter emits
    // (`["LAYOUT"]`, `["STRICT"]`, `contain: none` → `["NONE"]`) …
    val contain = bodyRoot
        ?.properties?.firstOrNull { it.type == "Contain" }
        ?.data?.let { containKeywords(it) }
    // … then let the runtime's pure composed-canvas rule apply the wave-27
    // containment gate and composite the rest over the corpus-v4 white.
    return composedCanvasBackground(
        bg,
        contained = containmentBlocksCanvasPropagation(contain),
    )
}

/**
 * wave-27 A-RC1 — read a `Contain` IR leaf as its keyword list, for
 * [containmentBlocksCanvasPropagation]. Deliberately a LOCAL reader and not
 * a call into PerformanceExtractor: that extractor expands `strict`/`content`
 * into their component keywords and DROPS `none` to an empty set, both of
 * which erase the distinction this gate needs (`none` must stay visible so
 * the shared rule — not this reader — decides). Handles the two shapes the
 * wire actually carries, in the same order the applier-side reader does:
 * the normal keyword ARRAY, and a bare keyword STRING (space-separated).
 * Anything else yields null, which the gate reads as "no containment".
 */
private fun containKeywords(data: JsonElement): List<String>? = when (data) {
    // Normal emission: ContainProperty.values serialized as a string array.
    is JsonArray -> data.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
    // Defensive: a single primitive, possibly a space-separated keyword list.
    is JsonPrimitive -> data.contentOrNull?.trim()?.split(Regex("\\s+"))
    // Objects / null / anything else: not a keyword list — no containment.
    else -> null
}

/**
 * wave-53 lane L3 (item A) — the root background-IMAGE plan, or null (no
 * body-root / no image layer / contained — the SAME css-contain-2 §2 gate as
 * the colour above). A scroll layer's tile origin is the root box: the ICB
 * plus the margin this canvas owns ([resolveComposedCanvasMargin]). Rule and
 * pins: runtime RootBackgroundPropagation + ComposedCanvasRootBackgroundTest.
 */
internal fun resolveComposedCanvasRootBackground(roots: List<IRComponent>): RootBackgroundPropagation.Plan? {
    // One body per document, the same lookup as the colour resolver.
    val bodyRoot = roots.firstOrNull { it.role == "body-root" } ?: return null
    // The concrete margin sides the canvas owns (ZERO for a table-internal body).
    val margin = resolveComposedCanvasMargin(roots)
    // The colour's containment gate, read through the same local keyword reader.
    val contained = containmentBlocksCanvasPropagation(
        bodyRoot.properties.firstOrNull { it.type == "Contain" }?.data?.let { containKeywords(it) })
    return RootBackgroundPropagation.plan(bodyRoot.properties, margin.top.value, margin.left.value, contained)
}
