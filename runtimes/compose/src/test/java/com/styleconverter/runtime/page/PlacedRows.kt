package com.styleconverter.runtime.page

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer

/** Small documents, written as `Type=data;Type=data`, for the tests of placed boxes. */
internal object PlacedRows {

    fun box(id: String, parent: String?, props: String = "", more: String = "") =
        """{"id":"$id","name":"$id","properties":[""" +
            Regex("""(\w+)=((?:\{.*?\}|"[^"]*"|\[.*?\]))(?:;|$)""").findAll(props).joinToString(",") { """{"type":"${it.groupValues[1]}","data":${it.groupValues[2]}}""" } +
            "]" + (parent?.let { ""","slot":{"parent":"$it"}""" } ?: "") + (if (more.isEmpty()) "" else ",$more") + "}"

    fun tree(vararg boxes: String): IRComponent = SlotComposer.compose(
        IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[${boxes.joinToString(",")}]}""")).first()

    /** The `::before` or `::after` of a box, with the author's declarations. */
    fun pseudo(role: String, css: String, text: String = "") = """"pseudos":{"$role":{"_text":"$text","properties":{""" +
        (listOf("content" to "''") + css.split(';').map { it.substringBefore(':').trim() to it.substringAfter(':').trim() })
            .joinToString(",") { (name, value) -> """"$name":"$value"""" } + "}}}"

    fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)
}
