// StylePageAssets.kt
// Page — wave 60: the folders a document's own fonts and pictures lie in, and
// whose files the process has loaded. Twin: SwiftUI StylePageAssets.swift.
package com.styleconverter.runtime.page

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.io.File

/**
 * Where the files a document names are on this device. The document holds
 * relative paths; they are looked up below these folders as they are written.
 *
 * @property fonts the folder of the fonts the document declares with `@font-face`.
 * @property images the folder of the pictures of its `<img>` elements.
 */
data class StylePageAssets(val fonts: File? = null, val images: File? = null) {
    companion object {
        /** No files of its own. Pictures written into the document (`data:`) still show. */
        val None = StylePageAssets()
    }
}

/**
 * The registries of fonts and pictures hold one document's files for the whole
 * process. This remembers whose: the last page to appear wins, a page gets its
 * files again when the one that took its place goes, and a page without files
 * of its own never touches the registries. Main thread only, like composition.
 */
internal object StylePageAssetOwner {
    /** The document whose files the registries hold. */
    var owner: StylePageDocument? = null
        private set

    /** Pages with files of their own that are on screen, the last one to appear last. */
    private val shown = mutableListOf<StylePageDocument>()

    /** Counts the times a page got its files BACK: text and pictures of that page must be read again. */
    var returns by mutableIntStateOf(0)
        private set

    /** Called while [document] is composed: its files must be there before its text is measured. */
    fun install(document: StylePageDocument) {
        if (!document.hasOwnAssets || owner === document) return
        if (shown.any { it !== document }) document.logOnce(
            StylePageRefusal.ASSETS_REPLACED,
            "the fonts and pictures of another page make room for this one's; only one page with files of its own can be on screen",
        )
        document.installAssets()
    }

    /** [document] is on screen. */
    fun enter(document: StylePageDocument) {
        if (document.hasOwnAssets) shown += document
    }

    /** [document] leaves the screen; what stays on screen gets its files back. */
    fun leave(document: StylePageDocument) {
        val at = shown.indexOfLast { it === document }
        if (at < 0) return
        shown.removeAt(at)
        val next = shown.lastOrNull() ?: return
        if (owner === document && next !== document) {
            next.installAssets()
            returns++
        }
    }

    /** Whoever installs files, the test app too, says so here. */
    fun took(document: StylePageDocument) {
        owner = document
    }
}
