package com.styleconverter.runtime.effects.backdrop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntSize
import com.styleconverter.runtime.effects.EffectsFacade
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

// Wave 59 (L4) — the BACKDROP ROOT (filter-effects-2 §2.1). A backdrop filter
// sees the page only up to its nearest ancestor with a filter, an opacity, a
// mask, a clip-path or a blend mode (or a `will-change` naming one of them).
// Behind that ancestor's own paint there is nothing: transparent, not the page.
//
// In pass A such an element records its own finished content, without its own
// effects (its opacity too, see [mark]) and its own transform, into a transparent
// layer that holds what the page shows of it (BackdropRootPlace). The host turns the
// layers into pictures (captureRoots), and the backdrop elements below read that
// picture instead of the page.
//
// THIS FILE IS A TWIN of StyleEngine/effects/backdrop/BackdropRoot.swift.

/** One element that is a backdrop root, for the length of one document. */
internal class BackdropRootSlot {
    /** Snapshot state: a move after the first draw must record the layer again. */
    var windowPosition: Offset by mutableStateOf(Offset.Zero)
    var coordinates: LayoutCoordinates? = null
    var layer: GraphicsLayer? = null
    /** How [layer] lies in the element's own box; set with it. */
    var place: BackdropRootPlace? = null
    /** The captured picture, in canvas pixels; null until pass A is read. */
    var plate: ImageBitmap? = null
}

internal object BackdropRoot {

    private val WILL_CHANGE = setOf(
        "filter", "backdrop-filter", "opacity", "mask", "mask-image", "mask-border", "clip-path", "mix-blend-mode",
    )

    /**
     * Do the declarations make the element a backdrop root? A `backdrop-filter`
     * does so too in the specification; it is left out here because pass A
     * leaves the content of such an element away (no page of the corpus nests two).
     */
    fun establishes(properties: List<Pair<String, JsonElement?>>, effects: EffectsFacade.EffectsConfig): Boolean {
        val last = properties.toMap()
        val alpha = ((last["Opacity"] as? JsonObject)?.get("alpha") as? JsonPrimitive)?.contentOrNull?.toFloatOrNull()
        if (alpha != null && alpha < 1f) return true
        if (effects.filters.filters.isNotEmpty() || effects.clipPath.hasClipPath) return true
        if (effects.mask.hasMask || effects.blendMode.hasBlendMode) return true
        return (last["WillChange"] as? JsonArray).orEmpty().any {
            ((it as? JsonObject)?.get("name") as? JsonPrimitive)?.contentOrNull?.lowercase() in WILL_CHANGE
        }
    }

    /**
     * Installed INSIDE the element's own filter, clip, mask and opacity, which
     * are not part of the picture its descendants see: they are applied to the
     * finished group, filtered patches included. EffectsFacade chains it for the
     * first three; an element with an opacity gets it from ColorApplier, whose
     * group lies further in (StyleApplier passes it to one of the two).
     */
    fun mark(modifier: Modifier, coordinator: BackdropPassCoordinator): Modifier {
        val slot = BackdropRootSlot()
        return modifier
            .onGloballyPositioned { slot.coordinates = it; slot.windowPosition = it.positionInWindow() }
            .drawWithCache {
                val layer = obtainGraphicsLayer()
                onDrawWithContent {
                    val canvas = coordinator.canvasSize
                    if (coordinator.pass == BackdropPass.SAMPLE && canvas.width > 0 && canvas.height > 0) {
                        val place = placeOf(slot, coordinator, size.width.toDouble(), size.height.toDouble())
                        layer.record(size = IntSize(place.width, place.height)) {
                            scale(place.scale.toFloat(), pivot = Offset.Zero) {
                                translate(place.left.toFloat(), place.top.toFloat()) {
                                    this@onDrawWithContent.drawContent()
                                }
                            }
                        }
                        slot.layer = layer
                        slot.place = place
                        coordinator.register(slot)
                    }
                    drawContent()
                }
            }
    }

    /**
     * LIMIT, named: a transform that TransformApplier draws through a canvas matrix
     * (skew, perspective) does not show in the layout coordinates; such a root
     * counts as untransformed, and content it brings onto the page from outside is missing.
     */
    private fun placeOf(slot: BackdropRootSlot, coordinator: BackdropPassCoordinator, w: Double, h: Double): BackdropRootPlace {
        val at = slot.windowPosition - coordinator.canvasOriginInWindow
        val own = slot.coordinates?.takeIf { it.isAttached }
        val mapping = own?.let {
            val q = listOf(0.0 to 0.0, w to 0.0, 0.0 to h, w to h).flatMap { (x, y) ->
                val p = it.localToWindow(Offset(x.toFloat(), y.toFloat())) - coordinator.canvasOriginInWindow
                listOf(p.x.toDouble(), p.y.toDouble())
            }
            BackdropMapping.fromCorners(w, h, q.toDoubleArray())
        }
        return BackdropRootPlace.of(
            mapping, w, h, at.x.toDouble(), at.y.toDouble(),
            coordinator.canvasSize.width, coordinator.canvasSize.height, coordinator.framePx.toDouble(),
        )
    }

    /**
     * The nearest root above [element], or null for the canvas. Starts at the
     * parent box: an element is never its own backdrop root.
     */
    fun above(element: LayoutCoordinates, roots: List<BackdropRootSlot>): BackdropRootSlot? {
        if (roots.isEmpty()) return null
        var at: LayoutCoordinates? = element.parentLayoutCoordinates
        while (at != null) {
            roots.firstOrNull { it.plate != null && it.coordinates === at }?.let { return it }
            at = at.parentCoordinates
        }
        return null
    }
}
