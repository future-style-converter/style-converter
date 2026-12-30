package com.styleconverter.runtime.core.variables

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.table.TableBoxTree

/**
 * Wave 61 — is the height of a box surely `auto`? Then `height: 50%` of a child in the flow is `auto` too (CSS 2.1 §10.5).
 *
 * The layout knows only the room it is given: such a child took half of what the page had left. Everything whose height
 * can be definite without a declaration (an item of a flex or grid box, an absolute box, a table cell, a box with a
 * ratio) says no, and its children keep their percentage.
 */
internal object AutoHeightBlock {

    private val SIZES = setOf("Height", "BlockSize")
    private val DEFINITE = setOf("AspectRatio", "WritingMode", "All")
    private val DISPLAYS = setOf(null, "BLOCK", "FLOW_ROOT", "LIST_ITEM", "FLEX")

    /** @param isItem a flex or grid box above places this one. */
    fun of(box: IRComponent, properties: List<IRProperty>, isItem: Boolean): Boolean {
        fun word(type: String) = ValueExtractors.extractKeyword(properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')
        return !isItem && box._tag !in setOf("html", "body") && TableBoxTree.roleOf(box, useUaTagDefaults = true) == TableBoxTree.Role.NONE &&
            properties.none { it.type in DEFINITE || it.type in SIZES && word(it.type) != "AUTO" } &&
            word("Position") !in setOf("ABSOLUTE", "FIXED") && word("Display") in DISPLAYS
    }

    /** Is [p] a height in per cent, which is `auto` in such a box? */
    fun degrades(p: IRProperty): Boolean = p.type in SIZES && com.styleconverter.runtime.table.TableSpanGrid.percentage(p) != null
}
