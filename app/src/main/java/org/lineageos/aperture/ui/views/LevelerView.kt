package org.lineageos.aperture.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.hardware.SensorManager
import android.util.AttributeSet
import android.view.OrientationEventListener
import android.view.OrientationEventListener.ORIENTATION_UNKNOWN
import android.view.View
import org.lineageos.aperture.R
import org.lineageos.aperture.RustCore
import kotlin.math.min
import kotlin.math.roundToInt

class LevelerView(context: Context, attributeSet: AttributeSet?) : View(context, attributeSet) {
    private var currentOrientation = ORIENTATION_UNKNOWN
    private val orientationEventListener = runCatching {
        object : OrientationEventListener(context, SensorManager.SENSOR_DELAY_UI) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) {
                    return
                }

                currentOrientation = orientation
                postInvalidate()
            }
        }
    }.getOrNull()

    private val defaultLevelPaint = Paint().apply {
        isAntiAlias = true
        strokeWidth = 4f
        style = Paint.Style.STROKE
        color = 0x7FFFFFFF
    }

    private val defaultBasePaint = Paint().apply {
        isAntiAlias = true
        strokeWidth = 4f
        style = Paint.Style.STROKE
        color = 0x7FFFFFFF
    }

    private val highlightPaint = Paint().apply {
        isAntiAlias = true
        strokeWidth = 4f
        style = Paint.Style.STROKE
        color = context.getColor(R.color.yellow)
    }

    override fun setVisibility(visibility: Int) {
        super.setVisibility(visibility)

        if (visibility == VISIBLE) {
            orientationEventListener?.enable()
        } else {
            orientationEventListener?.disable()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        currentOrientation.takeUnless { it == ORIENTATION_UNKNOWN }?.let {
            val length = (min(width, height) * RELATIVE_LINE_LENGTH).roundToInt().toFloat()
            val metrics = RustCore.safeLevelerMetrics(it, length)
            val isLevel = metrics[0] == 1f
            val isLandscape = metrics[1] == 1f

            drawBase(canvas, isLevel, isLandscape)

            if (!isLevel) {
                drawLevelLine(canvas, metrics[2], metrics[3])
            }
        }
    }

    private fun drawBase(canvas: Canvas, isLevel: Boolean, isLandscape: Boolean) {
        val xLen = if (isLandscape) RELATIVE_BASE_LENGTH_Y else RELATIVE_BASE_LENGTH_X
        val yLen = if (isLandscape) RELATIVE_BASE_LENGTH_X else RELATIVE_BASE_LENGTH_Y

        val xLength = (min(width, height) * xLen)
        val yLength = (min(width, height) * yLen)

        val wCenter = width / 2
        val hCenter = height / 2

        val paint = if (isLevel) highlightPaint else defaultBasePaint

        canvas.drawLine(
            (wCenter - xLength).toFloat(),
            hCenter.toFloat(),
            (wCenter + xLength).toFloat(),
            hCenter.toFloat(),
            paint
        )
        canvas.drawLine(
            wCenter.toFloat(),
            (hCenter - yLength).toFloat(),
            wCenter.toFloat(),
            (hCenter + yLength).toFloat(),
            paint
        )
    }

    private fun drawLevelLine(canvas: Canvas, wOffset: Float, hOffset: Float) {
        val wCenter = width / 2
        val hCenter = height / 2

        canvas.drawLine(
            wCenter - wOffset,
            hCenter - hOffset,
            wCenter + wOffset,
            hCenter + hOffset,
            defaultLevelPaint
        )
    }

    companion object {
        private const val RELATIVE_LINE_LENGTH = 0.15
        private const val RELATIVE_BASE_LENGTH_X = 0.15
        private const val RELATIVE_BASE_LENGTH_Y = 0.01
    }
}
