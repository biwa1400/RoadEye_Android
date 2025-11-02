package com.stc.dabin.camera_ai

import android.R
import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.android.gms.tflite.client.TfLiteInitializationOptions
import com.google.android.gms.tflite.gpu.support.TfLiteGpu
import com.google.android.gms.tflite.java.TfLite
import com.qualcomm.qti.QnnDelegate
import kotlinx.coroutines.suspendCancellableCoroutine
import org.tensorflow.lite.InterpreterApi
import org.tensorflow.lite.InterpreterApi.Options.TfLiteRuntime
import org.tensorflow.lite.gpu.GpuDelegateFactory
import org.tensorflow.lite.nnapi.NnApiDelegate
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException


enum class LiteRTAccelerator {
    CPU, GPU, NNAPI, TPU
}

class LiteRTHelper(private val context: Context) {

    // Lazy initialization of TfLite
    private val initializeTask: Task<Void> by lazy {
        TfLiteGpu.isGpuDelegateAvailable(context).continueWithTask { task ->
            val enableGpu = task.result
            TfLite.initialize(
                context,
                TfLiteInitializationOptions.builder()
                    .setEnableGpuDelegateSupport(enableGpu)
                    .build()
            )
        }
    }

    // Interpreter instance
    var interpreter: InterpreterApi? = null
        private set

    private var nnapiDelegate: NnApiDelegate? = null


    /**
     * Create Interpreter asynchronously using coroutine by providing a .tflite filename
     */
    suspend fun createInterpreterAsync(
        modelFilename: String,
        accelerator: LiteRTAccelerator = LiteRTAccelerator.GPU
    ): InterpreterApi {
        val modelBuffer = loadModelFile(context, modelFilename)
        return createInterpreterAsync(modelBuffer, accelerator)
    }

    /**
     * Internal suspend function that creates Interpreter from MappedByteBuffer
     */
    private suspend fun createInterpreterAsync(
        modelBuffer: MappedByteBuffer,
        accelerator: LiteRTAccelerator
    ): InterpreterApi = suspendCancellableCoroutine { cont ->

        // If interpreter already exists, return it directly
        interpreter?.let {
            cont.resume(it)
            return@suspendCancellableCoroutine
        }

        // Initialize TfLite
        initializeTask.addOnSuccessListener {
            try {
                val options = InterpreterApi.Options()
                options.setRuntime(TfLiteRuntime.PREFER_SYSTEM_OVER_APPLICATION)

                when (accelerator) {
                    LiteRTAccelerator.CPU -> {
                        // Default CPU, no delegate
                    }
                    LiteRTAccelerator.GPU -> {
                        // Use GpuDelegateFactory (official recommended)
                        options.addDelegateFactory(GpuDelegateFactory())
                    }
                    LiteRTAccelerator.NNAPI -> {
                        nnapiDelegate = NnApiDelegate()
                        options.addDelegate(nnapiDelegate)
                    }
                    LiteRTAccelerator.TPU -> {
                        options.addDelegateFactory(QnnDelegateFactory(context))
                    }
                }

                val createdInterpreter = InterpreterApi.create(modelBuffer, options)
                interpreter = createdInterpreter
                cont.resume(createdInterpreter)

            } catch (e: Exception) {
                Log.e("LiteRTHelper", "Cannot create interpreter", e)
                cont.resumeWithException(e)
            }

        }.addOnFailureListener { e ->
            Log.e("LiteRTHelper", "TfLite initialization failed", e)
            cont.resumeWithException(e)
        }

        // Release resources if coroutine is cancelled
        cont.invokeOnCancellation { close() }
    }

    /**
     * Run the model with input and output buffers
     */
    // 保存上一次模型运行的耗时（毫秒）
    var lastRunTimeMs: Long = 0
        private set

    fun runModel(inputBuffer: Any, outputBuffer: Any) {
        val interp = interpreter
        if (interp == null) {
            Log.e("LiteRTHelper", "Interpreter is null")
            lastRunTimeMs = 0
            return
        }
        try {
            val startTime = System.nanoTime() // 开始计时
            interp.run(inputBuffer, outputBuffer)
            val endTime = System.nanoTime() // 结束计时
            lastRunTimeMs = (endTime - startTime) / 1_000_000 // 转换为毫秒
        } catch (e: Exception) {
            Log.e(
                "LiteRTHelper",
                "Error running interpreter. Input: $inputBuffer, Output: $outputBuffer",
                e
            )
            lastRunTimeMs = 0
        }
    }


    /**
     * Close interpreter and release delegates
     */
    fun close() {
        interpreter?.close()
        interpreter = null

        nnapiDelegate?.close()
        nnapiDelegate = null
    }

    /**
     * Companion object utility: load a .tflite model from assets as MappedByteBuffer
     */
    companion object {
        fun loadModelFile(context: Context, filename: String): MappedByteBuffer =
            context.assets.openFd(filename).use { fd ->
                FileInputStream(fd.fileDescriptor).channel.map(
                    FileChannel.MapMode.READ_ONLY,
                    fd.startOffset,
                    fd.declaredLength
                )
            }
    }
}
