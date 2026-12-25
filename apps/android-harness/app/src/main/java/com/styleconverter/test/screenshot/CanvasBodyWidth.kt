// Wave 57 lane L7 (U1-body-width) — a declared px `width` on the BODY sizes
// the box its top-level blocks are laid out in. The extractor emits html+body
// as one synthetic `body-root` whose element children are SIBLING roots, so
// `html, body { width: 300px }` sized only that empty box and every real block
// filled the 358px page (css-break/block-max-height-001 and its seven sisters:
// columns of 108px where the reference has 84px).
//
// The rule is the web harness's `resolveCanvasBodyWidth` (CanvasBodyWidth.ts)
// unchanged; the SwiftUI twin is UABlockMargin.canvasBodyWidth.
package com.styleconverter.test.screenshot

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * The CONTENT width in CSS px that the body's declared `width` gives its
 * children, or null when the canvas keeps the page width:
 *  - no body-root, or no concrete px `Width` on it (`max-width` never narrows
 *    a box by itself and is not read);
 *  - the body-root has children of its own: they already live inside its own
 *    sized box;
 *  - the body is a table box, which CSS 2.1 §17.5.2 sizes itself.
 */
internal fun resolveComposedCanvasBodyWidthPx(roots: List<IRComponent>): Float? {
    // Same lookup rule as every canvas resolver — a document has one body.
    val body = roots.firstOrNull { it.role == "body-root" } ?: return null
    if (!body.children.isNullOrEmpty()) return null
    val width = lastPx(body, "Width") ?: return null
    // Every table display contains the word, table parts included.
    if (lastKeyword(body, "Display").contains("TABLE")) return null
    // An author `content-box` beats the reference's zero-specificity
    // `:where(body) { box-sizing: border-box }` and keeps the full value.
    if (lastKeyword(body, "BoxSizing").contains("CONTENT")) return width.toFloat()
    // Otherwise the padding, which the canvas spends outside this width, comes
    // out of it (css-sizing-3 §3; CSS 2.1 §8.4: padding is never negative).
    val left = maxOf(0.0, lastPx(body, "PaddingLeft") ?: 0.0)
    val right = maxOf(0.0, lastPx(body, "PaddingRight") ?: 0.0)
    return maxOf(0.0, width - left - right).toFloat()
}

/**
 * Lays the content out in [widthPx] at the start edge, whatever the page
 * offers: a CSS width does not shrink to its container. The empty modifier
 * for a document without a usable body width.
 */
internal fun Modifier.canvasBodyWidth(widthPx: Float?): Modifier =
    if (widthPx == null) this
    else this.wrapContentWidth(Alignment.Start, unbounded = true).width(widthPx.dp)

/**
 * The px of the LAST declaration of one longhand (the cascade's winner):
 * `{px:N}` or the wrapped `{original:{px:N}}`; null for everything the canvas
 * cannot resolve by itself (`auto`, `%`, `em`, keywords).
 */
private fun lastPx(body: IRComponent, type: String): Double? {
    val data = body.properties.lastOrNull { it.type == type }?.data as? JsonObject ?: return null
    return (data["px"] as? JsonPrimitive)?.doubleOrNull
        ?: ((data["original"] as? JsonObject)?.get("px") as? JsonPrimitive)?.doubleOrNull
}

/** The upper-case keyword of the last declaration, or "" when absent. */
private fun lastKeyword(body: IRComponent, type: String): String =
    (body.properties.lastOrNull { it.type == type }?.data as? JsonPrimitive)
        ?.contentOrNull?.uppercase().orEmpty()
