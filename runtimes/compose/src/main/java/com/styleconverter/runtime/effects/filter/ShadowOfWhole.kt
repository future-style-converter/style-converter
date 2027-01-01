package com.styleconverter.runtime.effects.filter

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import com.styleconverter.runtime.color.OpacityApplier

/**
 * Wave 63: a box with a `drop-shadow()` throws one shadow as a whole, with its box-shadow and its outline
 * (filter-effects-1 §5: the list works on the finished picture of the element). `clip-path`, `opacity` and
 * `mix-blend-mode` come after it: applied to the box alone, an opacity let the box's own shadow show through it.
 * Boxes without a `drop-shadow()` keep the older order by kind, which draws the same for them.
 * Twin: engineShadowOfWhole in FilterApplier.swift.
 */
internal object ShadowOfWhole {

    /** Not beside a backdrop filter: that one reads the page through an order of its own (EffectsFacade). */
    fun holds(config: FilterConfig): Boolean =
        !config.hasBackdropFilters && config.filters.any { it is FilterFunction.DropShadow }

    /**
     * The list on the whole box, each function on what the ones before it made: the last one is the outermost modifier.
     * @param boxShadow the box-shadow of the box, which is in its picture.
     */
    fun apply(modifier: Modifier, config: FilterConfig, boxShadow: (Modifier) -> Modifier = { it }): Modifier =
        boxShadow(runs(config.filters).asReversed().fold(config.reach?.let { modifier.then(it.onBox) } ?: modifier) { chain, run ->
            when (val first = run.first()) {
                is FilterFunction.DropShadow -> DropShadowLayerNode.apply(chain, first, config.reach) { with(FilterApplier) { drawBoxShadow(first) } }
                is FilterFunction.Blur -> BlurLayerNode.apply(chain, first)
                is FilterFunction.Opacity -> OpacityApplier.applyOpacity(chain, first.amount)
                FilterFunction.None -> chain
                else -> recoloured(chain, run)
            }
        })

    /** The list in pieces: neighbours that only change colours are one matrix. */
    fun runs(filters: List<FilterFunction>): List<List<FilterFunction>> = filters.fold(emptyList()) { all, next ->
        val last = all.lastOrNull()
        if (last != null && recolours(last.first()) && recolours(next)) all.dropLast(1) + listOf(last + next) else all + listOf(listOf(next))
    }

    private fun recolours(f: FilterFunction): Boolean = when (f) {
        is FilterFunction.DropShadow, is FilterFunction.Blur, is FilterFunction.Opacity, FilterFunction.None -> false
        else -> true
    }

    /** Without bounds, unlike the group of a box alone: what is recoloured may be the shadow outside of the box. */
    private fun recoloured(modifier: Modifier, run: List<FilterFunction>): Modifier {
        val matrix = FilterApplier.generateColorMatrix(FilterConfig(filters = run)) ?: return modifier
        val all = OpacityApplier.UNBOUNDED.let { Rect(-it, -it, it, it) }
        return modifier.drawWithContent {
            drawIntoCanvas { canvas ->
                canvas.saveLayer(all, Paint().apply { colorFilter = ColorFilter.colorMatrix(matrix) })
                drawContent()
                canvas.restore()
            }
        }
    }
}
