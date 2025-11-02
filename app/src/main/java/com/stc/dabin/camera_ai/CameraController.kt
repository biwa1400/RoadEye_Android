package com.stc.dabin.camera_ai

import android.hardware.camera2.CaptureRequest
import android.hardware.display.DisplayManager
import android.os.Build
import android.util.Log
import android.util.Size
import android.view.Surface
import androidx.annotation.RequiresApi
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors



@ExperimentalCamera2Interop
class CameraController(
    private val lifecycleOwner: LifecycleOwner,
    private val previewView: PreviewView
) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var camera2Control: Camera2CameraControl? = null
    private var cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private var preview: Preview? = null
    private var imageAnalyzer: ImageAnalysis? = null

    // record videos
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null

    /** Callback for each frame from ImageAnalysis */
    private var imageAnalyzerCallback: ((ImageProxy) -> Unit)? = null



    /** Initialize CameraX and bind use cases */
    @RequiresApi(Build.VERSION_CODES.R)
    fun startCamera() {
        ProcessCameraProvider.getInstance(previewView.context).apply {
            addListener({
                cameraProvider = get()
                bindCameraUseCases()
                setFocus(0.0f)
            }, ContextCompat.getMainExecutor(previewView.context))
        }
    }

    /** Set ImageAnalysis callback */
    fun setAnalyzer(callback: (ImageProxy) -> Unit) {
        imageAnalyzerCallback = callback
        imageAnalyzer?.setAnalyzer(cameraExecutor, callback)
    }

    /** Zoom control */
    fun setZoom(zoomLevel: Float) {
        camera?.cameraControl?.setZoomRatio(zoomLevel)
    }

    /** Focus control */
    fun setFocus(focusDistance: Float) {
        val options = CaptureRequestOptions.Builder()
            // Disable auto-focus
            .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
            // Set manual focus distance
            .setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, focusDistance)
            .build()

        // Apply the CaptureRequestOptions to the camera
        camera2Control?.captureRequestOptions = options
    }


    /** Release resources */
    fun release() {
        cameraExecutor.shutdown()
        cameraProvider?.unbindAll()
    }

    /** Internal: bind Preview, ImageAnalysis, VideoCapture */
    @RequiresApi(Build.VERSION_CODES.R)
    private fun bindCameraUseCases() {
        val provider = cameraProvider ?: return
        val selector = CameraSelector.DEFAULT_BACK_CAMERA

        // Preview
        preview = Preview.Builder()
            .build()
            .apply { surfaceProvider = previewView.surfaceProvider }
        previewView.scaleType = PreviewView.ScaleType.FIT_CENTER




        // ImageAnalysis
        imageAnalyzer = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
            .also { analysis ->
                imageAnalyzerCallback?.let { callback ->
                    analysis.setAnalyzer(cameraExecutor, callback)
                }
            }


        // VideoCapture
        val recorder = Recorder.Builder()
            .setQualitySelector(QualitySelector.from(Quality.HD))
            .build()
        videoCapture = VideoCapture.withOutput(recorder)



        // Unbind previous and bind new
        runCatching {
            provider.unbindAll()
            camera = provider.bindToLifecycle(
                lifecycleOwner,
                selector,
                preview,
                imageAnalyzer,
                videoCapture
            )
            camera2Control = camera?.cameraControl?.let { Camera2CameraControl.from(it) }
        }.onFailure { Log.e("CameraController", "Failed to bind use cases", it) }
    }

    // recording
    fun startRecording(outputFile: File, onEvent: (VideoRecordEvent) -> Unit) {
        val vc = videoCapture ?: return
        val outputOptions = FileOutputOptions.Builder(outputFile).build()

        recording = vc.output
            .prepareRecording(previewView.context, outputOptions)
            .start(ContextCompat.getMainExecutor(previewView.context), onEvent)
    }

    fun stopRecording() {
        recording?.stop()
        recording = null
    }



}
