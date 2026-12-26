package com.styleconverter.runtime.widgets

// Wave 58 (lane L29, U7) — the grip of a resizable box.
//
// css-ui-4 §4.1: `resize` applies to scroll containers, and the browser shows
// its resizing mechanism in the bottom right corner of the padding box.
// css-anchor-position/anchor-fixed-pos-descendant (`resize: horizontal;
// overflow: hidden` on a paragraph) shows it in its reference, and both
// natives drew nothing. The picture is the one a text area has
// ([UAControlStretch.grip]). WPT capture only: on a phone nothing can be
// resized by dragging, so an app shows no handle. Twin: UAResizeGrip.swift.

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.styleconverter.runtime.borders.sides.AllBordersConfig
import com.styleconverter.runtime.borders.sides.BorderSideConfig
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors

object UAResizeGrip {

    private val DIRECTIONS = setOf("BOTH", "HORIZONTAL", "VERTICAL", "INLINE", "BLOCK")
    /** Any of these on one axis makes the box a scroll container on both
     *  (css-overflow-3 §3.1); `clip` does not. */
    private val SCROLLERS = setOf("HIDDEN", "SCROLL", "AUTO")

    /** Is this a scroll container the reader may resize? */
    fun isShown(properties: List<IRProperty>): Boolean =
        keyword(properties, "Resize") in DIRECTIONS &&
            (keyword(properties, "OverflowX") in SCROLLERS || keyword(properties, "OverflowY") in SCROLLERS)

    /** [modifier] with the grip over the content, inside the border. */
    fun draw(modifier: Modifier, borders: AllBordersConfig): Modifier = modifier.drawWithContent {
        drawContent()
        fun band(side: BorderSideConfig) = if (side.hasBorder) side.width!!.toPx() else 0f
        // The ops are in css px; the capture density makes one of them a dp.
        val right = (size.width - band(borders.end)) / density
        val bottom = (size.height - band(borders.bottom)) / density
        for (op in UAControlStretch.grip(right, bottom)) if (op is UAWidgetOp.FillRect) {
            drawRect(UAWidgets.argb(op.color), Offset(op.x * density, op.y * density),
                Size(op.w * density, op.h * density))
        }
    }

    private fun keyword(properties: List<IRProperty>, type: String): String? =
        properties.lastOrNull { it.type == type }?.data
            ?.let { ValueExtractors.extractKeyword(it)?.uppercase() }
}
