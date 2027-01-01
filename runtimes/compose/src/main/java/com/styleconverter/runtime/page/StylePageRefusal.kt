// StylePageRefusal.kt
// Page — wave 60: what a page cannot do, said once per document in the log.
// The keys are the same on both phones. Twin: SwiftUI StylePageRefusal.swift.
package com.styleconverter.runtime.page

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.effects.backdrop.documentDeclaresBackdropFilter
import com.styleconverter.runtime.layout.position.StickyPlan
import com.styleconverter.runtime.layout.position.StickyRefusal
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** The log keys. An eighth, `page.body-box-unresolved`, is written by StylePageOwnedBody.kt. */
internal enum class StylePageRefusal(val key: String) {
    FIXED_NOT_PINNED("page.fixed-not-pinned"),
    STICKY("page.sticky"),
    STICKY_ORDER("page.sticky-order"),
    BACKDROP_FILTER("page.backdrop-filter"),
    BODY_MAX_WIDTH("page.body-max-width"),
    ASSETS_REPLACED("page.assets-replaced"),
    NO_SIZE("page.no-size"),
    ;

    companion object {
        /**
         * What an app's page of these [roots] will not show as a browser does,
         * with a line for the log each. [pagePins]: the page scrolls itself.
         * The roots as PagePlacement leaves them, the ones the canvas lifts from.
         * [sticky]: what the page knows of its sticky boxes, null when it has none.
         */
        fun of(roots: List<IRComponent>, pagePins: Boolean, sticky: StickyPlan?): Map<StylePageRefusal, String> = buildMap {
            val loose = StylePagePins.notPinned(roots, pagePins).size
            if (loose > 0) put(FIXED_NOT_PINNED, "$loose fixed box(es) scroll with the page")
            StickyRefusal.line(sticky?.refused?.values.orEmpty())?.let { put(STICKY, it) }
            if (sticky != null && sticky.misplaced > 0) put(STICKY_ORDER, "${sticky.misplaced} positioned box(es) are drawn under a sticky box")
            if (documentDeclaresBackdropFilter(roots)) put(BACKDROP_FILTER, "boxes with a backdrop filter are drawn without it")
            if (declaresBodyMaxWidth(roots)) put(BODY_MAX_WIDTH, "max-width of the body is ignored")
        }

        /** Only for a body that stands for the box round its siblings; one with children is a box of its own. */
        private fun declaresBodyMaxWidth(roots: List<IRComponent>): Boolean =
            roots.firstOrNull { it.role == "body-root" }?.takeIf(::standsForItsSiblings)?.properties.orEmpty().any {
                (it.type == "MaxWidth" || it.type == "MaxInlineSize") &&
                    (it.data as? JsonPrimitive)?.contentOrNull?.lowercase() != "none"
            }
    }
}
