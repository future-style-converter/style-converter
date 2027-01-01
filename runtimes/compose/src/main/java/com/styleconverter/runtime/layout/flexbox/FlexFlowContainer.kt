package com.styleconverter.runtime.layout.flexbox

// ── Wave 60 — which containers FlexFlowLayout draws ──────────────────────
//
// A flex container of the composed page whose main size the wire does not declare in
// px: those the older paths leave to a plain Row, Column or FlowRow. Refused, and
// drawn as before: text of its own beside its children (an anonymous item), a child
// that is out of the flow (OutOfFlowInLine gives it its place), a floated or
// `display: contents` child, a list that shows its markers, a vertical writing mode.

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.LocalWptComposedMode
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.images.DocumentImageRegistry
import com.styleconverter.runtime.images.ReplacedImageContent
import com.styleconverter.runtime.layout.KnownWidth
import com.styleconverter.runtime.layout.flexbox.FlexFlowItem.Align
import com.styleconverter.runtime.layout.flexbox.FlexFlowPlan.Spread
import com.styleconverter.runtime.typography.inline.LocalWholeWords
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object FlexFlowContainer {

    private fun word(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

    /** The container's values, or null when it is left to the older paths. */
    fun box(component: IRComponent, mainGap: Float, crossGap: Float): FlexFlowBox? {
        if (AnonymousLine.display(component) !in setOf("FLEX", "INLINE_FLEX")) return null
        val children = component.children.orEmpty()
        if (children.isEmpty() || !component._text.isNullOrBlank() || !component.runs.isNullOrEmpty()) return null
        if ((word(component, "WritingMode") ?: "HORIZONTAL_TB") != "HORIZONTAL_TB") return null
        if (children.any { !isItem(it) } || showsMarkers(component, children)) return null
        val direction = word(component, "FlexDirection") ?: "ROW"
        val row = !direction.startsWith("COLUMN")
        // Round 8: a row with a width in px is solved here like any other (css-flexbox-1 §9.7). Two of its forms
        // are left to the older path, which knows them: an item pulled out by a negative margin, and calc-size().
        if (row && children.any(::isPulledOrComputed) && component.properties.any {
                (it.type == "Width" || it.type == "InlineSize") && extractLength(it.data) is LengthValue.Exact }) return null
        val wrap = word(component, "FlexWrap") ?: "NOWRAP"
        // The lines of a wrapping column need a definite height.
        if (!row && wrap != "NOWRAP") return null
        return FlexFlowBox(
            row = row, reversed = direction.endsWith("REVERSE"), wraps = wrap != "NOWRAP", wrapsBackwards = wrap == "WRAP_REVERSE",
            justify = spread(word(component, "JustifyContent"), Spread.START),
            alignContent = spread(word(component, "AlignContent"), Spread.STRETCH),
            mainGap = mainGap, crossGap = crossGap)
    }

    private fun isPulledOrComputed(c: IRComponent): Boolean = c.properties.any {
        it.type.startsWith("Margin") && ((extractLength(it.data) as? LengthValue.Exact)?.px ?: 0.0) < 0 ||
            ((it.data as? JsonObject)?.get("type") as? JsonPrimitive)?.contentOrNull == "calc-size" }

    private fun isItem(c: IRComponent): Boolean = !ComponentRenderer.isOutOfFlowChild(c.properties) &&
        AnonymousLine.display(c).let { it != "NONE" && it != "CONTENTS" } && word(c, "Float").let { it == null || it == "NONE" } &&
        (word(c, "WritingMode") ?: "HORIZONTAL_TB") == "HORIZONTAL_TB" &&
        // Columns do not say how wide they want to be (css-multicol/baseline-001).
        c.properties.none { it.type == "ColumnCount" || it.type == "ColumnWidth" }

    private fun showsMarkers(component: IRComponent, children: List<IRComponent>): Boolean = children.any { c ->
        c.markerText != null || (c._tag?.lowercase() == "li" && (AnonymousLine.display(c) ?: "LIST_ITEM") == "LIST_ITEM" &&
            (word(c, "ListStyleType") ?: word(component, "ListStyleType")) != "NONE")
    }

    private fun spread(word: String?, normal: Spread): Spread = when (word) {
        "CENTER" -> Spread.CENTER
        "FLEX_END", "END", "RIGHT" -> Spread.END
        "SPACE_BETWEEN" -> Spread.BETWEEN
        "SPACE_AROUND" -> Spread.AROUND
        "SPACE_EVENLY" -> Spread.EVENLY
        "FLEX_START", "START", "LEFT" -> Spread.START
        else -> normal
    }

    fun align(word: String?): Align = when (word) {
        "CENTER" -> Align.CENTER
        "FLEX_START", "START", "SELF_START" -> Align.START
        "FLEX_END", "END", "SELF_END" -> Align.END
        "BASELINE", "FIRST_BASELINE" -> Align.BASELINE
        else -> Align.STRETCH
    }

    /** Draws [component]'s items and answers true, or draws nothing. */
    @Composable
    fun render(component: IRComponent, modifier: Modifier, columnGap: androidx.compose.ui.unit.Dp, rowGap: androidx.compose.ui.unit.Dp): Boolean {
        if (!LocalWptComposedMode.current || !KnownWidth.Local.current) return false
        val density = LocalDensity.current.density
        val row = word(component, "FlexDirection")?.startsWith("COLUMN") != true
        val across = columnGap.value * density
        val down = rowGap.value * density
        val box = remember(component, across, down) {
            box(component, if (row) across else down, if (row) down else across)
        } ?: return false
        val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
        val items = remember(component, rtl, density) {
            val align = align(word(component, "AlignItems"))
            val unbroken = word(component, "WhiteSpace")
            ComponentRenderer.sortByOrder(component.children.orEmpty()).map {
                val picture = if (ReplacedImageContent.isCandidate(it)) DocumentImageRegistry.resolve(it.attrs?.src) else null
                FlexFlowItem.of(it, box.row, align, unbroken, rtl, picture?.aspectRatio, picture?.intrinsicWidthPx?.toFloat()).scaled(density) }
        }
        FlexFlowLayout(box, items, modifier) {
            CompositionLocalProvider(ComponentRenderer.LocalSelfAlignmentHandled provides true, LocalWholeWords provides true) {
                items.forEach { item -> Box(com.styleconverter.runtime.layout.position.StickyPage.orderItem(item.component), propagateMinConstraints = true) { ComponentRenderer.RenderComponent(item.component) } }
            }
        }
        return true
    }
}
