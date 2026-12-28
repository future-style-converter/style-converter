// StylePageCaptureApi.kt
// Page — wave 60: what the test app needs of the page and an app must not use.
// Twin: SwiftUI's @_spi(Capture).
package com.styleconverter.runtime.page

/** Marks the inner parts of the page that only the picture-taking test app calls. */
@RequiresOptIn(message = "For the test app that takes the comparison pictures, not for apps.", level = RequiresOptIn.Level.ERROR)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY)
annotation class StylePageCaptureApi
