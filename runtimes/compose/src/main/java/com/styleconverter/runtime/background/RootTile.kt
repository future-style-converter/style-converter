package com.styleconverter.runtime.background

import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.color.BackgroundImageConfig
import com.styleconverter.runtime.color.BackgroundSizeConfig

/**
 * Wave 64: the size of a page's background picture. It is painted on the whole sheet, but measured with the box of <html>
 * (css-backgrounds-3 §2.11.2), which is as high as the content. Under a short page that is less than the screen, and a
 * gradient starts again below it. SwiftUI twin: RootTile.swift.
 */
internal object RootTile {
    /** [size] of [image] with its height counted from a root box of [high] px. A file without a height keeps its own (auto, cover). */
    fun size(size: BackgroundSizeConfig?, image: BackgroundImageConfig, high: Float): BackgroundSizeConfig? {
        // A gradient has no size of its own: auto, cover and contain all fill the box (css-images-3 §3).
        val fills = image !is BackgroundImageConfig.Url
        return when (size) {
            is BackgroundSizeConfig.Dimensions -> {
                val px = size.heightPx(high, 1f) ?: if (fills) high else return size
                size.copy(height = px.dp, heightPercent = null, heightText = null)
            }
            else -> if (fills) BackgroundSizeConfig.Dimensions(widthPercent = 1f, height = high.dp) else size
        }
    }
}
