package com.styleconverter.runtime.rendering

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.modifier.ModifierLocalConsumer
import androidx.compose.ui.modifier.ModifierLocalProvider
import androidx.compose.ui.modifier.ModifierLocalReadScope
import androidx.compose.ui.modifier.modifierLocalOf

/**
 * How much the paint of a subtree is magnified by CSS `zoom`. Everything inside
 * a zoomed box is laid out unzoomed, so a rule with a px threshold (the dash
 * rhythm of a border) has to multiply before it compares. A modifier local, not
 * a CompositionLocal: StyleApplier builds chains outside composition, and this
 * reaches the element's own modifiers and every descendant's.
 *
 * Twin: SwiftUI `EnvironmentValues.usedZoom`.
 */
val ModifierLocalUsedZoom = modifierLocalOf { 1f }

/** Multiplies the factor of the boxes around by [factor]; nested zooms multiply. */
internal data class UsedZoomProvider(val factor: Float) :
    ModifierLocalConsumer, ModifierLocalProvider<Float> {
    private var outer by mutableStateOf(1f)

    override fun onModifierLocalsUpdated(scope: ModifierLocalReadScope) {
        with(scope) { outer = ModifierLocalUsedZoom.current }
    }

    override val key get() = ModifierLocalUsedZoom
    override val value: Float get() = outer * factor
}
