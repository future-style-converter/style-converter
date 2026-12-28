package com.styleconverter.runtime.widgets

// ── Wave 60 (U14, styled-controls-keep-native-look) ──────────────────────
//
// css-ui-4 §7.2: a button, a text field, a drop-down or a text area whose author sets a
// background or a border loses its native look. It is then an ordinary box in the
// author's colours and font, with its label centred (button) or its value or its
// placeholder inside. The runtime drew the gray native control inside that box.
//
// A rewrite of the composed tree: the control becomes a plain box with one text, and
// what the browser's own sheet declares for it is written out where the author does not
// declare it. `appearance: none` keeps its own rules (DevolvedSelect,
// DevolvedTextField). A control without a background or border stays native; with a size, a
// padding, `rows` or `disabled` it is a box in the native frame (NativeFrame).
//
// Twin: StyleEngine/widgets/StyledControl.swift on SwiftUI.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.widgets.DevolvedSelect.gray
import com.styleconverter.runtime.widgets.DevolvedSelect.length
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

internal object StyledControl {

    internal val FIELD_TYPES = setOf("", "text", "search", "number", "email", "tel", "url", "password")
    private val CONTROLS = setOf("button", "input", "textarea", "select")
    internal val SIDES = listOf("Top", "Right", "Bottom", "Left")

    fun applied(root: IRComponent): IRComponent = applied(root, false)

    /** [inherited]: is the scheme around [root] dark (DarkControls)? */
    private fun applied(root: IRComponent, inherited: Boolean): IRComponent {
        val dark = DarkControls.isDark(root.properties) ?: inherited
        val out = resolve(root)?.let { ButtonContent.fitted(it, root, null) } ?: root
        val before = out.children ?: return out
        val after = before.map { given ->
            val child = withoutGround(if (dark && given._tag?.lowercase() in DarkControls.FOLLOWERS && DarkControls.isDark(given.properties) == null)
                given.copy(properties = given.properties + DarkControls.MARK) else given)
            resolve(child, ControlAsItem.of(child, root))?.let { ButtonContent.fitted(it, child, root) } ?: applied(child, dark) }
        return if (after.indices.all { after[it] === before[it] }) out else out.copy(children = after)
    }

    /** A range with its look paints no background, though its sheet names one: it stood as a plate behind the bar on any ground but white. */
    private fun withoutGround(c: IRComponent): IRComponent =
        if (c._tag?.lowercase() != "input" || c.attrs?.type?.lowercase() != "range" || !UAWidgetsResolve.appearanceIsNative(c.properties) ||
            c.properties.none { it.type == "BackgroundColor" }) c
        else c.copy(properties = c.properties.filterNot { it.type == "BackgroundColor" })

    /** [control] as an ordinary box, or null when it keeps its look (or is no control). */
    fun resolve(control: IRComponent, place: ControlAsItem = ControlAsItem.NONE): IRComponent? {
        val tag = control._tag?.lowercase() ?: return null
        val type = control.attrs?.type?.lowercase() ?: ""
        if (tag !in CONTROLS) return null
        // `display: contents` has no box to style.
        val plain = NativeFrame.without(control)
        if (tag == "input" && type in setOf("checkbox", "radio") && !UAWidgetsResolve.appearanceIsNative(control.properties))
            return bareChoice(control, type).takeIf { it.properties.size > control.properties.size }
        // `appearance: none` with a font of its own (`font: inherit`, the usual reset): the older readers know the browser's font only.
        val bare = !UAWidgetsResolve.appearanceIsNative(control.properties)
        val styled = bare || isStyled(plain.properties)
        if (!styled && !NativeFrame.needsBox(plain, tag, type) && !place.needsBox(control, tag, type) || AnonymousLine.display(control) in setOf("CONTENTS", "NONE") ||
            bare && !bareNeedsBox(control, tag, type) ||
            // `all: revert` takes the author's look back (css-cascade-4 §3.2).
            control.properties.any { it.type == "All" } ||
            // A button with its whole computed style on the wire has its own reader.
            UAButtonBox.resolve(control) !== control) return null
        fun placed(box: IRComponent?) = box?.let { place.stretched(it, control) }
        if (!styled) return placed(NativeFrame.drawn(when (tag) {
            "button" -> ButtonContent.centred(box(plain, plain._text, plain.children, NativeFrame.BUTTON, 1))
            "textarea" -> area(plain, NativeFrame.AREA)
            // Groups of options and an empty list keep the painted replica.
            "select" -> dropDown(plain, NativeFrame.SELECT) ?: return null
            else -> if (NativeFrame.isPush(tag, type)) ButtonContent.centred(box(plain, label(plain, type), null, NativeFrame.BUTTON, 1)) else field(plain, value(plain, type), FieldLetters.sized(plain, NativeFrame.FIELD), 1)
        }, control))
        return placed(when {
            tag == "button" -> ButtonContent.centred(box(control, control._text, control.children, BUTTON_SHEET, 1))
            NativeFrame.isPush(tag, type) -> ButtonContent.centred(box(control, label(control, type), null, BUTTON_SHEET, 1))
            // Chrome draws these two natively whatever ground, border or padding they declare.
            tag == "input" && type in setOf("checkbox", "radio") -> control.copy(properties = control.properties.filter { p ->
                listOf("Background", "Border", "Padding", "BoxShadow").none { p.type.startsWith(it) } })
            tag == "input" && type in FIELD_TYPES -> field(control, value(control, type), FieldLetters.sized(control, FIELD_SHEET), 1)
            tag == "textarea" -> area(control, AREA_SHEET)
            tag == "select" && !DevolvedSelect.isList(control.attrs) -> dropDown(control, SELECT_SHEET)
            else -> null
        })
    }

