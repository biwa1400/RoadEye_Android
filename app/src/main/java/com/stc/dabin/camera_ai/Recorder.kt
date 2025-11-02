package com.stc.dabin.camera_ai

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.video.VideoRecordEvent
import com.yourpackage.location.ContinuousLocationHelper
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
class Recorder
    (private val context: Context, private val cameraController: CameraController) {

    // Flag to indicate whether the recorder is in looping mode
    private var isLooping = false

    // Flag to indicate whether a recording segment is currently active
    private var isRecording = false

    // Handler to schedule stopping and starting recording segments on the main thread
    private val handler = Handler(Looper.getMainLooper())

    private var latitude: Double =0.0;
    private var longitude: Double =0.0;

    private var isFirstFrame: Boolean = false;
    private var isRecordLocation: Boolean = false;
    private var baseTimestamp: Long = 0;

    private var durationMs:Long = 1_000;


    @Serializable
    data class DetectionSerializable(
        val timeStamp: Long,
        val lat: Double,
        val lon: Double,
        val results:List<SerializableDetection>
    )

    private var detectionsList: MutableList<DetectionSerializable>? = null



    private val locationHelper = ContinuousLocationHelper(context){latitude_input,longitude_input ->
        latitude= latitude_input
        longitude= longitude_input

    }

    init {
        locationHelper.startLocationUpdates()
        cleanPendingFiles(context)
    }

    /** -----------------------------
     * Internal function: record a single segment
     * @param durationMs Segment duration in milliseconds
     * ----------------------------- */
    public fun addResult(detections:List<Detection>,timeStamp:Long){
        if (isFirstFrame){
            baseTimestamp = timeStamp
            isFirstFrame = false
            return
        }

        if(!isRecordLocation){
            if(latitude==0.0 || longitude==0.0)
                return
            detectionsList?.add(DetectionSerializable(timeStamp-baseTimestamp,latitude,longitude,detections.toSerializableList()))
            isRecordLocation = true
        }

        if(detections.isEmpty()) return
        detectionsList?.add(DetectionSerializable(timeStamp-baseTimestamp,latitude,longitude,detections.toSerializableList()))
    }

    private fun getFileNane2(): String {
        val timestamp = SimpleDateFormat("yyMMddHHmmss", Locale.getDefault()).format(Date())
        val locationinfo = formatLatLng(latitude,longitude)
        val fileName =timestamp+"_"+locationinfo
        return fileName
    }

    private fun getFileNane(): String {
        val fileName = SimpleDateFormat("yyyy_MM_dd_HH_mm_ss", Locale.getDefault()).format(System.currentTimeMillis())
        return fileName
    }

    private fun startSingleRecording(){
        //1. generate file names
       val fileName = getFileNane()

        //2. set is first frame
        isFirstFrame=true

        isRecordLocation = false

        //3. create Result list
        detectionsList = mutableListOf()



        //3. startSingleVideoRecording
        startSingleVideoRecording(fileName)


    }

    private fun singleRecordingFinished(fileName: String){

        //1.write to json file
        val jsonString = Json.encodeToString(detectionsList)
        val dir = File(context.filesDir, "recordvideo")
        if (!dir.exists()) {
            dir.mkdirs()
        }

        val file = File(dir, "$fileName.json")
        file.writeText(jsonString)

        //1. change pending file name
        val recordDir = File(context.filesDir, "recordvideo")
        if (!recordDir.exists()) recordDir.mkdirs()
        val oldFile = File(recordDir, "$fileName.mp4.pending")
        val newFile = File(recordDir, "$fileName.mp4")

        val success = oldFile.renameTo(newFile)
        if (success) {
            Log.d("FileRename", "File renamed successfully")
        } else {
            Log.e("FileRename", "Failed to rename file")
        }

        if (isLooping) startSingleRecording()





    }



    private fun startSingleVideoRecording(fileName: String) {
        if (!isLooping) return


        // Save to app-private folder "recordvideo"
        val recordDir = File(context.filesDir, "recordvideo")
        if (!recordDir.exists()) recordDir.mkdirs()
        val file = File(recordDir, fileName+".mp4"+".pending")

        // Start recording using CameraController
        cameraController.startRecording(file) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {

                    Log.d("VideoRecorder", "Recording started: $fileName")
                    isRecording = true

                    // Schedule stopping this segment and starting the next one after durationMs
                    handler.postDelayed({
                        stopSingleRecording()
                    }, durationMs)
                }
                is VideoRecordEvent.Finalize -> {
                    Log.d("VideoRecorder", "Recording saved: ${event.outputResults.outputUri}")
                    singleRecordingFinished(fileName)
                    isRecording = false
                }
            }
        }
    }

    /** -----------------------------
     * Internal function: stop the current recording segment
     * ----------------------------- */
    private fun stopSingleRecording() {
        if (!isRecording) return
        cameraController.stopRecording()
    }

    /** -----------------------------
     * External function: trigger continuous loop recording
     * @param segmentDurationMs Duration of each segment in milliseconds (default 60 seconds)
     * ----------------------------- */
    fun triggerLoopRecording(segmentDurationMs: Long = 60_000) {
        if (isLooping) return

        durationMs = segmentDurationMs.coerceAtLeast(1_000L) // Minimum 1 second per segment
        isLooping = true
        startSingleRecording()
    }

    /** -----------------------------
     * External function: stop continuous loop recording
     * ----------------------------- */
    fun stopLoopRecording() {
        isLooping = false
        if (isRecording) stopSingleRecording()
    }

    private fun  formatLatLng(lat: Double, lng: Double): String {
        // 纬度
        val latDegree = kotlin.math.abs(lat).toInt()               // 整数部分
        val latDecimal = ((kotlin.math.abs(lat) - latDegree) * 1_000_000).toInt()  // 小数部分乘 1_000_000
        val latHemisphere = if (lat >= 0) "N" else "S"

        // 经度
        val lngDegree = kotlin.math.abs(lng).toInt()
        val lngDecimal = ((kotlin.math.abs(lng) - lngDegree) * 1_000_000).toInt()
        val lngHemisphere = if (lng >= 0) "E" else "W"

        // 拼接字符串，保持小数部分六位
        val latStr = "%d%s%06d".format(latDegree, latHemisphere, latDecimal)
        val lngStr = "%d%s%06d".format(lngDegree, lngHemisphere, lngDecimal)

        return "${latStr}_${lngStr}"
    }

    private fun cleanPendingFiles(context: Context) {
        // 创建目录
        val recordDir = File(context.filesDir, "recordvideo")
        if (!recordDir.exists()) recordDir.mkdirs()

        // 删除所有以 .pending 结尾的文件
        recordDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".pending")) {
                val deleted = file.delete()
                if (deleted) {
                    Log.d("CleanPending", "Deleted: ${file.name}")
                } else {
                    Log.e("CleanPending", "Failed to delete: ${file.name}")
                }
            }
        }
    }

}
