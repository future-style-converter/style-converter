// typography/inline — wave 56 (lane L15, unit U2): "this declaration only
// restates the CSS initial value of a box property on an inline box".
//
// THE DEFECT. The post-load extractor pins the browser's COMPUTED style on
// every element, so a plain `<span>` arrives with `Position: STATIC`,
// `BoxSizing: CONTENT_BOX`, `Display: INLINE`, zero margins and paddings,
// `none` borders, visible overflow and a transparent background. The inline
// fold's member gates listed admitted property TYPES only, so each of those
// no-op declarations refused the whole paragraph and `Not <span>ignored</span>`
// was split in two boxes (selectors/invalidation/nth-child-of-in-ancestor:
// Android lost the word "ignored", iOS put it on a second line).
//
// THE RULE. A member property is inert when its VALUE is the initial value
// of a property that then neither paints nor moves an inline box. The check
// is per value, never per type: `Position: RELATIVE`, a 1px margin or an
// opaque background still refuses the fold, by name, as before.
//
// Twin: InertInitialValue.swift (same table, same answers).
package com.styleconverter.runtime.typography.inline

// The wire property under test (type name + JSON payload).
import com.styleconverter.runtime.core.ir.IRProperty
// The shared readers: one parse per wire shape, never re-derived here.
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.floatOrNull

object InertInitialValue {

    /** Keyword properties → the one keyword that is inert on an inline box.
     *  Spelled as the wire normalises them (upper case, underscores). */
    private val INITIAL_KEYWORDS = mapOf(
        // css-position-3 §2: `static` = laid out by the normal flow.
        "Position" to "STATIC",
        // css-display-3 §2: the member IS an inline box.
        "Display" to "INLINE",
        // css-overflow-3 §3.1: no clip and no scroll container.
        "OverflowX" to "VISIBLE", "OverflowY" to "VISIBLE",
        // css-backgrounds-3 §3.2: a `none` side paints nothing.
        "BorderTopStyle" to "NONE", "BorderRightStyle" to "NONE",
        "BorderBottomStyle" to "NONE", "BorderLeftStyle" to "NONE",
        // css-text-3 §2.1: `none` leaves every character as it is.
        "TextTransform" to "NONE",
    )

    /** Wave 57 (L1): these paint a list item's marker and nothing else
     *  (css-lists-3 §3), whatever their value. A page rule on the item, or
     *  inheritance, puts them on every inline element inside it; a member
     *  that IS a list item is refused by its `Display`. */
    private val LIST_ITEM_ONLY = setOf("ListStyleType", "ListStylePosition", "ListStyleImage")

    /** Length properties whose zero adds no space around an inline box
     *  (CSS 2.1 §8.3 margins, §8.4 padding, §8.5.1 border widths). */
    private val ZERO_LENGTHS = setOf(
        "MarginTop", "MarginRight", "MarginBottom", "MarginLeft",
        "PaddingTop", "PaddingRight", "PaddingBottom", "PaddingLeft",
        "BorderTopWidth", "BorderRightWidth", "BorderBottomWidth", "BorderLeftWidth",
    )

    /** True when [prop] restates an initial value, so ignoring it cannot
     *  change what the member paints or where. Anything unreadable answers
     *  false — the fold then refuses with the property named. */
    fun holds(prop: IRProperty): Boolean {
        // List-item family — inert by type, see the set's note.
        if (prop.type in LIST_ITEM_ONLY) return true
        // Wave 60 (S1): an inline box takes no width and no height (CSS 2.1
        // §10.3.1), so `box-sizing` has nothing to act on, whatever its value.
        // `* { box-sizing: border-box }` stands on nearly every page. A member
        // with a size of its own (an inline-block) is refused by its `Display`
        // or its `Width`, or read by a size reader that asks for the keyword
        // itself (InlineBlockAtom).
        if (isBoxSizing(prop)) return true
        // Keyword family — compare the normalised keyword exactly.
        INITIAL_KEYWORDS[prop.type]?.let { initial ->
            return ValueExtractors.extractKeyword(prop.data)?.uppercase()?.replace('-', '_') == initial
        }
        // Length family — an exact 0px only; %, em and calc refuse.
        if (prop.type in ZERO_LENGTHS) {
            return (extractLength(prop.data) as? LengthValue.Exact)?.px == 0.0
        }
        // css-backgrounds-3 §2.2: the initial background is `transparent`.
        return prop.type == "BackgroundColor" && alphaIsZero(prop.data)
    }

    /** The wire colour's alpha is exactly 0. A missing alpha means opaque
     *  (css-color-4 §4.1) and an unresolved colour could paint: both false. */
    private fun alphaIsZero(data: JsonElement): Boolean {
        val srgb = (data as? JsonObject)?.get("srgb") as? JsonObject ?: return false
        return (srgb["a"] as? JsonPrimitive)?.floatOrNull == 0f
    }

    /** The typed declaration, or the raw one the converter keeps for a word it
     *  does not know (`Generic`). */
    fun isBoxSizing(prop: IRProperty): Boolean = prop.type == "BoxSizing" ||
        (prop.type == "Generic" && ((prop.data as? JsonObject)?.get("propertyName") as? JsonPrimitive)?.content == "box-sizing")
}
