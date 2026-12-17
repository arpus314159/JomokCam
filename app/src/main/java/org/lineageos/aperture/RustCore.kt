package org.lineageos.aperture

object RustCore {
    val isLoaded: Boolean = runCatching {
        System.loadLibrary("rust_core")
    }.isSuccess

    external fun averageLuminance(yPlane: ByteArray): Float
    external fun analyzeLuminanceStats(yPlane: ByteArray): FloatArray?
    external fun luminanceHistogram(yPlane: ByteArray): IntArray?
    external fun smoothLeveler(
        ax: Float,
        ay: Float,
        az: Float,
        prevAngle: Float,
        alpha: Float
    ): FloatArray?
    external fun levelerMetrics(orientation: Int, length: Float): FloatArray?
    external fun exifTransform(orientation: Int): IntArray?

    fun safeAverageLuminance(yPlane: ByteArray): Float {
        if (!isLoaded || yPlane.isEmpty()) return 0f
        return runCatching { averageLuminance(yPlane) }.getOrDefault(0f)
    }

    fun safeLuminanceStats(yPlane: ByteArray): FloatArray {
        if (!isLoaded || yPlane.isEmpty()) return floatArrayOf(0f, 0f, 0f)
        return runCatching { analyzeLuminanceStats(yPlane) }
            .getOrNull()
            ?.takeIf { it.size == 3 }
            ?: floatArrayOf(0f, 0f, 0f)
    }

    fun safeHistogram(yPlane: ByteArray): IntArray {
        if (!isLoaded || yPlane.isEmpty()) return IntArray(256)
        return runCatching { luminanceHistogram(yPlane) }
            .getOrNull()
            ?.takeIf { it.size == 256 }
            ?: IntArray(256)
    }

    fun safeLeveler(
        ax: Float,
        ay: Float,
        az: Float,
        prevAngle: Float,
        alpha: Float = 0.15f
    ): FloatArray {
        if (!isLoaded) return floatArrayOf(prevAngle, 0f)
        return runCatching { smoothLeveler(ax, ay, az, prevAngle, alpha) }
            .getOrNull()
            ?.takeIf { it.size == 2 }
            ?: floatArrayOf(prevAngle, 0f)
    }

    fun safeLevelerMetrics(orientation: Int, length: Float): FloatArray {
        if (!isLoaded) {
            val normalized = ((orientation % 360) + 360) % 360
            val o = normalized % 90
            val isLevel = if (o < 2 || (90 - o) < 2) 1f else 0f
            val isLandscape = if (normalized in 45..134 || normalized in 225..314) 1f else 0f
            val radians = -((normalized.toFloat() / 180f) * kotlin.math.PI.toFloat())
            return floatArrayOf(
                isLevel,
                isLandscape,
                kotlin.math.cos(radians) * length,
                kotlin.math.sin(radians) * length
            )
        }
        return runCatching { levelerMetrics(orientation, length) }
            .getOrNull()
            ?.takeIf { it.size == 4 }
            ?: floatArrayOf(0f, 0f, length, 0f)
    }

    fun safeExifTransform(orientation: Int): IntArray {
        if (!isLoaded) return intArrayOf(0, 0)
        return runCatching { exifTransform(orientation) }
            .getOrNull()
            ?.takeIf { it.size == 2 }
            ?: intArrayOf(0, 0)
    }
}
