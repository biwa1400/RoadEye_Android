package com.stc.dabin.camera_ai.fragments

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.RequiresApi
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.stc.dabin.camera_ai.BottomSheetController
import com.stc.dabin.camera_ai.CameraController
import com.stc.dabin.camera_ai.CameraGestureController
import com.stc.dabin.camera_ai.Recorder
import com.stc.dabin.camera_ai.SFTPHelper
import com.stc.dabin.camera_ai.YOLODecoder
import com.stc.dabin.camera_ai.databinding.FragmentCameraBinding
import com.stc.dabin.camera_ai.YoLoHelper
import getNetworkType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors.newSingleThreadScheduledExecutor
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

@ExperimentalCamera2Interop
class CameraFragment : Fragment() {

    // ViewBinding for the fragment layout
    private var _binding: FragmentCameraBinding? = null
    private val binding get() = _binding!!

    // Controllers for camera, bottom sheet, gestures, and YOLO inference
    private lateinit var cameraController: CameraController
    private  lateinit var  recoder: Recorder

    private lateinit var bottomSheetController: BottomSheetController
    private lateinit var gestureController: CameraGestureController
    private lateinit var yoloHelper: YoLoHelper
    private lateinit var sftpHelper: SFTPHelper
    private var schedulerUpload: ScheduledExecutorService? = null

    private val inferenceMutex = Mutex()

    private var justOnce = true



    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        System.loadLibrary("opencv_java4")
        // Asynchronously create YOLO helper instance
        lifecycleScope.launch {
            yoloHelper = YoLoHelper.create(requireContext(), "best_float16.tflite")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // Inflate the layout using ViewBinding
        _binding = FragmentCameraBinding.inflate(inflater, container, false)
        return binding.root
    }

    @SuppressLint("ServiceCast")
    @RequiresApi(Build.VERSION_CODES.R)
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Initialize controllers
        cameraController = CameraController(viewLifecycleOwner, binding.viewFinder)
        recoder = Recorder(requireContext(),cameraController)
        bottomSheetController = BottomSheetController(
            binding.bottomSheetLayout.root,
            {
                recoder.triggerLoopRecording(30_000)
            },  // Placeholder for callbacks
            {
                recoder.stopLoopRecording()
            }
        )
        gestureController = CameraGestureController(
            binding.root.context,
            cameraController,
            binding.root,
            binding.bottomSheetLayout.root
        )

        // Set ImageAnalysis callback for each frame
        cameraController.setAnalyzer { imageProxy ->
            lifecycleScope.launch {
                if (justOnce) {
                    justOnce = true

                    if (::yoloHelper.isInitialized) {
                        val timeStamp: Long = imageProxy.imageInfo.timestamp

                        // 使用 Mutex 锁住推理部分，确保同一时间只有一个协程运行
                        inferenceMutex.withLock {
                            val startTime = System.nanoTime()
                            val results = yoloHelper.run(imageProxy)
                            recoder.addResult(results, timeStamp)
                            val endTime = System.nanoTime()
                            val lastRunTimeMs = (endTime - startTime) / 1_000_000

                            // 更新 UI
                            withContext(Dispatchers.Main) {
                                bottomSheetController.setInferenceTimeVal(lastRunTimeMs)
                                val mappedResults = YOLODecoder.mapToOriginal(
                                    results,
                                    imageProxy.width,
                                    imageProxy.height
                                )
                                binding.overlay.detections = mappedResults
                                binding.overlay.imageWidth = imageProxy.width
                                binding.overlay.imageHeight = imageProxy.height
                                binding.overlay.invalidate()
                            }
                        }
                    }

                    // 关闭 ImageProxy
                    imageProxy.close()
                }
            }
        }

        // Start the camera preview

        cameraController.startCamera()
        bottomSheetController.init()

        // sftpStart
        sftpHelper = SFTPHelper("camera_ai", "70.34.221.211", "q4k9m5w6")
        schedulerUpload = newSingleThreadScheduledExecutor()
        val taskUpload = Runnable {

           when (getNetworkType(requireContext())) {
                "WIFI" -> {
                    Log.d("testUpdate","do it now")
                    ftpUpload()
                }

                else -> {}
            }
        }
        schedulerUpload?.scheduleWithFixedDelay(taskUpload, 0, 1, TimeUnit.SECONDS)

    }

    override fun onDestroyView() {
        super.onDestroyView()
        // Clear binding to avoid memory leaks
        _binding = null
        cameraController.release()
    }

    override fun onResume() {
        super.onResume()
        requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    }

    override fun onPause() {
        super.onPause()
        requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    private fun ftpUpload(){
        try {
            sftpHelper.connect()
            val recordDir = File(requireContext().filesDir, "recordvideo")
            recordDir.listFiles()?.forEach { file ->
                if (file.isFile && file.extension == "mp4") {

                    val base = file.nameWithoutExtension

                    val mp4Path = File(recordDir, "$base.mp4").absolutePath
                    val jsonPath = File(recordDir, "$base.json").absolutePath

                    Log.d("testUpdate",mp4Path)

                    try {
                        sftpHelper.uploadFileToSftp("files/", mp4Path)
                        sftpHelper.uploadFileToSftp("files/", jsonPath)
                        File(mp4Path).delete()
                        File(jsonPath).delete()
                    }catch (e: Exception) {
                        Log.e("testUpdate", "发生异常: ${e.message}")
                        e.printStackTrace()
                    }




                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            sftpHelper.disconnect()
        }
    }



}
