package com.styleconverter.runtime.table

// Wave 60, round 6. `td img { max-width: 100% }`: a picture with a percentage for its width or its
// largest width gives a cell its full size as the wish and nothing as the least (css-sizing-3 §5.2.2,
// compressible replaced elements). Two of them in two cells then share the row, where the first took
// its 300px and the second what was left. Twin: ShrinkingPictures.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors

internal object ShrinkingPictures {

    /** The widest picture in [cell] when it holds nothing but such pictures, in px; else null. */
    fun widest(cell: IRComponent): Double? {
        val kids = cell.children.orEmpty()
        if (!cell._text.isNullOrBlank() || kids.isEmpty()) return null
        return kids.map { if (it._tag?.lowercase() == "img") picture(it) else widest(it) }.reduce { a, b -> if (a == null || b == null) null else maxOf(a, b) }
    }

    private fun picture(img: IRComponent): Double? {
        fun last(type: String) = img.properties.lastOrNull { it.type == type }
        if (TableSpanGrid.percentage(last("MaxWidth")) == null) return null
        return ValueExtractors.extractDp(last("Width")?.data)?.value?.toDouble()
    }
}
