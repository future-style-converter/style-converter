package com.styleconverter.runtime.borders.image

// Wave 60, round 9: css-backgrounds-3 §5: a border image is drawn INSTEAD of the border, whose sides keep their widths.
// The runtime painted both, so a picture with clear corners stood on a black frame. The sides get a clear colour here,
// once, in the tree. Only where the image is sure to be there: a gradient, or a picture written into the document in a
// format the device reads. Where a picture does not load, the browser draws the sides (§5.1), and they stay.
// Twin: StyleEngine/borders/image/BorderImageInstead.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.Json

internal object BorderImageInstead {

    private val PICTURE = Regex("data:image/(png|jpeg|jpg|gif|webp)[;,].*", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val CLEAR = Json.parseToJsonElement("""{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}""")
    private val SIDES = listOf("Top", "Right", "Bottom", "Left").map { "Border${it}Color" }
    private val FLOW = listOf("BlockStart", "BlockEnd", "InlineStart", "InlineEnd").map { "Border${it}Color" }

    fun applied(root: IRComponent): IRComponent {
        val children = root.children?.map(::applied)
        val same = children == null || children.indices.all { children[it] === root.children!![it] }
        return if (!isPainted(root)) (if (same) root else root.copy(children = children))
        else root.copy(children = children, properties = root.properties.filterNot { it.type in SIDES || it.type in FLOW } + SIDES.map { IRProperty(it, CLEAR) })
    }

    private fun isPainted(box: IRComponent): Boolean {
        if (box.properties.none { it.type == "BorderImageSource" }) return false
        return when (val source = BorderImageExtractor.extractBorderImageConfig(box.properties.map { it.type to it.data }).source) {
            is BorderImageSourceValue.Url -> PICTURE.matches(source.url.trim())
            is BorderImageSourceValue.Gradient -> true
            else -> false
        }
    }
}
