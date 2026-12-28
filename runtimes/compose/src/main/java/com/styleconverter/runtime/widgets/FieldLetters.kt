package com.styleconverter.runtime.widgets

// Wave 60, round 5 — `<input size="8">`: a text field without a width is so many letters wide,
// 20 at first (HTML §15.5.4). Blink takes the average letter of the font in whole px, half the font size
// in Arial, and adds what its widest letter is wider. Measured in Chrome from 10 to 24px with
// 10, 20 and 40 letters: 20 of them in 13.3333px are the 145px of the sheet.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.widgets.DevolvedSelect.length
import kotlin.math.floor
import kotlin.math.roundToInt

internal object FieldLetters {

    private const val SHEET_SIZE = 13.3333

    /** The number of letters its author asks for. */
    fun count(field: IRComponent): Int? = field.attrs?.size?.trim()?.toIntOrNull()?.takeIf { it > 0 }

    /** The content width of [letters] letters in type of [size] px. */
    fun width(letters: Int, size: Double): Double = letters * floor(size / 2 + 0.5) + (size * 0.4).roundToInt()

    /** The browser's [sheet] with the width of [field]. */
    fun sized(field: IRComponent, sheet: List<IRProperty>): List<IRProperty> {
        val size = StyledControl.px(field.properties, "FontSize")
        if (count(field) == null && size == null) return sheet
        val width = width(count(field) ?: 20, size ?: SHEET_SIZE)
        return sheet.map { if (it.type == "Width") IRProperty(it.type, length(width)) else it }
    }
}
