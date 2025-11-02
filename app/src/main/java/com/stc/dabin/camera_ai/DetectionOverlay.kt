package com.stc.dabin.camera_ai

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Matrix
import android.util.AttributeSet
import android.view.View
import androidx.camera.view.PreviewView

class DetectionOverlay @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var detections: List<Detection> = emptyList()
    var imageWidth: Int = 0       // Camera frame width
    var imageHeight: Int = 0      // Camera frame height
    var previewView: PreviewView? = null  // Set this from Fragment

    private val paintBox = Paint().apply {
        color = Color.GREEN
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    private val paintText = Paint().apply {
        color = Color.BLACK
        textSize = 36f
        style = Paint.Style.FILL
    }

    private val paintTextBg = Paint().apply {
        color = Color.GREEN
        style = Paint.Style.FILL
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (imageWidth == 0 || imageHeight == 0) return

        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()
        val viewRatio = viewWidth / viewHeight
        val imageRatio = imageWidth.toFloat() / imageHeight

        // 计算缩放比例和黑边偏移
        val scale: Float
        val offsetX: Float
        val offsetY: Float
        if (viewRatio > imageRatio) {
            // 黑边在左右
            scale = viewHeight / imageHeight
            offsetX = (viewWidth - imageWidth * scale) / 2f
            offsetY = 0f
        } else {
            // 黑边在上下
            scale = viewWidth / imageWidth
            offsetX = 0f
            offsetY = (viewHeight - imageHeight * scale) / 2f
        }

        // 绘制检测框
        for (det in detections) {
            val left   = det.bbox.left   * imageWidth * scale + offsetX
            val top    = det.bbox.top    * imageHeight * scale + offsetY
            val right  = det.bbox.right  * imageWidth * scale + offsetX
            val bottom = det.bbox.bottom * imageHeight * scale + offsetY

            // 画框
            canvas.drawRect(left, top, right, bottom, paintBox)

            // 画文字背景
            val label = "${det.label}:${"%.2f".format(det.score)}"
            val textWidth = paintText.measureText(label)
            val textHeight = paintText.textSize
            canvas.drawRect(left, top - textHeight - 8, left + textWidth, top, paintTextBg)

            // 画文字
            canvas.drawText(label, left, top - 8, paintText)
        }
    }

}
