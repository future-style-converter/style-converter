package com.styleconverter.runtime.core.renderer

// ── Wave 61 — one transform function for WrittenValue ────────────────────
// (css-transforms-1 §7, -2 §6), in the shape of the converter's TransformFunctionSerializer.
// Twin: Renderer/WrittenTransform.swift on SwiftUI.

import com.styleconverter.runtime.core.renderer.WrittenTokens as Tokens
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object WrittenTransform {

    fun function(name: String, args: List<String>): JsonElement? {
        val first = args.firstOrNull() ?: return null
        fun number(i: Int) = args.getOrNull(i)?.let(Tokens::number)?.let { JsonPrimitive(it) }
        return when (name) {
            "translate" -> call("translate", "x" to Tokens.lengthOrShare(first), "y" to if (args.size > 1) Tokens.lengthOrShare(args[1]) else wire("px" to JsonPrimitive(0.0)))
            "translatex" -> call("translateX", "x" to Tokens.lengthOrShare(first))
            "translatey" -> call("translateY", "y" to Tokens.lengthOrShare(first))
            "translatez" -> call("translateZ", "z" to Tokens.length(first))
            "translate3d" -> if (args.size != 3) null
                else call("translate3d", "x" to Tokens.lengthOrShare(first), "y" to Tokens.lengthOrShare(args[1]), "z" to Tokens.length(args[2]))
            "scale" -> call("scale", "x" to number(0), "y" to number(if (args.size > 1) 1 else 0))
            "scalex" -> call("scaleX", "x" to number(0))
            "scaley" -> call("scaleY", "y" to number(0))
            "scalez" -> call("scaleZ", "z" to number(0))
            "scale3d" -> call("scale3d", "x" to number(0), "y" to number(1), "z" to number(2))
            "rotate" -> call("rotate", "a" to Tokens.angle(first))
            "rotatex" -> call("rotateX", "a" to Tokens.angle(first))
            "rotatey" -> call("rotateY", "a" to Tokens.angle(first))
            "rotatez" -> call("rotateZ", "a" to Tokens.angle(first))
            "rotate3d" -> call("rotate3d", "x" to number(0), "y" to number(1), "z" to number(2), "a" to args.getOrNull(3)?.let(Tokens::angle))
            "skew" -> call("skew", "x" to Tokens.angle(first), "y" to Tokens.angle(args.getOrElse(1) { "0" }))
            "skewx" -> call("skewX", "x" to Tokens.angle(first))
            "skewy" -> call("skewY", "y" to Tokens.angle(first))
            "perspective" -> call("perspective", "l" to Tokens.length(first))
            "matrix" -> matrix("matrix", args, listOf("a", "b", "c", "d", "e", "f"))
            "matrix3d" -> matrix("matrix3d", args, (1..4).flatMap { row -> listOf("a", "b", "c", "d").map { "$it$row" } })
            else -> null
        }
    }

    private fun call(name: String, vararg fields: Pair<String, JsonElement?>): JsonElement? =
        JsonObject(mapOf("fn" to wire(name)) + fields.associate { (key, value) -> key to (value ?: return null) })

    private fun matrix(name: String, args: List<String>, keys: List<String>): JsonElement? {
        if (args.size != keys.size) return null
        return call(name, *keys.zip(args).map { (key, arg) -> key to Tokens.number(arg)?.let { JsonPrimitive(it) } }.toTypedArray())
    }
}
