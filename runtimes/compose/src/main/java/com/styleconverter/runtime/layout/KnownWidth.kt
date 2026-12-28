package com.styleconverter.runtime.layout

// ── Wave 60 — is the width of this box known by layout? ──────────────────
//
// Eight defects had this one root: text stood left because no width was declared
// (android-text-align-needs-declared-width), rows did not grow, columns did not
// stretch, a box inside an item hugged its text. Each place asked "does the IR
// declare a width?"; CSS asks something else (CSS 2.1 §10.3):
//
//  - DECLARED: the box says it;
//  - FILLS: a block in the flow, `width: auto`: as wide as its container (§10.3.3);
//  - SHRINKS: a flex or grid item that is not stretched, an inline-block, a control:
//    as wide as its content, at most the room there is (§10.3.9, css-flexbox-1 §4);
//  - UNKNOWN: out of flow, a table, an aspect ratio, a vertical line: other rules
//    decide, and everything stays as it was.
//
// What makes it ONE answer is an invariant on the composed page: a box is always
// measured with a maximum width that IS its used width. A block gets it by filling, a
// declared box by its size; a box that shrinks gets it here, from [shrinkToFit], which
// asks the content for its widest line first. So a block inside an item can fill the
// item, and a line, a grid or a flex row inside can take the incoming width as its own.
//
// Only on the composed page (LocalWptComposedMode), horizontal lines.

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.images.ReplacedImageContent
import com.styleconverter.runtime.layout.position.AtomicInlineShrinkToFit
import com.styleconverter.runtime.layout.position.InlineTagShrinkToFit
import com.styleconverter.runtime.table.TableBoxTree
import com.styleconverter.runtime.widgets.UAWidgetsResolve
import kotlin.math.roundToInt

internal object KnownWidth {

    enum class Kind { DECLARED, FILLS, SHRINKS, UNKNOWN }

    /** For the content of a box: is the incoming width the box's own? */
    val Local = compositionLocalOf { false }

    /** Is the box inside columns that may cut it? The fragmentation code measures it there, and nothing
     *  here is known. Not so in columns of whole boxes (MulticolWholeBoxes). */
    val InColumns = compositionLocalOf { false }

    private val CONTROLS = setOf("button", "input", "select", "textarea")

    /** How [component] gets its width; [properties] are its effective ones. */
    fun kind(component: IRComponent, properties: List<IRProperty>, composed: Boolean, isItem: Boolean, mounted: Boolean = false): Kind {
        if (!composed || (word(properties, "WritingMode") ?: "HORIZONTAL_TB") != "HORIZONTAL_TB") return Kind.UNKNOWN
        // An absolute box has the width that AbsoluteLayer gives it.
        if (word(properties, "Position") in setOf("ABSOLUTE", "FIXED"))
            return if (!mounted) Kind.UNKNOWN else if (declares(properties)) Kind.DECLARED else Kind.SHRINKS
        if (declares(properties)) return Kind.DECLARED
        if (properties.any { it.type == "AspectRatio" }) return Kind.UNKNOWN
        if (com.styleconverter.runtime.widgets.ButtonContent.hugs(properties)) return Kind.SHRINKS
        if (TableBoxTree.shrinkToFitBox(TableBoxTree.roleOf(component, useUaTagDefaults = true))) return Kind.UNKNOWN
        if (isItem || isAtomByTag(component) || AtomicInlineShrinkToFit.suppressesBlockAutoWidth(properties, false)) return Kind.SHRINKS
        if (InlineTagShrinkToFit.hugs(component, properties, false)) return Kind.UNKNOWN
        return Kind.FILLS
    }

