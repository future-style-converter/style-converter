package com.styleconverter.runtime.color

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.borders.sides.BorderSideConfig
import com.styleconverter.runtime.borders.sides.BorderSideExtractor
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * The background POSITIONING area (css-backgrounds-3 §2.5 `background-origin`).
 *
 * A background image is sized and placed against this box, then repeated outward over the
 * PAINTING area (the whole border box here). The runtime sized every image against the
 * border box, so WPT css-images/gradient-content-box drew one 280px gradient where the page
 * draws a 200px tile starting inside the padding, and background-334's `100%` image covered
 * the border band it should stop at (wave 56 lane L8 U7).
 *
 * Twin of iOS `StyleEngine/background/BackgroundOriginBox.swift`.
 */
data class BackgroundOriginBoxes(
    /** Insets of each AUTHORED `background-origin` layer from the border box. */
    val authored: List<BackgroundClipInsets>,
    /** Insets of the padding box — the initial value. */
    val paddingBox: BackgroundClipInsets,
    /** One entry per AUTHORED `background-attachment` layer: is that layer `fixed`? */
    val fixed: List<Boolean> = emptyList()
) {
    /**
     * Insets for layer [index], or null when the image keeps the whole border box.
     *
     * With no authored value the padding box applies to [raster] (url) layers only. A
     * gradient on a bordered box keeps the full-box fill it always had: that is a wider
     * change with its own carriers (css-break background-image-004/005/006,
     * gradient-button) and belongs to its own unit.
     */
    fun forLayer(index: Int, raster: Boolean): BackgroundClipInsets? {
        // §2.5: the origin has no effect on a `fixed` layer (its area is the viewport). Only
        // that layer is exempt; the attachment list cycles like every other (§2.3).
        if (fixed.isNotEmpty() && fixed[index % fixed.size]) return null
        val insets = when {
            authored.isNotEmpty() -> authored[index % authored.size]   // §2.3 lists cycle
            raster -> paddingBox
            else -> return null
        }
        return insets.takeIf { it.hasInsets }
    }
}

/** The positioning area inside one painted box: its top-left [offset] and [size], in px. */
internal data class BackgroundArea(val offset: Offset, val size: Size)

internal object BackgroundOriginBox {

    /**
     * Distance from the border box to the padding box, or to the content box when
     * [contentBox] is set. Shared with `background-clip`, which names the same boxes. A
     * side without a visible style has no border width.
     */
    fun boxInsets(properties: List<Pair<String, JsonElement?>>, contentBox: Boolean): BackgroundClipInsets {
        val sides = BorderSideExtractor.extractBorderConfig(properties)
        fun borderOf(side: BorderSideConfig): Dp = if (side.hasBorder) side.width ?: 0.dp else 0.dp
        fun paddingOf(type: String): Dp = if (!contentBox) 0.dp else
            properties.firstOrNull { it.first == type }?.second
                ?.let { ValueExtractors.extractDp(it) } ?: 0.dp
        return BackgroundClipInsets(
            top = borderOf(sides.top) + paddingOf("PaddingTop"),
            right = borderOf(sides.end) + paddingOf("PaddingRight"),
            bottom = borderOf(sides.bottom) + paddingOf("PaddingBottom"),
            left = borderOf(sides.start) + paddingOf("PaddingLeft")
        )
    }

    /** The per-layer `type` keywords of a `[{"type":"content-box"}, …]` list; empty when unset. */
    private fun layerTypes(properties: List<Pair<String, JsonElement?>>, name: String): List<String?> =
        (properties.lastOrNull { it.first == name }?.second as? JsonArray).orEmpty().map { layer ->
            ((layer as? JsonObject)?.get("type") as? JsonPrimitive)?.contentOrNull?.lowercase()
        }

    /** Read `BackgroundOrigin` and `BackgroundAttachment` plus the box's own bands. */
    fun extract(properties: List<Pair<String, JsonElement?>>): BackgroundOriginBoxes {
        val padding = boxInsets(properties, contentBox = false)
        val authored = layerTypes(properties, "BackgroundOrigin").map { type ->
            when (type) {
                "border-box" -> BackgroundClipInsets()          // zero: the whole border box
                "content-box" -> boxInsets(properties, contentBox = true)
                else -> padding                                  // padding-box, the initial value
            }
        }
        val fixed = layerTypes(properties, "BackgroundAttachment").map { it == "fixed" }
        return BackgroundOriginBoxes(authored, padding, fixed)
    }

    /** The positioning area inside a [box] px painted rectangle; null [insets] = all of it. */
    fun area(box: Size, insets: BackgroundClipInsets?, dpToPx: (Dp) -> Float): BackgroundArea {
        if (insets == null) return BackgroundArea(Offset.Zero, box)
        val left = dpToPx(insets.left)
        val top = dpToPx(insets.top)
        return BackgroundArea(
            Offset(left, top),
            // Bands wider than the box leave no area rather than a negative one.
            Size((box.width - left - dpToPx(insets.right)).coerceAtLeast(0f),
                 (box.height - top - dpToPx(insets.bottom)).coerceAtLeast(0f))
        )
    }

    /**
     * One axis of the tiling: placed against the positioning area ([inset], [area]) and
     * extended over the painted [box] (§2.4: "tiled … and extended infinitely", then
     * clipped). [anchor] is relative to the area. With the area equal to the box this is
     * [BackgroundTileMath.axisPlan] itself.
     */
    fun axisPlan(
        box: Float, inset: Float, area: Float, tile: Float, anchor: Float, mode: AxisRepeat
    ): BackgroundTileMath.AxisPlan {
        if (inset == 0f && area == box) return BackgroundTileMath.axisPlan(box, tile, anchor, mode)
        return when (mode) {
            // Neither mode depends on the area beyond its anchor: shift it and walk the box.
            AxisRepeat.NO_REPEAT, AxisRepeat.REPEAT ->
                BackgroundTileMath.axisPlan(box, tile, inset + anchor, mode)
            // The area decides the rescaled tile; that tile then repeats across the box.
            AxisRepeat.ROUND -> {
                val fitted = BackgroundTileMath.axisPlan(area, tile, anchor, mode)
                BackgroundTileMath.axisPlan(box, fitted.tileSize, inset, AxisRepeat.REPEAT)
            }
            AxisRepeat.SPACE -> {
                val fitted = BackgroundTileMath.axisPlan(area, tile, anchor, mode)
                // One tile fits: it sits at the position anchor and does not repeat.
                if (fitted.origins.size < 2)
                    return BackgroundTileMath.AxisPlan(tile, fitted.origins.map { it + inset })
                // The area decides the gap; the same pitch continues to both box edges.
                val pitch = fitted.origins[1] - fitted.origins[0]
                var x = inset
                while (x > 0f) x -= pitch
                val origins = mutableListOf<Float>()
                while (x < box) { origins.add(x); x += pitch }
                BackgroundTileMath.AxisPlan(tile, origins)
            }
        }
    }
}
