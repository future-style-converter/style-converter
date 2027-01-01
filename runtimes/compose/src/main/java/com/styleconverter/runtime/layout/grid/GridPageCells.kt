package com.styleconverter.runtime.layout.grid

// Wave 60. The composing half of GridPageLayout: which grids it draws, and the box
// around every item. css-align-3 §6.1, §6.2: `normal` and `stretch` make an item with an
// `auto` size as large as its area; a picture and an item with an `auto` margin keep
// their size. Twin: GridStretchWidth on SwiftUI.

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.placement.ItemPlacement
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.ComponentRenderer.AlignContent
import com.styleconverter.runtime.core.renderer.ComponentRenderer.AlignItems
import com.styleconverter.runtime.core.renderer.ComponentRenderer.AlignSelf
import com.styleconverter.runtime.core.renderer.ComponentRenderer.JustifySelf
import com.styleconverter.runtime.core.renderer.LocalWptComposedMode
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.core.variables.LocalContainingBlock
import com.styleconverter.runtime.images.ReplacedImageContent
import com.styleconverter.runtime.layout.KnownWidth
import com.styleconverter.runtime.layout.flexbox.FlexAutoMargins
import com.styleconverter.runtime.layout.grid.GridContentDistribution.Justify
import com.styleconverter.runtime.sizing.BlockFillMaxWidth
import com.styleconverter.runtime.typography.inline.LocalWholeWords

internal object GridPageCells {

    /** The grid's values, or null where the older layout draws it. */
    @Composable
    fun page(component: IRComponent, config: ComponentRenderer.DisplayConfig, columnCount: Int, rtl: Boolean,
             place: (Int) -> List<GridRenderer.PlacedItem>): GridPage? {
        if (!LocalWptComposedMode.current || !KnownWidth.Local.current) return null
        fun data(type: String) = component.properties.lastOrNull { it.type == type }?.data
        // `none` and a grid of areas have no written columns; null: a form nobody reads here.
        fun written(type: String): GridTrackForms.Tracks? {
            val value = data(type)
            if (value == null || ValueExtractors.extractKeyword(value)?.equals("none", ignoreCase = true) == true)
                return GridTrackForms.Tracks(emptyList())
            return GridTrackForms.read(value)
        }
        fun implicit(type: String) = written(type)?.list?.ifEmpty { listOf(GridTrack.AUTO) }
        val columns = written("GridTemplateColumns") ?: return null
        val rows = written("GridTemplateRows") ?: return null
        val autoColumns = implicit("GridAutoColumns") ?: return null
        val autoRows = implicit("GridAutoRows") ?: return null
        if (rows.repeat != null) return null
        val density = LocalDensity.current.density
        fun normal(type: String) = ValueExtractors.extractKeyword(data(type))?.uppercase() in setOf(null, "NORMAL", "STRETCH")
        return GridPage(
            columns = columns, columnCount = columnCount,
            autoColumns = autoColumns,
            rows = rows.list, autoRows = autoRows,
            columnGap = config.columnGap.value * density, rowGap = config.rowGap.value * density,
            justify = GridContentDistribution.justifyOf(config.justifyContent),
            align = when (config.alignContent) {
                AlignContent.STRETCH, AlignContent.FLEX_START -> Justify.START
                AlignContent.FLEX_END -> Justify.END
                AlignContent.CENTER -> Justify.CENTER
                AlignContent.SPACE_BETWEEN -> Justify.SPACE_BETWEEN
                AlignContent.SPACE_AROUND -> Justify.SPACE_AROUND
                AlignContent.SPACE_EVENLY -> Justify.SPACE_EVENLY
            },
            stretchColumns = normal("JustifyContent"), stretchRows = normal("AlignContent"), rtl = rtl, place = place,
            rules = androidx.compose.runtime.remember(component) { com.styleconverter.runtime.columns.GridGapRules.of(component) })
    }

    /** One node per item: the area of the grid, with the item at its place in it. */
    @Composable
    fun Items(children: List<IRComponent>, claims: List<ItemPlacement>, justifyItems: JustifySelf?, alignItems: AlignItems,
              blocks: Map<Int, ContainingBlock>) {
        val around = LocalContainingBlock.current
        children.forEachIndexed { i, child ->
            val pairs = child.properties.map { it.type to it.data }
            val fixed = ReplacedImageContent.isCandidate(child)
            val justify = claims[i].justifySelf.let { if (it == JustifySelf.AUTO && justifyItems != null) justifyItems else it }
            // An `auto` margin takes the free space of the area before any alignment (css-grid-1 §10.2).
            val auto = FlexAutoMargins.ends(child, horizontal = true)
            val across = if (auto.count == 2) 0f else if (auto.start) 1f else if (auto.end) -1f else when (justify) {
                JustifySelf.CENTER -> 0f
                JustifySelf.END, JustifySelf.FLEX_END, JustifySelf.SELF_END, JustifySelf.RIGHT -> 1f
                else -> -1f
            }
            val fills = justify in setOf(JustifySelf.AUTO, JustifySelf.NORMAL, JustifySelf.STRETCH) && !fixed &&
                !KnownWidth.declares(child.properties) && auto.count == 0
            val align = claims[i].alignSelf.let { own -> if (own != AlignSelf.AUTO) own else when (alignItems) {
                AlignItems.STRETCH -> AlignSelf.STRETCH
                AlignItems.FLEX_START -> AlignSelf.FLEX_START
                AlignItems.FLEX_END -> AlignSelf.FLEX_END
                AlignItems.CENTER -> AlignSelf.CENTER
                AlignItems.BASELINE -> AlignSelf.BASELINE
            } }
            val down = when (align) { AlignSelf.CENTER -> 0f; AlignSelf.FLEX_END -> 1f; else -> -1f }
            val fillsRow = align == AlignSelf.STRETCH && !fixed && FlexAutoMargins.ends(child, horizontal = false).count == 0 &&
                child.properties.none { it.type == "Height" || it.type == "BlockSize" || it.type == "AspectRatio" }
            Box(com.styleconverter.runtime.layout.position.StickyPage.orderItem(child), contentAlignment = BiasAlignment(across, down)) {
                CompositionLocalProvider(ComponentRenderer.LocalSelfAlignmentHandled provides true, LocalWholeWords provides true,
                    LocalContainingBlock provides (blocks[i] ?: around)) {
                    ComponentRenderer.RenderComponent(child, itemModifier =
                        (if (fills) BlockFillMaxWidth.modifier(pairs).fillMaxWidth() else Modifier)
                            .then(if (fillsRow) GridAreaMaxHeight.modifier(child.properties).fillMaxHeight() else Modifier))
                }
            }
        }
    }
}
