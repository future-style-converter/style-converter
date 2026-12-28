package com.styleconverter.runtime.widgets

// Wave 60, round 8 (lane android): css-color-adjust-1 §2.2 — under `color-scheme: dark` the browser draws its own controls
// dark. The property is inherited: StyledControl hands it to the controls. A list that also has `light` stays light, as the
// page itself is. Twin: DarkControls.swift.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

internal object DarkControls {

    /** Is the used scheme of a box with [properties] dark? Null when it says nothing and inherits. */
    fun isDark(properties: List<IRProperty>): Boolean? {
        val data = properties.lastOrNull { it.type == "ColorScheme" }?.data ?: return null
        val words = ((data as? JsonArray) ?: listOf(data)).mapNotNull { ValueExtractors.extractKeyword(it)?.uppercase() }
        return "DARK" in words && "LIGHT" !in words
    }

    val MARK = IRProperty("ColorScheme", JsonArray(listOf(JsonPrimitive("DARK"))))

    /** Chrome's dark colour for one that its light controls are painted in; any other stays. */
    fun ink(color: Long): Long = when (color) {
        UAWidgetsGeometry.WHITE -> 0xFF3B3B3BL
        UAWidgetsGeometry.CHROME -> 0xFF6B6B6BL
        UAWidgetsGeometry.BORDER -> 0xFF858585L
        UAWidgetsGeometry.BLACK -> UAWidgetsGeometry.WHITE
        UAWidgetsGeometry.ACCENT -> 0xFF99C8FFL
        else -> color
    }

    /** The same in a bar: the track of a range or a progress is as dark as a field, not as light as a button. */
    fun barInk(color: Long): Long = when (color) {
        UAWidgetsGeometry.CHROME -> ink(UAWidgetsGeometry.WHITE)
        UAControlStretch.EDGE -> ink(UAWidgetsGeometry.BORDER)
        else -> ink(color)
    }

    /** The tags whose look follows the scheme around them. */
    val FOLLOWERS = setOf("button", "input", "textarea", "select", "progress")

    /** The browser's sheet for a control (StyledControl) in the same colours; its grays are written as shares of one. */
    fun sheet(sheet: List<IRProperty>): List<IRProperty> = sheet.map { p ->
        val gray = if (!p.type.endsWith("Color")) null else ValueExtractors.extractColor(p.data)?.takeIf { it.red == it.green && it.green == it.blue }
        if (gray == null) p else IRProperty(p.type, DevolvedSelect.gray((ink(0xFF000000L or (level(gray.red) * 0x010101L)) and 0xFF) / 255.0))
    }

    private fun level(share: Float) = Math.round(share * 255).toLong()
}
