package com.example.sabu.ui.reader

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.IntSize

const val MIN_ZOOM = 1f
const val MAX_ZOOM = 4f
const val DOUBLE_TAP_ZOOM = 2.5f

@Stable
class ZoomState(val panVertically: Boolean) {
    var scale by mutableFloatStateOf(MIN_ZOOM)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set

    val isZoomed: Boolean get() = scale > MIN_ZOOM + 0.01f

    val renderScale: Float
        get() = when {
            scale < 1.5f -> 1f
            scale < 2.5f -> 2f
            else -> 3f
        }

    fun reset() {
        scale = MIN_ZOOM
        offset = Offset.Zero
    }

    fun transform(centroid: Offset, pan: Offset, zoom: Float, size: Size) {
        val oldScale = scale
        val newScale = (oldScale * zoom).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val center = Offset(size.width / 2f, size.height / 2f)
        val focus = if (panVertically) centroid - center else Offset(centroid.x - center.x, 0f)
        val scaled = focus - (focus - offset) * (newScale / oldScale)
        scale = newScale
        offset = clamp(scaled + if (panVertically) pan else Offset(pan.x, 0f), size)
    }

    suspend fun toggleAt(tap: Offset, size: Size) {
        val from = scale
        val fromOffset = offset
        val to = if (isZoomed) MIN_ZOOM else DOUBLE_TAP_ZOOM
        val center = Offset(size.width / 2f, size.height / 2f)
        val focus = if (panVertically) tap - center else Offset(tap.x - center.x, 0f)
        val targetOffset = if (to == MIN_ZOOM) Offset.Zero else clamp(focus * (1f - to), size, to)
        animate(0f, 1f) { t, _ ->
            scale = from + (to - from) * t
            offset = clamp(fromOffset + (targetOffset - fromOffset) * t, size)
        }
    }

    private fun clamp(value: Offset, size: Size, forScale: Float = scale): Offset {
        val maxX = (forScale - 1f) * size.width / 2f
        val maxY = if (panVertically) (forScale - 1f) * size.height / 2f else 0f
        return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
    }
}

fun Modifier.zoomGestures(state: ZoomState): Modifier = pointerInput(state) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val pressed = event.changes.filter { it.pressed }
            val pinching = pressed.size >= 2
            if (pinching || state.isZoomed) {
                val zoom = if (pinching) event.calculateZoom() else 1f
                val pan = event.calculatePan()
                if (zoom != 1f || pan != Offset.Zero) {
                    state.transform(event.calculateCentroid(useCurrent = true), pan, zoom, size.toSize())
                }
                if (pinching || state.panVertically) {
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                }
            }
        } while (event.changes.any { it.pressed })
    }
}

internal fun IntSize.toSize() = Size(width.toFloat(), height.toFloat())
