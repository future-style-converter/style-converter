package com.styleconverter.runtime.page

import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import java.io.File

/**
 * Wave 60: the two shared example pages (tools/titan/fixtures/page-view) and
 * the numbers they must come to. The SwiftUI tests read the same files.
 */
internal object StylePageExample {
    val repoRoot: File by lazy {
        generateSequence(File(System.getProperty("user.dir") ?: ".").absoluteFile) { it.parentFile }
            .first { File(it, "tools/titan/fixtures/page-view").isDirectory }
    }

    private fun text(name: String): String = File(repoRoot, "tools/titan/fixtures/page-view/$name.json").readText()

    fun roots(name: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(text(name)))

    /** One example's part of expected.json. */
    fun expected(name: String): JsonObject = Json.parseToJsonElement(text("expected")).jsonObject.getValue(name).jsonObject

    fun JsonObject.number(key: String): Float = getValue(key).jsonPrimitive.float

    /** A box: [x, y, width, height]. */
    fun JsonObject.box(key: String): List<Float> = getValue(key).jsonArray.map { it.jsonPrimitive.float }

    /** The geometry a case names (`capture`, `page`, `host`) with its input numbers. */
    fun geometry(mode: String, numbers: JsonObject): StylePageGeometry {
        val input = numbers.getValue("input").jsonObject
        val width = input.number("width").dp
        if (mode == "capture") return StylePageGeometry.capture(width).also {
            assertEquals(input.number("frame"), it.frame.value, 0f)
            assertEquals(input.number("minHeight"), it.minHeight.value, 0f)
        }
        val height = input.number("viewportHeight").dp
        return if (mode == "host") StylePageGeometry.host(width, height) else StylePageGeometry.page(width, height)
    }

    /** The layout StylePageCanvas builds for this document. */
    fun layout(roots: List<IRComponent>, geometry: StylePageGeometry): StylePageLayout =
        StylePageLayout(StylePageRoots(roots, geometry.frame), geometry)
}
