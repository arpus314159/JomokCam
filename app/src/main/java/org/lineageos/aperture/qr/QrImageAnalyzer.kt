package org.lineageos.aperture.qr

import android.content.Context
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.lineageos.aperture.RustCore
import org.lineageos.aperture.models.QrResult
import zxingcpp.BarcodeReader

class QrImageAnalyzer(
    private val context: Context,
    private val coroutineScope: CoroutineScope,
) : ImageAnalysis.Analyzer {
    private val reader by lazy {
        BarcodeReader().apply {
            options.tryInvert = true
            options.tryRotate = true
        }
    }

    private val qrTextClassifier by lazy { QrTextClassifier(context) }

    private val _qrResult = MutableStateFlow<QrResult?>(null)
    val qrResult = _qrResult.filterNotNull()

    private val _luminanceStats = MutableStateFlow(floatArrayOf(0f, 0f, 0f))
    val luminanceStats = _luminanceStats.asStateFlow()

    private var frameCounter = 0

    override fun analyze(image: ImageProxy) {
        image.use {
            if (_qrResult.value != null) {
                return
            }

            analyzeFrameWithRust(image)
            processResults(reader.read(image))
        }
    }

    fun dismissResult() {
        _qrResult.value = null
    }

    private fun analyzeFrameWithRust(image: ImageProxy) {
        val buffer = image.planes.firstOrNull()?.buffer?.duplicate() ?: return
        val size = buffer.remaining()
        if (size <= 0) {
            return
        }

        val yBytes = ByteArray(size)
        buffer.get(yBytes)

        val stats = RustCore.safeLuminanceStats(yBytes)
        _luminanceStats.value = stats

        frameCounter++
        if (frameCounter % 30 == 0) {
            val hist = RustCore.safeHistogram(yBytes)
            Log.d(
                "RustCore",
                "avg=${stats[0]} under=${stats[1]} over=${stats[2]} dark0=${hist[0]}"
            )
        }
    }

    private fun processResults(results: List<BarcodeReader.Result>) {
        results.firstOrNull()?.let { result ->
            coroutineScope.launch(Dispatchers.IO) {
                val qrResult = qrTextClassifier.classify(result)
                _qrResult.emit(qrResult)
            }
        }
    }
}
