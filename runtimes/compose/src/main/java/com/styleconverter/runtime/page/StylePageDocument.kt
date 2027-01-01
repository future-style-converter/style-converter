// StylePageDocument.kt
// Page — wave 60: a parsed document, made once and handed to [StylePage].
// Twin: SwiftUI StylePageDocument.swift.
package com.styleconverter.runtime.page

import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.Color
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocument
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRKeyframeStop
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.images.DocumentImageRegistry
import com.styleconverter.runtime.typography.font.DocumentFontRegistry
import java.util.concurrent.atomic.AtomicInteger

/**
 * A page ready to be shown. Parse it once, off the main thread and outside
 * composition (a broken document throws there), and keep it: two documents are the same page only when they are
 * the same object.
 */
@Stable
class StylePageDocument private constructor(
    /** The converter's document. An app has no use for its parts. */
    @property:StylePageCaptureApi val ir: IRDocument,
    internal val assets: StylePageAssets,
) {
    /** The page's top-level blocks. */
    @StylePageCaptureApi
    val roots: List<IRComponent> = SlotComposer.compose(ir, isPage = true)

    /** The document's animations; empty for most pages. */
    internal val keyframes: Map<String, List<IRKeyframeStop>> = ir.keyframes ?: emptyMap()

    /**
     * The colour behind the page's blocks: the body's own background, else
     * white. Paint it behind the system bars:
     * `Modifier.background(page.canvasColor).systemBarsPadding()`.
     */
    val canvasColor: Color = resolveComposedCanvasBackground(roots)

    /** Names this document in the log. Not its hash code: that is given out twice. */
    private val serial: Int = lastSerial.incrementAndGet()

    /** Whether the document brings files that the process-wide registries must hold. */
    internal val hasOwnAssets: Boolean
        get() = assets.images != null || (assets.fonts != null && !ir.fontFaces.isNullOrEmpty())

    /**
     * Hands the document's files to the registries and drops the last page's.
     * [StylePage] does it when a page with files appears. The test app calls it
     * for every document, also for one without files: it draws many documents in
     * one process, and none may see the files of the one before.
     */
    @StylePageCaptureApi
    fun installAssets() {
        DocumentFontRegistry.register(ir.fontFaces, assets.fonts)
        DocumentImageRegistry.configure(assets.images)
        StylePageAssetOwner.took(this)
    }

    /** False for nearly every page: then nobody looks for sticky boxes again. */
    internal val mayStick: Boolean by lazy { roots.any(::mayStick) }

    /** Writes one line the first time this document meets the limit [refusal]. */
    internal fun logOnce(refusal: StylePageRefusal, message: String): Boolean =
        PropertyTracker.logOnce("${refusal.key}:$serial", "${refusal.key}: $message")

    companion object {
        private val lastSerial = AtomicInteger()

        /**
         * Reads the converter's JSON. The decoder's errors come through
         * unchanged: an unknown or missing version is an error, never an empty
         * page.
         *
         * @throws IllegalArgumentException for text that is no JSON
         *   (`SerializationException` is one), for a version this reader does
         *   not know, and for a key it does not know in the envelope or in
         *   `meta.attrs`.
         */
        fun parse(json: String, assets: StylePageAssets = StylePageAssets.None): StylePageDocument =
            StylePageDocument(IRDocumentDecoder.decode(json), assets)
    }
}
