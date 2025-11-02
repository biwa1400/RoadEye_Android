package com.stc.dabin.camera_ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.YuvImage
import android.os.Build
import android.util.Log
import android.view.Surface
import androidx.annotation.RequiresApi
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.opencv.core.Core
import org.opencv.core.CvType
import org.tensorflow.lite.InterpreterApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.io.ByteArrayOutputStream
import androidx.core.graphics.createBitmap
import kotlinx.serialization.json.Json


const val USE_REMOTE_DEVICE: Boolean = false

class YoLoHelper private constructor(
    val context: Context,
    public val liteRtHelper: LiteRTHelper,
    private val interpreter: InterpreterApi
) {

    private val remoteDelegate: RemoteDelegate by lazy {
        RemoteDelegate("10.122.2.202", 12345)
    }



    companion object {
        suspend fun create(
            context: Context,
            modelFilename: String,
        ): YoLoHelper {
            val helper = LiteRTHelper(context)
            val interpreter = helper.createInterpreterAsync(modelFilename)
            return YoLoHelper(context,helper, interpreter)
        }
    }

    /**
     * 推理方法
     */

    @RequiresApi(Build.VERSION_CODES.R)
    suspend fun run(image: ImageProxy): List<Detection> {
        return if(USE_REMOTE_DEVICE){
            remoteProcess(image)
        }else{
            localProcess(image)
        }
    }

    private suspend fun remoteProcess(image:ImageProxy): List<Detection> {

        val returnStr = remoteDelegate.interp(imageProxyToJpegByte(image))
        Log.d("NetSocketClient","return:"+returnStr)
        val detections: List<Detection> = parseDetectionsFromJson(returnStr)
        return detections
    }


    @RequiresApi(Build.VERSION_CODES.R)
    private fun localProcess(image:ImageProxy): List<Detection> {
        // 1. 预处理 Bitmap -> FloatArray (normalized)
        val inputBuffer = imageProxyToByteBufferRGBA_OpenCV(image)
        val outputArray = Array(1) { Array(300) { FloatArray(6) } }

        liteRtHelper.runModel(inputBuffer =inputBuffer, outputBuffer = outputArray)
        val detections = YOLODecoder.decode (outputArray)


        return detections
    }

    @RequiresApi(Build.VERSION_CODES.R)
    fun imageProxyToByteBufferRGBA_OpenCV(
        image: ImageProxy,
        inputSize: Int = 640,
        reusableMat: Mat? = null
    ): ByteBuffer {
        // 1️⃣ ImageProxy -> Mat (RGBA)
        val plane = image.planes[0].buffer
        val pixels = ByteArray(plane.remaining())
        plane.get(pixels)

        val mat = reusableMat ?: Mat(image.height, image.width, CvType.CV_8UC4)
        mat.put(0, 0, pixels)

        // 2️⃣ rotation (保持原 rotation)
        val rotatedMat = Mat()
        when (image.imageInfo.rotationDegrees) {
            90 -> Core.rotate(mat, rotatedMat, Core.ROTATE_90_CLOCKWISE)
            180 -> Core.rotate(mat, rotatedMat, Core.ROTATE_180)
            270 -> Core.rotate(mat, rotatedMat, Core.ROTATE_90_COUNTERCLOCKWISE)
            else -> mat.copyTo(rotatedMat)
        }

        // 3️⃣ 长边等比缩放 + padding
        val width = rotatedMat.cols()
        val height = rotatedMat.rows()
        val scale = max(width.toFloat() / inputSize, height.toFloat() / inputSize)
        val newW = (width / scale).toInt()
        val newH = (height / scale).toInt()

        val resized = Mat()
        Imgproc.resize(rotatedMat, resized, Size(newW.toDouble(), newH.toDouble()))

        val padded = Mat.zeros(inputSize, inputSize, resized.type())
        val padX = (inputSize - newW) / 2
        val padY = (inputSize - newH) / 2
        val roi = Rect(padX, padY, newW, newH)
        resized.copyTo(padded.submat(roi))

        // 4️⃣ RGBA -> RGB
        val rgbMat = Mat()
        Imgproc.cvtColor(padded, rgbMat, Imgproc.COLOR_RGBA2RGB)

        // 5️⃣ Mat -> ByteBuffer (normalized)
        val byteBuffer = ByteBuffer.allocateDirect(inputSize * inputSize * 3 * 4)
        byteBuffer.order(ByteOrder.nativeOrder())

        val rgbPixels = ByteArray(inputSize * inputSize * 3)
        rgbMat.get(0, 0, rgbPixels)

        for (b in rgbPixels) {
            val v = (b.toInt() and 0xFF) / 255f
            byteBuffer.putFloat(v)
        }

        byteBuffer.rewind()
        return byteBuffer
    }



    @RequiresApi(Build.VERSION_CODES.R)
    fun imageProxyToByteBufferRGBA(image: ImageProxy, inputSize: Int = 640): ByteBuffer {
        val plane = image.planes[0].buffer
        plane.rewind()

        val byteBuffer = ByteBuffer.allocateDirect(1 * inputSize * inputSize * 3 * 4)
        byteBuffer.order(ByteOrder.nativeOrder())

        val width = image.width
        val height = image.height

        // 长边等比缩放，保证长边填满 inputSize
        val scale = max(width.toFloat() / inputSize, height.toFloat() / inputSize)
        val scaledWidth = inputSize * scale
        val scaledHeight = inputSize * scale

        // 计算 padding，短边居中
        val padX = (width - scaledWidth) / 2f
        val padY = (height - scaledHeight) / 2f

        val rotation = context.display.rotation // 保持 rotation 逻辑

        val pixels = ByteArray(plane.remaining())
        plane.get(pixels)

        for (j in 0 until inputSize) {
            for (i in 0 until inputSize) {
                val srcX: Int
                val srcY: Int

                // rotation + padding 映射
                when (rotation) {
                    Surface.ROTATION_90 -> {
                        srcX = ((i * scale + padX).toInt()).coerceIn(0, width - 1)
                        srcY = ((j * scale + padY).toInt()).coerceIn(0, height - 1)
                    }
                    Surface.ROTATION_0 -> {
                        srcX = ((j * scale + padX).toInt()).coerceIn(0, width - 1)
                        srcY = ((width - 1 - i * scale + padY).toInt()).coerceIn(0, height - 1)
                    }
                    Surface.ROTATION_270 -> {
                        srcX = ((width - 1 - i * scale + padX).toInt()).coerceIn(0, width - 1)
                        srcY = ((height - 1 - j * scale + padY).toInt()).coerceIn(0, height - 1)
                    }
                    Surface.ROTATION_180 -> {
                        srcX = ((height - 1 - j * scale + padX).toInt()).coerceIn(0, width - 1)
                        srcY = ((i * scale + padY).toInt()).coerceIn(0, height - 1)
                    }
                    else -> {
                        srcX = ((i * scale + padX).toInt()).coerceIn(0, width - 1)
                        srcY = ((j * scale + padY).toInt()).coerceIn(0, height - 1)
                    }
                }

                val index = (srcY * width + srcX) * 4
                val r = (pixels[index].toInt() and 0xFF).toFloat() / 255f
                val g = (pixels[index + 1].toInt() and 0xFF).toFloat() / 255f
                val b = (pixels[index + 2].toInt() and 0xFF).toFloat() / 255f

                byteBuffer.putFloat(r)
                byteBuffer.putFloat(g)
                byteBuffer.putFloat(b)
            }
        }

        byteBuffer.rewind()
        return byteBuffer
    }



    /**
     * Convert ImageProxy (YUV_420_888) to JPEG ByteArray
     */

    private fun imageProxyToJpegByte(image: ImageProxy, quality: Int = 90): ByteArray {
        val plane = image.planes[0].buffer
        val pixels = ByteArray(plane.remaining())
        plane.get(pixels)

        val bitmap = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888)
        bitmap.copyPixelsFromBuffer(ByteBuffer.wrap(pixels)) // 直接用 RGBA

        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
        image.close()
        return outputStream.toByteArray()
    }





}
