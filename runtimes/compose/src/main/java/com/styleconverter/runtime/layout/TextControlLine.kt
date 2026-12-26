package com.styleconverter.runtime.layout

// wave-58 lane L29 (U3) — a text run and the checkbox or radio button after it
// stand on one line. Twin of SwiftUI StyleEngine/layout/TextControlLine.swift.
//
// WHY: css-ui/accent-color-parent-currentcolor is "The following checkbox
// should be red: [x]" in one <div>. A control is not text, so the paragraph
// fold (InlineRunFold) refuses it and the stacked fallback put the checkbox
// below the sentence. CSS 2.1 §9.4.2 puts both in one line box.
//
// A checkbox with its margins is no higher and no lower than the text beside
// it, so the line is as high as for a lone checkbox (UAWidgetBlockLine) and the
// text begins at its top. A wrapping flex row draws exactly that, and moves the
// control to the next line when it does not fit. Bigger controls push the text
// down (§10.8.1) and stay with the fallback, as does every host whose own style
// moves its line (LINE_TYPES).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonPrimitive

object TextControlLine {

    /** Declarations that move or restyle the line itself. */
    private val LINE_TYPES = setOf("LineHeight", "FontSize", "FontFamily", "TextAlign", "TextIndent",
        "WhiteSpace", "WhiteSpaceCollapse", "Direction", "WritingMode", "TextDecorationLine")
    private val SMALL = setOf(UAWidgetIntrinsics.Kind.CHECKBOX, UAWidgetIntrinsics.Kind.RADIO)

    /** [host] as a row of its text and its control, or the same instance. */
    fun resolve(host: IRComponent): IRComponent {
        val runs = host.runs?.takeIf { it.size == 2 } ?: return host
        val text = runs[0].text?.takeIf { it.isNotBlank() && '\n' !in it } ?: return host
        val control = host.children?.singleOrNull() ?: return host
        if (runs[1].child == null || !isSmallControl(control)) return host
        if (host.pseudos != null || !host.decorations.isNullOrEmpty() || !isPlainBlock(host)) return host
        // The space before the control is inside the line and stays (css-text-3
        // §4.1.2); at the end of the text's own box it would hang.
        val shown = if (text.endsWith(" ")) text.trimEnd() + '\u00A0' else text
        // The renderer fills the line with every box that declares no display
        // (the block-level width fill), the control too; two filled items take
        // two lines. As inline-blocks both are as wide as their content.
        val hugging = keywordOf("Display", "INLINE_BLOCK")
        val label = IRComponent(id = host.id + "#text", name = host.name + "#text", _text = shown,
            properties = listOf(hugging))
        val item = control.copy(properties = control.properties.filterNot { it.type == "Display" } + hugging)
        return host.copy(
            _text = null, runs = null, children = listOf(label, item),
            properties = host.properties.filterNot { it.type == "Display" } +
                keywordOf("Display", "FLEX") + keywordOf("FlexWrap", "WRAP") + keywordOf("AlignItems", "FLEX_START"),
        )
    }

    private fun isSmallControl(c: IRComponent): Boolean =
        c._tag?.lowercase() == "input" &&
            UAWidgetIntrinsics.kind(c._tag, c.attrs?.type, c.attrs?.multiple == true) in SMALL &&
            keyword(c, "Position") !in setOf("ABSOLUTE", "FIXED") &&
            keyword(c, "Float").let { it == null || it == "NONE" } &&
            keyword(c, "Display").let { it == null || it.startsWith("INLINE") } &&
            c.properties.none { it.type == "VerticalAlign" || it.type == "Height" }

    private fun isPlainBlock(c: IRComponent): Boolean =
        keyword(c, "Display").let { it == null || it == "BLOCK" || it == "FLOW_ROOT" } &&
            c.properties.none { it.type in LINE_TYPES }

    private fun keywordOf(type: String, value: String) = IRProperty(type, JsonPrimitive(value))

    private fun keyword(c: IRComponent, type: String): String? =
        c.properties.lastOrNull { it.type == type }?.data
            ?.let { ValueExtractors.extractKeyword(it)?.uppercase()?.replace('-', '_') }
}
