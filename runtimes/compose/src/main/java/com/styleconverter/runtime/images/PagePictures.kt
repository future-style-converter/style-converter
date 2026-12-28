package com.styleconverter.runtime.images

// Wave 60, round 3: the height of a picture on a page.
//
//  - [applied], on the composed tree: `height: 100%` counts from a parent of known height
//    (CSS 2.1 §10.5), and a picture without a height in a flex row of known height is
//    stretched into it (css-flexbox-1 §9.4 step 11). Both were drawn as high as the file.
//  - [ReplacedPageHeight], while measuring: the height that follows from the width, by the
//    file's own ratio or by `aspect-ratio` (css-sizing-4 §5.1), between `min-height` and
//    `max-height`. Compose's `aspectRatio` gives the width away when the height is limited.

import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlin.math.roundToInt

internal object PagePictures {

    fun applied(root: IRComponent): IRComponent {
        val children = root.children ?: return root
        val room = innerHeight(root)
        val stretches = room != null && isStretchingRow(root)
        val walked = children.map { child ->
            if (room != null && ReplacedImageContent.isCandidate(child)) sized(child, room, stretches) else applied(child) }
        return if (walked.indices.all { walked[it] === children[it] }) root else root.copy(children = walked)
    }

    private fun sized(picture: IRComponent, room: Double, stretches: Boolean): IRComponent {
        val declared = data(picture, "Height")
        val share = (declared as? JsonObject)?.takeIf { (it["type"] as? JsonPrimitive)?.contentOrNull == "percentage" }
            ?.let { (it["value"] as? JsonPrimitive)?.doubleOrNull }
        val isPlain = picture.properties.none { it.type.startsWith("Margin") || it.type.startsWith("Padding") || it.type.startsWith("Border") && it.type.endsWith("Width") }
        val height = when {
            share != null -> room * share / 100.0
            (declared == null || word(picture, "Height") == "AUTO") && stretches && isPlain && word(picture, "AlignSelf") in setOf(null, "AUTO", "NORMAL", "STRETCH") &&
                word(picture, "Position") !in setOf("ABSOLUTE", "FIXED") -> room
            else -> return picture
        }
        return picture.copy(properties = picture.properties.filter { it.type != "Height" } + IRProperty("Height",
            JsonObject(mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(height)))))
    }

    private fun isStretchingRow(box: IRComponent) = word(box, "Display") in setOf("FLEX", "INLINE_FLEX") &&
        word(box, "FlexDirection") in setOf(null, "ROW", "ROW_REVERSE") && word(box, "FlexWrap") in setOf(null, "NOWRAP") &&
        word(box, "AlignItems") in setOf(null, "NORMAL", "STRETCH")

    /** The height inside [box], or null when it hangs on the content or on edges counted another way. */
    internal fun innerHeight(box: IRComponent): Double? {
        val height = ((data(box, "Height") as? JsonObject)?.get("px") as? JsonPrimitive)?.doubleOrNull ?: return null
        if (word(box, "BoxSizing") != "BORDER_BOX") return height
        // css-sizing-3 §3.3: the edges are part of a border box; one in another unit is not known here.
        val edges = listOf("PaddingTop", "PaddingBottom", "BorderTopWidth", "BorderBottomWidth").mapNotNull { data(box, it) }
            .map { ((it as? JsonObject)?.get("px") as? JsonPrimitive)?.doubleOrNull ?: return null }
        return (height - edges.sum()).coerceAtLeast(0.0)
    }

    private fun data(c: IRComponent, type: String): JsonElement? = c.properties.lastOrNull { it.type == type }?.data
    private fun word(c: IRComponent, type: String) = ValueExtractors.extractKeyword(data(c, type))?.uppercase()?.replace('-', '_')

    /** Width by height of `aspect-ratio`, or null; `auto` with a ratio keeps the file's own (css-sizing-4 §5.1). */
    fun declaredRatio(properties: List<Pair<String, JsonElement?>>): Float? {
        val o = properties.lastOrNull { it.first == "AspectRatio" }?.second as? JsonObject ?: return null
        if ("auto" in o.toString().lowercase()) return null
        return (o["normalizedRatio"] as? JsonPrimitive)?.doubleOrNull?.toFloat()?.takeIf { it > 0f && it.isFinite() }
    }
}

/** As wide as it is given, as high as [ratio] says, between [least] css px and the room. */
internal data class ReplacedPageHeight(val ratio: Float, val least: Float) : LayoutModifier {

    private fun height(width: Int, density: Float) = maxOf(width / ratio, least * density).roundToInt()

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        // Without a limit there is no width to start from: as Compose's own modifier, the content's.
        if (!constraints.hasBoundedWidth) return measurable.measure(constraints).let { layout(it.width, it.height) { it.placeRelative(0, 0) } }
        val w = constraints.maxWidth
        val h = height(w, density).coerceIn(constraints.minHeight, constraints.maxHeight)
        val placeable = measurable.measure(Constraints.fixed(w, h))
        return layout(w, h) { placeable.placeRelative(0, 0) }
    }
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = measurable.maxIntrinsicWidth(height)
    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = measurable.minIntrinsicWidth(height)
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int) =
        if (width == Constraints.Infinity) measurable.maxIntrinsicHeight(width) else height(width, density)
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int) = maxIntrinsicHeight(measurable, width)
}
