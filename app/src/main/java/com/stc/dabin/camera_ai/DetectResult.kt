package com.stc.dabin.camera_ai

data class DetectResult(val results: MutableList<Detection>?,
                        val inferenceTime: Long,
                        val imageHeight: Int,
                        val imageWidth: Int,
                        val  time:Long,) {



}