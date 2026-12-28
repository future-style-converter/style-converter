// StylePageMetrics.kt
// Page — wave 60: whether a page is measured for the reference pictures or for
// the device that shows it. Twin: SwiftUI StylePageMetrics.swift.
package com.styleconverter.runtime.page

import androidx.compose.runtime.compositionLocalOf

/** What the reference pictures fix and a phone does not. */
enum class StylePageMetrics {
    /** One device pixel per css px, and the line of the reference machine's system font. */
    REFERENCE,

    /** Borders are whole pixels of this screen, `system-ui` has the lines of this device's font. */
    DEVICE,
}

/** REFERENCE everywhere but in an app's page, so that gallery and test pictures stay as they are. */
val LocalStylePageMetrics = compositionLocalOf { StylePageMetrics.REFERENCE }
