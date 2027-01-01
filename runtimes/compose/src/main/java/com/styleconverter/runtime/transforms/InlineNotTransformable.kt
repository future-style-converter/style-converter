package com.styleconverter.runtime.transforms

// Wave 58 (lane L32, U1) — css-transforms-1 §2 "transformable element": a
// non-replaced inline box is NOT transformable, so `transform` and the three
// individual transform properties have no effect on it. Carrier:
// css-transforms/css-transforms-3d-on-anonymous-block-001, whose
// `<span style="transform: rotateX(90deg)">Test</span>` was turned edge-on and
// its line of text vanished. Twin: InlineNotTransformable.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.position.InlineTagShrinkToFit
import kotlinx.serialization.json.JsonPrimitive

object InlineNotTransformable {

    /** `transform` and css-transforms-2 §5's individual transform properties. */
    private val TRANSFORM_TYPES = setOf("Transform", "Rotate", "Scale", "Translate")

    /**
     * [properties] without the transform declarations when [component] is a
     * non-replaced inline box; the SAME list otherwise (identity for every
     * element this rule does not concern).
     */
    fun strip(component: IRComponent, properties: List<IRProperty>): List<IRProperty> {
        // Cheap exit first: almost no element carries a transform.
        if (properties.none { it.type in TRANSFORM_TYPES }) return properties
        if (!isNonReplacedInline(component, properties)) return properties
        logOnce(component)
        return properties.filterNot { it.type in TRANSFORM_TYPES }
    }

    /**
     * Inline by declaration or by tag (the tag list holds no replaced
     * element), and not blockified by its own properties (css-display-3
     * §2.7: absolute positioning and floating compute `display` to block).
     * Blockification by the PARENT (a flex or grid item) is not visible from
     * here: [blockifiedItem] has written it into the component by then.
     */
    internal fun isNonReplacedInline(component: IRComponent, properties: List<IRProperty>): Boolean {
        // Last declaration wins, the order the cascade leaves in the list.
        fun keyword(type: String): String? =
            ValueExtractors.extractKeyword(properties.lastOrNull { it.type == type }?.data)?.uppercase()
        // A state or media query may give the box another display than [component] declares.
        if ((keyword("Display") ?: "INLINE") != "INLINE") return false
        if (!InlineTagShrinkToFit.isInlineLevel(component)) return false
        val position = keyword("Position")
        if (position == "ABSOLUTE" || position == "FIXED") return false
        val float = keyword("Float")
        if (float != null && float != "NONE") return false
        return true
    }

    /**
     * A flex or grid ITEM is block-level (css-display-3 §2.7), so it IS
     * transformable: an inline one that carries a transform, by itself or in a
     * selector or media bucket, gets the display it computes to. So does one
     * with round corners: an inline box is painted around its letters, line by
     * line (InlineBoxFragments), an item as one box. Every other
     * item keeps its instance. ComposedTreeRules calls this, the one place that
     * sees the parent.
     */
    fun blockifiedItem(item: IRComponent): IRComponent {
        fun concerned(p: IRProperty) = p.type in TRANSFORM_TYPES || p.type.endsWith("Radius")
        val concerned = item.properties.any(::concerned) ||
            item.selectors.any { s -> s.properties.any(::concerned) } ||
            item.media.any { m -> m.properties.any(::concerned) }
        if (!concerned || !isNonReplacedInline(item, item.properties)) return item
        return item.copy(properties = item.properties.filterNot { it.type == "Display" } +
            IRProperty("Display", JsonPrimitive("BLOCK")))
    }

    /** Names already logged: the renderer strips on every recomposition. */
    private val logged = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** No silent drop: one line per element name. */
    private fun logOnce(component: IRComponent) {
        if (!logged.add(component.name)) return
        // android.util.Log throws in the JVM unit suite.
        runCatching {
            android.util.Log.i("InlineNotTransformable", "transform ignored on the inline box ${component.name}")
        }
    }
}
