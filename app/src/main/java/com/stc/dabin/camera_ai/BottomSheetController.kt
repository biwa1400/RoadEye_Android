package com.stc.dabin.camera_ai

import android.graphics.Color
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetBehavior

class BottomSheetController(
    private val bottomSheetView: View,
    private val onStartRecord: () -> Unit,
    private val onStopRecord: () -> Unit,
    //private val objectDetectorHelperProvider: () -> ObjectDetectorHelper
) {
    private val recordButton by lazy { bottomSheetView.findViewById<Button>(R.id.record_button) }
    private val thresholdMinus by lazy { bottomSheetView.findViewById<ImageButton>(R.id.threshold_minus) }
    private val thresholdPlus by lazy { bottomSheetView.findViewById<ImageButton>(R.id.threshold_plus) }
    private val maxResultsMinus by lazy { bottomSheetView.findViewById<ImageButton>(R.id.max_results_minus) }
    private val maxResultsPlus by lazy { bottomSheetView.findViewById<ImageButton>(R.id.max_results_plus) }
    private val thresholdValue by lazy { bottomSheetView.findViewById<TextView>(R.id.threshold_value) }
    private val maxResultsValue by lazy { bottomSheetView.findViewById<TextView>(R.id.max_results_value) }
    private val inferenceTimeVal by lazy { bottomSheetView.findViewById<TextView>(R.id.inference_time_val) }

    fun setInferenceTimeVal(timeMs: Long) {
        inferenceTimeVal.text = "$timeMs ms"
    }

    fun init() {
        // Record button click
        recordButton.setOnClickListener {
            val button = it as Button
            if (button.text == "Start") { // 或者使用 string 资源
                button.text = "Stop"
                button.setBackgroundColor(Color.RED)
                onStartRecord()
            } else {
                button.text = "Start"
                button.setBackgroundColor(Color.GREEN)
                onStopRecord()
            }
        }

        // Threshold buttons
        thresholdMinus.setOnClickListener {

        }
        thresholdPlus.setOnClickListener {

        }

        // Max results buttons
        maxResultsMinus.setOnClickListener {

        }
        maxResultsPlus.setOnClickListener {

        }

        // Expand bottom sheet on double-tap (optional)
        bottomSheetView.setOnClickListener {
            val behavior = BottomSheetBehavior.from(bottomSheetView)
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
        }

        // 初始化 UI
        updateControlsUi()
    }


    private fun updateControlsUi() {
        /*
        val detector = objectDetectorHelperProvider()
        thresholdValue.text = String.format("%.2f", detector.threshold)
        maxResultsValue.text = detector.maxResults.toString()
         */
    }
}
