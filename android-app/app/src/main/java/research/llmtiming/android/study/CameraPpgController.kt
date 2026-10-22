package research.llmtiming.android.study

import android.content.Context
import android.os.SystemClock
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class CameraPpgController(
    private val processor: PpgProcessor,
    private val onSample: (mean: Double, peak: Boolean) -> Unit
) {
    private val executor = Executors.newSingleThreadExecutor()
    private var camera: Camera? = null
    private var provider: ProcessCameraProvider? = null
    private val analyzing = AtomicBoolean(true)

    fun start(owner: LifecycleOwner, context: Context, previewView: PreviewView, onReady: (Boolean) -> Unit) {
        previewView.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        previewView.scaleType = PreviewView.ScaleType.FILL_CENTER
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val cameraProvider = future.get()
                provider = cameraProvider
                val preview = Preview.Builder().build()
                preview.setSurfaceProvider(previewView.getSurfaceProvider())
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                    .setTargetResolution(Size(320, 240))
                    .build()
                analysis.setAnalyzer(executor) { image ->
                    if (analyzing.get()) {
                        val mean = meanLuma(image)
                        val peak = processor.add(SystemClock.elapsedRealtime(), mean)
                        onSample(mean, peak)
                    }
                    image.close()
                }
                cameraProvider.unbindAll()
                camera = cameraProvider.bindToLifecycle(
                    owner,
                    backCameraWithFlash(),
                    preview,
                    analysis
                )
                try {
                    camera?.cameraControl?.enableTorch(true)
                } catch (_: Exception) {
                }
                onReady(true)
            } catch (_: Exception) {
                onReady(false)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun setCapturing(active: Boolean) {
        analyzing.set(active)
    }

    fun setTorch(on: Boolean) {
        try {
            camera?.cameraControl?.enableTorch(on)
        } catch (_: Exception) {
        }
    }

    fun stop() {
        analyzing.set(false)
        setTorch(false)
        try {
            provider?.unbindAll()
        } catch (_: Exception) {
        }
        camera = null
    }

    fun shutdown() {
        stop()
        executor.shutdown()
    }

    companion object {
        private fun backCameraWithFlash(): CameraSelector {
            return CameraSelector.Builder()
                .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                .addCameraFilter { infos ->
                    val withFlash = infos.filter { it.hasFlashUnit() }
                    withFlash.ifEmpty { infos }
                }
                .build()
        }

        fun meanLuma(image: ImageProxy): Double {
            val y = image.planes[0]
            val buf = y.buffer
            buf.rewind()
            val rowStride = y.rowStride
            val pixelStride = y.pixelStride
            val width = image.width
            val height = image.height
            val x0 = width / 4
            val y0 = height / 4
            val x1 = (width * 3) / 4
            val y1 = (height * 3) / 4
            var sum = 0L
            var n = 0
            var row = y0
            while (row < y1) {
                var col = x0
                while (col < x1) {
                    val index = row * rowStride + col * pixelStride
                    if (index >= 0 && index < buf.capacity()) {
                        sum += buf.get(index).toInt() and 0xFF
                        n += 1
                    }
                    col += 4
                }
                row += 4
            }
            return if (n == 0) 0.0 else sum.toDouble() / n
        }
    }
}
