package com.stc.dabin.camera_ai

import android.annotation.SuppressLint
import android.content.Context
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import com.google.android.material.bottomsheet.BottomSheetBehavior

@SuppressLint("ClickableViewAccessibility")
@OptIn(ExperimentalCamera2Interop::class)
class CameraGestureController(
    context: Context,
    private val cameraController: CameraController,
    private val view: View,          // 直接传入要监听的 View
    private val bottomSheet: View?   // BottomSheet
) {

    private var currentZoom = 1f

    private val scaleGestureDetector = ScaleGestureDetector(context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val newZoom = (currentZoom * detector.scaleFactor)
                    .coerceIn(1f, 10f)
                cameraController.setZoom(newZoom)
                currentZoom = newZoom
                return true
            }
        })

    private val gestureDetector = GestureDetector(context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                bottomSheet?.let {
                    val behavior = BottomSheetBehavior.from(it)
                    behavior.state = BottomSheetBehavior.STATE_EXPANDED
                }
                return true
            }
        })

    init {
        // 直接在构造里绑定触摸监听
        view.setOnTouchListener { _, event ->
            scaleGestureDetector.onTouchEvent(event)
            gestureDetector.onTouchEvent(event)
            true
        }
    }
}
