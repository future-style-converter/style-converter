package com.styleconverter.runtime.typography.inline

// Wave 58 (lane L47) — a broken picture behind a piece of a line is no colour, and no crash: it is read while composing.
// SEEN FAILING without the fix: the two tests of broken pictures, with ArrayIndexOutOfBounds and IndexOutOfBounds.

import com.styleconverter.runtime.core.ir.IRProperty
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.DeflaterOutputStream
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnePixelPictureTest {

    private fun be32(n: Int) = byteArrayOf((n shr 24).toByte(), (n shr 16).toByte(), (n shr 8).toByte(), n.toByte())
    private fun chunk(tag: String, data: ByteArray, length: Int = data.size) =
        be32(length) + tag.toByteArray(Charsets.ISO_8859_1) + data + ByteArray(4)
    private val start = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a) +
        chunk("IHDR", be32(1) + be32(1) + byteArrayOf(8, 2, 0, 0, 0))
    private val lime = ByteArrayOutputStream().also { out -> DeflaterOutputStream(out).use { it.write(byteArrayOf(0, 0, -1, 0)) } }.toByteArray()

    private fun ink(png: ByteArray) = OnePixelPicture.ink(listOf(IRProperty("BackgroundImage",
        Json.parseToJsonElement("""[{"url":"data:image/png;base64,${Base64.getEncoder().encodeToString(png)}"}]"""))))

    @Test fun `the pixel is the colour`() {
        assertEquals(InlineSpanRing.Ink(0f, 1f, 0f, 1f), ink(start + chunk("IDAT", lime) + chunk("IEND", ByteArray(0))))
    }

    @Test fun `a picture that ends in its header has none`() {
        for (size in 24..33) assertNull("$size bytes", ink(start.copyOf(size)))
    }

    @Test fun `a chunk longer than the picture has none`() {
        for (tag in listOf("IDAT", "tEXt")) for (length in listOf(0x7FFFFFF0, Int.MAX_VALUE, -1, lime.size + 1))
            assertNull("$tag $length", ink(start + chunk(tag, lime, length)))
    }
}
