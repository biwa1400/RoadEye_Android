package com.stc.dabin.camera_ai

import android.content.Context
import org.tensorflow.lite.Delegate
import org.tensorflow.lite.DelegateFactory
import com.qualcomm.qti.QnnDelegate
import org.tensorflow.lite.RuntimeFlavor

class QnnDelegateFactory(private val context: Context) : DelegateFactory {
    override fun create(runtimeFlavor: RuntimeFlavor?): Delegate? {
        val qnnOptions = QnnDelegate.Options()
        qnnOptions.setBackendType(QnnDelegate.Options.BackendType.HTP_BACKEND)


        // Set the backend and library path
        qnnOptions.setBackendType(QnnDelegate.Options.BackendType.HTP_BACKEND)
        qnnOptions.skelLibraryDir = context.applicationInfo?.nativeLibraryDir

        return QnnDelegate(qnnOptions)
    }
}