    private fun word(p: List<IRProperty>, type: String): String? =
        ValueExtractors.extractKeyword(p.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

    /** `width` with a value other than `auto`. */
    fun declares(properties: List<IRProperty>): Boolean =
        properties.any { (it.type == "Width" || it.type == "InlineSize") && extractLength(it.data) !is LengthValue.Auto }

    /** A control or a picture without a `display` of its own is an inline-block (HTML §15.5).
     *  A control the runtime draws itself has its own size (UAWidgets). */
    fun isAtomByTag(component: IRComponent): Boolean {
        if (component.properties.any { it.type == "Display" }) return false
        if (ReplacedImageContent.isCandidate(component)) return true
        return component._tag?.lowercase() in CONTROLS && UAWidgetsResolve.resolve(component) == null
    }

    /**
     * The width of a box laid out on, at most the room: `min(max-content, available)`.
     * A fixed width from outside (an item its line has sized) goes through. A subtree
     * that cannot say its widest line keeps the plain measure, and the log says so.
     */
    val shrinkToFit: Modifier = RememberedAnswers.around(Modifier.layout { measurable, constraints ->
        val own = if (constraints.hasFixedWidth) null else IntrinsicChannel.probe(
            "KnownWidth", "CSS 2.1 §10.3.9: no shrink-to-fit width, the box keeps its plain measure.") {
            measurable.maxIntrinsicWidth(constraints.maxHeight)
        }
        val (min, max) = IntrinsicChannel.fixedBandPackable(own, constraints.minWidth, constraints.maxWidth, constraints.maxHeight)
        val placeable = measurable.measure(constraints.copy(minWidth = min, maxWidth = max))
        layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
    })

    /** Where the `auto` margins of a block-level table without a width put it: 0.5, 1; null: no such table
     *  (CSS 2.1 §17.5.2: as wide as its content; §10.3.3 shares the rest out as for a box with a width). */
    fun tableSide(component: IRComponent, properties: List<IRProperty>, composed: Boolean, isItem: Boolean): Float? {
        if (!composed || isItem || declares(properties) || word(properties, "Position") in setOf("ABSOLUTE", "FIXED") ||
            word(properties, "Display")?.startsWith("INLINE") == true || (word(properties, "Float") ?: "NONE") != "NONE" ||
            (word(properties, "WritingMode") ?: "HORIZONTAL_TB") != "HORIZONTAL_TB") return null
        // Round 10: a button that is a block stands as such a table does, also without `auto` margins: nothing goes beside it.
        if (com.styleconverter.runtime.widgets.ButtonContent.hugs(properties)) return autoSide(properties, rtl = word(properties, "Direction") == "RTL")
        if (!TableBoxTree.shrinkToFitBox(TableBoxTree.roleOf(component, useUaTagDefaults = true))) return null
        return autoSide(properties, rtl = word(properties, "Direction") == "RTL").takeIf { it > 0f }
    }

    /** A box of its own width at [side] of the room there is. */
    fun standsAt(side: Float): Modifier = Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0))
        val width = if (constraints.hasBoundedWidth) maxOf(constraints.maxWidth, placeable.width) else placeable.width
        layout(width, placeable.height) { placeable.place(((width - placeable.width) * side).roundToInt(), 0) }
    }

    private val LEFTS = setOf("MarginLeft", "MarginInlineStart")
    private val RIGHTS = setOf("MarginRight", "MarginInlineEnd")

    private fun isAuto(p: IRProperty) = ValueExtractors.extractKeyword(p.data)?.equals("auto", ignoreCase = true) == true

    /** Where a filling block that its `max-width` cuts stands in its container: 0 left, 0.5, 1 (§10.3.3). */
    fun autoSide(properties: List<IRProperty>, rtl: Boolean = false): Float {
        // The inline names follow the direction of the box (css-logical-1 §4.2).
        fun auto(side: String, inline: String) = properties.lastOrNull { it.type == side || it.type == inline }?.let(::isAuto) == true
        val left = auto("MarginLeft", if (rtl) "MarginInlineEnd" else "MarginInlineStart")
        val right = auto("MarginRight", if (rtl) "MarginInlineStart" else "MarginInlineEnd")
        return if (left && right) 0.5f else if (left) 1f else 0f
    }

    /** With `width: auto` an `auto` side margin is 0 (§10.3.3): [properties] without it. */
    fun withoutAutoSides(properties: List<IRProperty>): List<IRProperty> =
        if (properties.none { (it.type in LEFTS || it.type in RIGHTS) && isAuto(it) }) properties
        else properties.filterNot { (it.type in LEFTS || it.type in RIGHTS) && isAuto(it) }
}
