package app.hannun.feature.learn

import kotlin.math.max

data class ZoomTransform(
    val scale: Float = 1f,
    val x: Float = 0f,
    val y: Float = 0f,
) {
    fun update(
        scale: Float,
        panX: Float,
        panY: Float,
        width: Float,
        height: Float,
    ): ZoomTransform {
        val next = if (scale.isFinite()) scale.coerceIn(1f, 4f) else this.scale
        val maxX = max(0f, width) * (next - 1f) / 2f
        val maxY = max(0f, height) * (next - 1f) / 2f
        val x = (x + if (panX.isFinite()) panX else 0f).coerceIn(-maxX, maxX)
        val y = (y + if (panY.isFinite()) panY else 0f).coerceIn(-maxY, maxY)
        return ZoomTransform(next, x, y)
    }

    fun doubleTap(
        width: Float,
        height: Float,
    ): ZoomTransform = update(if (scale == 1f) 2f else 1f, 0f, 0f, width, height)
}
