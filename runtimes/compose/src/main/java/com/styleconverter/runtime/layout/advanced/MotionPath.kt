package com.styleconverter.runtime.layout.advanced

// Wave 60, round 8 — a box that stands on an `offset-path: path(…)` (motion-1 §2.1). The point of the path at
// `offset-distance` (a length, or a percentage of the length of the path) takes the anchor point of the box; the box
// turns to the direction of the path there, plus or instead of it the angle of `offset-rotate`. The coordinates of
// path() count from the place the box has without the path, as Chrome draws them.
// Twin: MotionPath.swift on SwiftUI.

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.atan2

internal object MotionPath {

    /** A point of the path in css px and the direction of the path there, in degrees clockwise. */
    data class Stand(val x: Float, val y: Float, val direction: Float)

    /** How far along a path of [length] css px the box stands: within an open path, going round a closed one. */
    fun along(config: OffsetPathConfig, length: Float, closed: Boolean): Float {
        val at = if (config.offsetDistanceUnit == OffsetDistanceUnit.PERCENTAGE) config.offsetDistance / 100f * length
            else config.offsetDistance
        return if (closed && length > 0f) at.mod(length) else at.coerceIn(0f, length)
    }

    fun turn(rotate: OffsetRotateValue, direction: Float): Float = when (rotate) {
        is OffsetRotateValue.Auto -> direction
        is OffsetRotateValue.AutoReverse -> direction + 180f
        is OffsetRotateValue.Angle -> rotate.degrees
        is OffsetRotateValue.AutoAngle -> direction + rotate.degrees
    }

    private fun stand(config: OffsetPathConfig): Stand? {
        val said = (config.offsetPath as? OffsetPathValue.Path)?.d ?: return null
        val path = runCatching { PathParser().parsePathString(said).toPath() }.getOrNull() ?: return null
        val measure = PathMeasure().apply { setPath(path, false) }
        val at = along(config, measure.length, said.trim().endsWith("z", ignoreCase = true))
        val point = measure.getPosition(at)
        val way = measure.getTangent(at)
        if (measure.length <= 0f) return null
        return Stand(point.x, point.y, Math.toDegrees(atan2(way.y.toDouble(), way.x.toDouble())).toFloat())
    }

    fun applied(modifier: Modifier, config: OffsetPathConfig): Modifier {
        val stand = stand(config) ?: return modifier
        val anchor = config.offsetAnchor as? OffsetAnchorValue.Position ?: OffsetAnchorValue.Position(50f, 50f)
        return modifier.graphicsLayer {
            val atX = anchor.x / 100f * size.width + anchor.xPx * density
            val atY = anchor.y / 100f * size.height + anchor.yPx * density
            translationX = stand.x * density - atX
            translationY = stand.y * density - atY
            rotationZ = turn(config.offsetRotate, stand.direction)
            transformOrigin = TransformOrigin(atX / size.width.coerceAtLeast(1f), atY / size.height.coerceAtLeast(1f))
        }
    }
}