    /**
     * `appearance: none` leaves an empty box, but the browser's sheet still counts its border in its size and keeps its
     * margins (HTML Rendering §15.5.1: a check box and a radio button are `box-sizing: border-box`; Chrome: 3px 3px 3px 4px).
     */
    private fun bareChoice(control: IRComponent, type: String): IRComponent {
        val said = control.properties
        val sized = if (said.any { it.type == "BoxSizing" }) emptyList() else listOf(IRProperty("BoxSizing", JsonPrimitive("BORDER_BOX")))
        val margins = if (said.any { it.type.startsWith("Margin") }) emptyList() else SIDES.map { side ->
            IRProperty("Margin$side", length(if (side != "Left") 3.0 else if (type == "radio") 5.0 else 4.0)) }
        return control.copy(properties = said + sized + margins)
    }

    /** The controls with `appearance: none` that DevolvedTextField and DevolvedSelect leave alone; a button has its own path. */
    private fun bareNeedsBox(c: IRComponent, tag: String, type: String): Boolean = when (tag) {
        "input" -> type in FIELD_TYPES && (c.attrs?.size != null || DevolvedTextField.ownFont(c))
        "textarea" -> true
        "select" -> !DevolvedSelect.isList(c.attrs) && DevolvedSelect.hasOwnFontOrSize(c)
        else -> false
    }

    /** The author's own background or border (`border: 0` counts). */
    private fun isStyled(properties: List<IRProperty>): Boolean = properties.any { p ->
        p.type == "BackgroundColor" || p.type == "BackgroundImage" ||
            (p.type.startsWith("Border") && (p.type.endsWith("Width") || p.type.endsWith("Style")))
    }

