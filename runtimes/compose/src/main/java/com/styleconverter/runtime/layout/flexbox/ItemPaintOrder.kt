package com.styleconverter.runtime.layout.flexbox

// Wave 60, round 9 (lane android): css-flexbox-1 §4.3 and css-grid-1, "Z-axis ordering" — `z-index` orders the items of a flex box and
// of a grid, positioned or not. Compose orders the children of one layout: an item in a box of its own (its cell) hands
// its number to that box. Twin: ItemPaintOrder.swift.

import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.placement.ItemPlacementExtractor

internal object ItemPaintOrder {
    fun of(item: IRComponent): Modifier = ItemPlacementExtractor.zIndex(item.properties)?.let { Modifier.zIndex(it.toFloat()) } ?: Modifier
}
