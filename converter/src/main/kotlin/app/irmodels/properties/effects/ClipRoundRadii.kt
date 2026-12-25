package app.irmodels.properties.effects

// The full `<border-radius>` tail of inset() / rect() / xywh()
// (css-shapes-1 §3.1 `[ round <'border-radius'> ]?`), wave 56.
//
// The shapes used to carry one `round` length, so `round 50% 50% 0 0` (WPT
// clip-path-inset-round-rendering) failed to parse as a length and the clip
// lost its corners on every platform. The one-value form keeps its `round`
// bytes; only a tail that needs more than one value uses this second field.

import app.irmodels.IRLength
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray

/**
 * Corner radii in CSS order: top-left, top-right, bottom-right, bottom-left.
 * [horizontal] always has four entries; [vertical] is null when the author
 * wrote no `/`, meaning each vertical radius repeats the horizontal VALUE (a
 * percentage then resolves against the height instead of the width).
 *
 * `@Serializable` only because the shape classes that hold it are; the wire is
 * written by ClipPathShapeSerializer through [toWire].
 */
@Serializable
data class ClipRoundRadii(val horizontal: List<IRLength>, val vertical: List<IRLength>? = null) {

    /** Wire form `{"h":[4 lengths]}` plus `"v":[4 lengths]` for the `/` form. */
    fun toWire(json: Json): JsonObject = buildJsonObject {
        val list = ListSerializer(IRLength.serializer())
        put("h", json.encodeToJsonElement(list, horizontal))
        vertical?.let { put("v", json.encodeToJsonElement(list, it)) }
    }

    companion object {
        /** Inverse of [toWire]. */
        fun fromWire(json: Json, element: JsonElement): ClipRoundRadii {
            val obj = element as JsonObject
            fun list(key: String) = obj[key]?.jsonArray?.map { json.decodeFromJsonElement(IRLength.serializer(), it) }
            // "h" is always written; an empty list would be a foreign document.
            return ClipRoundRadii(list("h").orEmpty(), list("v"))
        }
    }
}