    /** `field-sizing: content` (css-ui-4 §4.1): the control is as large as what it shows. */
    internal fun isContentSized(c: IRComponent): Boolean =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == "FieldSizing" }?.data)?.uppercase() == "CONTENT"

    private fun label(push: IRComponent, type: String): String? =
        push.attrs?.value ?: when (type) { "submit" -> "Submit"; "reset" -> "Reset"; else -> null }

    private fun value(input: IRComponent, type: String): String? {
        val value = (input.attrs?.value ?: input._text)?.takeIf { it.isNotEmpty() } ?: return null
        return if (type == "password") "\u2022".repeat(value.length) else value
    }

    /** A text field: its value, or the placeholder in its own colour, or an empty line. [rows]: a text area is so many lines high. */
    private fun field(c: IRComponent, value: String?, sheet: List<IRProperty>, lines: Int, rows: Int = 1): IRComponent {
        // Lines that the text does not fill; a last one that is empty has no height without a letter.
        fun filled(text: String) = if (rows <= 1) text else
            text + "\n".repeat((rows - 1 - text.count { it == '\n' }).coerceAtLeast(0)) + (if (text.count { it == '\n' } < rows - 1) "\u00A0" else "")
        if (!value.isNullOrEmpty()) return box(c, filled(value), null, sheet, lines)
        val hint = c.attrs?.placeholder?.takeIf { it.isNotEmpty() } ?: return box(c, filled("\u00A0"), null, sheet, lines)
        return box(c, filled(hint), null, sheet, lines, ink = hintColour(c))
    }

    /** `::placeholder { color: darkgray }`, #757575 in Chrome, or what the page set for it. */
    private fun hintColour(c: IRComponent): JsonElement {
        val own = c.attrs?.placeholderColor ?: return gray(117.0 / 255)
        val ink = com.styleconverter.runtime.core.variables.CssVariableResolver.parseColorValue(own) ?: return gray(117.0 / 255)
            .also { PropertyTracker.markUnhandled("styled-control:placeholder-colour") }
        return JsonObject(mapOf("srgb" to JsonObject(mapOf("r" to JsonPrimitive(ink.red.toDouble()), "g" to JsonPrimitive(ink.green.toDouble()),
            "b" to JsonPrimitive(ink.blue.toDouble()), "a" to JsonPrimitive(ink.alpha.toDouble())))))
    }

    /** `rows` lines and `cols` letters (HTML §4.10.11, initially 2 and 20): the letters of the browser's own face, and a scroll bar. */
    private fun area(c: IRComponent, sheet: List<IRProperty>): IRComponent {
        fun count(s: String?, initial: Int) = s?.trim()?.toIntOrNull()?.takeIf { it > 0 } ?: initial
        // Neither `rows` nor `cols` count then.
        if (isContentSized(c)) return field(c, c._text, sheet, 2)
        val own = c.properties.any { it.type == "FontFamily" && !isMono(it.data) }
        val size = px(c.properties, "FontSize") ?: 13.3333
        // Average letter of the monospaced face and of Arial, as Blink counts them.
        val width = count(c.attrs?.cols, 20) * size * (if (own) 0.55 else 0.6016) + SCROLL_BAR
        val rows = count(c.attrs?.rows, 2)
        return field(c, c._text, sheet.map { if (it.type == "Width") IRProperty("Width", length(width)) else it } +
            listOfNotNull(areaHeight(c, rows)?.let { IRProperty("Height", length(it)) }), 2, rows)
    }

    /** A text area is as high as its rows, however long its value; null while its lines have no height of their own. */
    private fun areaHeight(c: IRComponent, rows: Int): Double? {
        if (c.properties.any { it.type == "Height" || it.type == "BlockSize" }) return null
        val said = c.properties.lastOrNull { it.type == "LineHeight" }?.data as? JsonObject ?: return null
        val line = (said["px"] as? JsonPrimitive)?.doubleOrNull ?: ((said["original"] as? JsonObject)?.get("px") as? JsonPrimitive)?.doubleOrNull
            ?: (said["multiplier"] as? JsonPrimitive)?.doubleOrNull?.let { it * (px(c.properties, "FontSize") ?: 13.3333) } ?: return null
        val content = word(c.properties.lastOrNull { it.type == "BoxSizing" }?.data)?.uppercase()?.replace('-', '_') != "BORDER_BOX"
        val sides = listOf("PaddingTop", "PaddingBottom", "BorderTopWidth", "BorderBottomWidth")
        return line * rows + if (content) 0.0 else sides.sumOf { px(c.properties, it) ?: if (it.startsWith("P")) 2.0 else 1.0 }
    }

    private fun isMono(family: JsonElement): Boolean = "monospace" in family.toString().lowercase()

    /** The selected option as the text, and the arrow behind it (SelectArrow). */
    private fun dropDown(select: IRComponent, sheet: List<IRProperty>): IRComponent? {
        val options = select.children.orEmpty()
        if (options.isEmpty() || options.any { it._tag?.lowercase() != "option" }) return null
        val shown = options.firstOrNull { it.attrs?.selected == true } ?: options[0]
        // Without the native look there is no arrow, and no room for one (css-ui-4 §7.2).
        if (!UAWidgetsResolve.appearanceIsNative(select.properties)) return box(select, shown._text.orEmpty().trim(), null, sheet, 1, hugs = true)
        val drawn = SelectArrow.lined(box(select, shown._text.orEmpty().trim(), null, sheet, 1, hugs = true))
        // Blink's own room for the text and the arrow, inside the padding.
        val roomy = drawn.properties.map { p -> when (p.type) {
            "PaddingLeft" -> IRProperty(p.type, length((px(drawn.properties, p.type) ?: 0.0) + SelectArrow.BEFORE))
            "PaddingRight" -> IRProperty(p.type, length((px(drawn.properties, p.type) ?: 0.0) + SelectArrow.ROOM))
            else -> p } }
        return drawn.copy(properties = roomy + SelectArrow.mark((if (isContentSized(select)) listOf(shown) else options).map { it._text.orEmpty().trim() }))
    }

    private fun box(c: IRComponent, text: String?, children: List<IRComponent>?, light: List<IRProperty>, lines: Int,
                    ink: JsonElement? = null, hugs: Boolean = false): IRComponent {
        val sheet = if (DarkControls.isDark(c.properties) == true) DarkControls.sheet(light) else light
        // `font: inherit` and the like: the plain box inherits by itself.
        var own = c.properties.filterNot(::isInherit)
        // The hint has one colour, whoever set the control's.
        if (ink != null) own = own.filter { it.type != "Color" } + IRProperty("Color", ink)
        val declared = c.properties.mapTo(HashSet(), ::declaredName)
        var ua = (if (c.attrs?.disabled == true) NativeFrame.dimmed(sheet, c._tag) else sheet).filter { it.type !in declared && !(ink != null && it.type == "Color") &&
            // `background: none` resets the colour too (css-backgrounds-3 §2.10); the wire keeps only the image.
            !(it.type == "BackgroundColor" && "BackgroundImage" in declared) }
        // An item with a flex basis takes its width from the row (css-flexbox-1 §7.2.3).
        // `field-sizing: content` (css-ui-4 §4.1): the field is as wide as what it holds.
        val contentSized = isContentSized(c)
        if (hugs || contentSized || "FlexBasis" in declared) ua = ua.filter { it.type != "Width" }
        if (hugs) ua = ua.map { if (it.type == "BoxSizing") IRProperty(it.type, JsonPrimitive("BORDER_BOX")) else it }
        // `border: 0` declares a width alone.
        ua = ua.filterNot { p -> SIDES.any { p.type == "Border${it}Style" && px(c.properties, "Border${it}Width") == 0.0 } }
        var all = ua + own
        // The browser's own width is that of the content, also when the author makes it a border box (css-sizing-3 §3.3).
        val outer = px(ua, "Width")?.takeIf { word(all.lastOrNull { it.type == "BoxSizing" }?.data)?.uppercase()?.replace('-', '_') == "BORDER_BOX" }
            ?.let { w -> w + listOf("PaddingLeft", "PaddingRight", "BorderLeftWidth", "BorderRightWidth").sumOf { px(all, it) ?: 0.0 } }
        if (outer != null) all = all.map { if (it.type == "Width") IRProperty("Width", length(outer)) else it }
        val height = if (lines == 1 && children.isNullOrEmpty() && !ButtonContent.centres(c)) innerHeight(all) else null
        // The one line of a control stands in the middle of its height; the lines of a button do as a whole (ButtonContent).
        val sized = if (height == null) all else all.filter { it.type != "LineHeight" } +
            IRProperty("LineHeight", JsonObject(mapOf("original" to length(height))))
        return c.copy(properties = sized + listOfNotNull(ControlOwnWidth.mark(c.properties, sheet, all)), children = children, _text = text, _tag = "div", attrs = null)
    }

    /** The name a declaration sets; a raw one (`Generic`) carries its CSS name. */
    internal fun declaredName(p: IRProperty): String {
        val css = if (p.type == "Generic") word((p.data as? JsonObject)?.get("propertyName")) else null
        return css?.split('-')?.joinToString("") { part -> part.replaceFirstChar { it.uppercase() } } ?: p.type
    }

    private fun isInherit(p: IRProperty): Boolean {
        if (p.type == "FontFamily") return word((p.data as? JsonArray)?.firstOrNull()) == "inherit"
        val o = p.data as? JsonObject ?: return false
        if (p.type == "Generic") return word(o["rawValue"]) == "inherit"
        return word(o["original"]) == "inherit" || word((o["original"] as? JsonObject)?.get("keyword")) == "inherit"
    }

    private fun word(e: JsonElement?) = (e as? JsonPrimitive)?.contentOrNull

    internal fun px(list: List<IRProperty>, type: String): Double? =
        ((list.lastOrNull { it.type == type }?.data as? JsonObject)?.get("px") as? JsonPrimitive)?.doubleOrNull

    /** The content height of a control with a declared height. */
    internal fun innerHeight(list: List<IRProperty>): Double? {
        val height = px(list, "Height") ?: return null
        val content = ValueExtractors.extractKeyword(list.lastOrNull { it.type == "BoxSizing" }?.data)?.uppercase()?.replace('-', '_') == "CONTENT_BOX"
        val bands = listOf("PaddingTop", "PaddingBottom", "BorderTopWidth", "BorderBottomWidth").sumOf { px(list, it) ?: 0.0 }
        return (if (content) height else height - bands).takeIf { it > 0 }
    }

    // ── The browser's sheet ──────────────────────────────────────────────

    internal fun sheet(frame: Double, style: String, across: Double, along: Double, ground: Double, more: List<IRProperty>) = listOf(
        IRProperty("Display", JsonPrimitive("INLINE_BLOCK")),
        // The sheet makes buttons and drop-downs border boxes, fields content boxes (HTML §15.5).
        IRProperty("BoxSizing", JsonPrimitive(if (style == "OUTSET") "BORDER_BOX" else "CONTENT_BOX")),
        IRProperty("FontFamily", JsonArray(listOf(JsonPrimitive("Arial")))),
        IRProperty("FontSize", JsonObject(mapOf("px" to JsonPrimitive(13.3333)))),
        IRProperty("FontWeight", JsonPrimitive(400)),
        IRProperty("FontStyle", JsonPrimitive("normal")),
        IRProperty("LetterSpacing", length(0.0)),
        IRProperty("TextTransform", JsonPrimitive("NONE")),
        IRProperty("TextIndent", length(0.0)),
        // `font: -webkit-small-control` resets the line as well (HTML §15.5.1): a field is no higher on a page of 1.6.
        IRProperty("LineHeight", JsonObject(mapOf("multiplier" to JsonPrimitive(1.2), "original" to JsonPrimitive("normal")))),
        IRProperty("Color", gray(0.0)),
        IRProperty("BackgroundColor", gray(ground)),
    ) + SIDES.flatMap { side -> listOf(
        IRProperty("Padding$side", length(if (side == "Top" || side == "Bottom") across else along)),
        IRProperty("Border${side}Width", length(frame)),
        IRProperty("Border${side}Style", JsonPrimitive(style)),
        IRProperty("Border${side}Color", gray(118.0 / 255)),
    ) } + more

    private val BUTTON_SHEET = sheet(2.0, "OUTSET", 1.0, 6.0, 239.0 / 255, listOf(IRProperty("TextAlign", JsonPrimitive("CENTER"))))

    /** One line, cut at the edge; 20 letters wide. */
    internal val FIELD_MORE = listOf(
        IRProperty("TextAlign", JsonPrimitive("START")), IRProperty("Width", length(145.0)),
        IRProperty("WhiteSpace", JsonPrimitive("PRE")),
        // Its text is cut, and stays the baseline (BoxLine.standsOnEdge).
        IRProperty("OverflowX", JsonPrimitive("CLIP")), IRProperty("OverflowY", JsonPrimitive("CLIP")))

    private val FIELD_SHEET = sheet(2.0, "INSET", 1.0, 2.0, 1.0, FIELD_MORE)

    /** A drop-down has no padding above and below its line (SelectArrow.lined). */
    private val SELECT_SHEET = sheet(2.0, "INSET", 0.0, 2.0, 1.0, FIELD_MORE)

    internal val AREA_MORE = listOf(
        IRProperty("TextAlign", JsonPrimitive("START")), IRProperty("Width", length(161.0)),
        IRProperty("WhiteSpace", JsonPrimitive("PRE_WRAP")),
        // The grip at the corner (UAResizeGrip) belongs to a box that scrolls.
        IRProperty("OverflowX", JsonPrimitive("AUTO")), IRProperty("OverflowY", JsonPrimitive("AUTO")),
        IRProperty("Resize", JsonPrimitive("BOTH")))

    private const val SCROLL_BAR = 15.0

    internal fun mono(sheet: List<IRProperty>) = sheet.map { if (it.type == "FontFamily") IRProperty(it.type, JsonArray(listOf(JsonPrimitive("monospace")))) else it }

    private val AREA_SHEET = mono(sheet(1.0, "SOLID", 2.0, 2.0, 1.0, AREA_MORE))
}
