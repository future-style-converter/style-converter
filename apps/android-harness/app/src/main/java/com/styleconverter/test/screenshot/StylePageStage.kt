@file:OptIn(StylePageCaptureApi::class)

package com.styleconverter.test.screenshot

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.renderer.LocalWptCaptureMode
import com.styleconverter.runtime.core.renderer.LocalWptComposedMode
import com.styleconverter.runtime.page.StyleColorScheme
import com.styleconverter.runtime.page.StylePage
import com.styleconverter.runtime.page.StylePageCaptureApi
import com.styleconverter.runtime.page.StylePageDocument
import com.styleconverter.runtime.page.StylePageScrolling
import java.io.File
import kotlinx.coroutines.delay

/**
 * Wave 60: the start options that show a document with the PUBLIC page view,
 * as an app would, instead of the test canvas:
 *
 *   --es stylePage page|host   the page scrolls itself, or lies in a scroller of ours
 *   --es pageWidth 320         host: the width it is laid out in (390)
 *   --es pageHeight 640        host: the height of the scroller (844)
 *   --es pageScheme light|dark
 *   --es pageLeaks true        a dark theme round it, right to left, letters twice as big: none of it may show
 *   --es pageStays true        the document stays on the screen after its picture
 *   --es pageChanges document,width,scheme   the page is another one first (StylePageChange)
 *   --es pageScroll 400|name   page: scrolled by so many css px first; name: as the document's name says (PageScroller)
 */
data class StylePageStage(
    val scrolls: Boolean,
    val width: Int = 390,
    val height: Int = 844,
    val scheme: StyleColorScheme = StyleColorScheme.System,
    val leaks: Boolean = false,
    val stays: Boolean = false,
    val changes: StylePageChange? = null,
    val scroll: String? = null,
) {
    companion object {
        /** Null without the option, or with one that is neither `page` nor `host`. */
        fun of(extra: (String) -> String?): StylePageStage? {
            val scrolls = when (extra("stylePage")) { "page" -> true; "host" -> false; else -> return null }
            fun size(name: String, default: Int) = extra(name)?.toIntOrNull()?.takeIf { it > 0 } ?: default
            return StylePageStage(
                scrolls, size("pageWidth", 390), size("pageHeight", 844),
                when (extra("pageScheme")) { "dark" -> StyleColorScheme.Dark; "light" -> StyleColorScheme.Light; else -> StyleColorScheme.System },
                leaks = extra("pageLeaks") == "true", stays = extra("pageStays") == "true", changes = StylePageChange.of(extra("pageChanges")),
                scroll = extra("pageScroll"),
            )
        }
    }
}

/** [document] as an app shows it, recorded into [graphicsLayer] like the test canvas. */
@Composable
internal fun StylePageStageView(
    document: StylePageDocument, stage: StylePageStage, graphicsLayer: GraphicsLayer,
    onSize: (IntSize) -> Unit, onRendered: () -> Unit, before: StylePageDocument? = null, name: String? = null,
) {
    val changes = stage.changes
    val view = LocalView.current
    val context = LocalContext.current
    val density = LocalDensity.current.density
    var changed by remember(document) { mutableStateOf(changes == null) }
    LaunchedEffect(document) {
        if (changes != null) { delay(400); changed = true }
        delay(250)
        // After the layout: only then the page knows how far it can go.
        PageScroller.wanted(stage.scroll, name)?.let { asked ->
            val place = if (stage.scrolls) PageScroller.scrollTo(view, asked * density) else null
            Log.i("StylePageStage", "pageScroll $name: asked $asked css px, reached $place")
            PageScroller.note(File(context.getExternalFilesDir(null), "scrolled/$name.json"), asked, place, density)
        }
        onRendered()
    }
    val shown = if (changed || before == null) document else before
    val scheme = if (changed || changes?.scheme != true) stage.scheme
        else if (stage.scheme == StyleColorScheme.Dark) StyleColorScheme.Light else StyleColorScheme.Dark
    val width = if (changed || changes?.width != true) stage.width else stage.width * 7 / 10
    val recorded = Modifier
        .drawWithContent {
            graphicsLayer.record { this@drawWithContent.drawContent() }
            drawLayer(graphicsLayer)
        }
        .onGloballyPositioned { onSize(it.size) }
    Host(stage.leaks) {
        if (stage.scrolls) StylePage(shown, Modifier.fillMaxSize().then(recorded), colorScheme = scheme)
        else Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            StylePage(shown, recorded, StylePageScrolling.Host(width.dp, stage.height.dp), scheme)
        }
    }
}

/** An app round a page: without the test app's switches, and with [leaks] with what an app may have set. */
@Composable
private fun Host(leaks: Boolean, page: @Composable () -> Unit) = CompositionLocalProvider(
    LocalWptCaptureMode provides false, LocalWptComposedMode provides false) {
    if (!leaks) page() else Leaks(page)
}

@Composable
private fun Leaks(page: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme()) {
        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl,
            LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f),
            LocalContentColor provides Color.White,
            content = page,
        )
    }
}
