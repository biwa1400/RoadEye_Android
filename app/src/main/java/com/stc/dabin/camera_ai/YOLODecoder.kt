package com.stc.dabin.camera_ai

import android.graphics.RectF
import android.view.Surface
import kotlin.math.min

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive


data class Detection(
    val bbox: RectF,  // 左上角/右下角坐标
    val score: Float,
    val classId: Int,
    val label: String // COCO 类名
)

// 可序列化的版本
@Serializable
data class SerializableDetection(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val score: Float,
    val classId: Int,
    val label: String
)

// 转换函数（单个对象）
fun Detection.toSerializable(): SerializableDetection {
    return SerializableDetection(
        left = bbox.left,
        top = bbox.top,
        right = bbox.right,
        bottom = bbox.bottom,
        score = score,
        classId = classId,
        label = label
    )
}

fun parseDetectionsFromJson(jsonStr: String): List<Detection> {
    val root = Json.parseToJsonElement(jsonStr).jsonArray

    return root.map { element ->
        val obj = element.jsonObject
        val bbox = obj["bbox"]!!.jsonObject

        val left = bbox["left"]!!.jsonPrimitive.content.toFloat()
        val top = bbox["top"]!!.jsonPrimitive.content.toFloat()
        val right = bbox["right"]!!.jsonPrimitive.content.toFloat()
        val bottom = bbox["bottom"]!!.jsonPrimitive.content.toFloat()

        val score = obj["score"]!!.jsonPrimitive.content.toFloat()
        val classId = obj["classId"]!!.jsonPrimitive.content.toInt()
        val label = obj["label"]!!.jsonPrimitive.content

        Detection(
            bbox = RectF(left, top, right, bottom),
            score = score,
            classId = classId,
            label = label
        )
    }
}



// 扩展函数（列表）
fun List<Detection>.toSerializableList(): List<SerializableDetection> {
    return this.map { it.toSerializable() }
}

object YOLODecoder {

    private const val CONF_THRESHOLD = 0.2f  // 与 Python 中 conf_threshold 对应

    private val COCO_CLASSES = listOf(
        "person","crack","car","motorcycle","airplane","bus","train","truck","boat","traffic light",
        "fire hydrant","stop sign","parking meter","bench","bird","cat","dog","horse","sheep","cow",
        "elephant","bear","zebra","giraffe","backpack","umbrella","handbag","tie","suitcase","frisbee",
        "skis","snowboard","sports ball","kite","baseball bat","baseball glove","skateboard","surfboard","tennis racket","bottle",
        "wine glass","cup","fork","knife","spoon","bowl","banana","apple","sandwich","orange",
        "broccoli","carrot","hot dog","pizza","donut","cake","chair","couch","potted plant","bed",
        "dining table","toilet","tv","laptop","mouse","remote","keyboard","cell phone","microwave","oven",
        "toaster","sink","refrigerator","book","clock","vase","scissors","teddy bear","hair drier","toothbrush"
    )

    /**
     * Decode YOLO output
     * @param outputArray shape = [1, 300, 6] (x1, y1, x2, y2, score, class)
     * @param inputWidth 模型输入宽度
     * @param inputHeight 模型输入高度
     */
    fun decode(
        outputArray: Array<Array<FloatArray>>,
        confThreshold: Float = CONF_THRESHOLD,
        inputWidth: Int = 640,
        inputHeight: Int = 640
    ): List<Detection> {
        val detections = mutableListOf<Detection>()
        val batch = 0
        val numBoxes = outputArray[batch].size

        for (i in 0 until numBoxes) {
            val box = outputArray[batch][i]
            val score = box[4]
            val cls = box[5].toInt()

            if (score >= confThreshold) {
                val x0 = box[0].coerceIn(0f, 1f)
                val y0 = box[1].coerceIn(0f, 1f)
                val x1 = box[2].coerceIn(0f, 1f)
                val y1 = box[3].coerceIn(0f, 1f)
                val label = if (cls in COCO_CLASSES.indices) COCO_CLASSES[cls] else cls.toString()
                detections.add(Detection(RectF(x0, y0, x1, y1), score, cls, label))
            }
        }

        return detections
    }

    /**
     * 将检测框映射回原图
     * @param dets decode 后的检测结果
     * @param origWidth 原图宽度
     * @param origHeight 原图高度
     * @param inputSize 模型输入大小（正方形）
     */
    fun mapToOriginal(
        dets: List<Detection>,
        origWidth: Int,
        origHeight: Int,
        inputSize: Int = 640
    ): List<Detection> {
        // 横屏长边缩满 inputSize，计算缩放比例
        val scale = inputSize.toFloat() / origWidth   // 横向满屏
        val scaledH = origHeight * scale             // 缩放后的高度
        val padY = (inputSize - scaledH) / inputSize // 上下黑边占比

        return dets.map { det ->
            // 去掉上下黑边的比例映射
            val x0 = det.bbox.left
            val x1 = det.bbox.right
            val y0 = ((det.bbox.top - padY) / (1f - 2 * padY)).coerceIn(0f, 1f)
            val y1 = ((det.bbox.bottom - padY) / (1f - 2 * padY)).coerceIn(0f, 1f)

            det.copy(bbox = RectF(x0, y0, x1, y1))
        }
    }



}
