package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.Environment
import com.google.ai.edge.litert.LiteRtException
import com.google.ai.edge.litert.TensorBuffer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class LiteRtModelInfo(
    val fileName: String,
    val acceleratorLabel: String,
    val inputWidth: Int,
    val inputHeight: Int,
    val outputWidth: Int,
    val outputHeight: Int,
    val isUint8: Boolean,
)

/**
 * Hardware-accelerated LiteRT 2.3.0 CompiledModel runner for open-source .tflite
 * super-resolution weights (QuickSRNet, Real-ESRGAN, SPAN, ESRGAN-TF2).
 *
 * Strictly adheres to LiteRT mandates:
 * - Single-thread executor ownership for creation, warm-up, inference, and closing
 * - Reuses TensorBuffers across frames and closes them before closing CompiledModel
 * - Falls back automatically from GPU to CPU on LiteRtException
 */
class LiteRtSuperResEngine(private val context: Context) {

    private val executor = Executors.newSingleThreadExecutor()
    private val dispatcher = executor.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    private var activeHelper: SrModelHelper? = null
    private var activeInfo: LiteRtModelInfo? = null

    fun currentModelInfo(): LiteRtModelInfo? = activeInfo

    suspend fun loadExternalModel(uri: Uri, displayName: String): Result<LiteRtModelInfo> =
        withContext(dispatcher) {
            runCatching {
                val modelDir = File(context.noBackupFilesDir, "litert_models").apply { mkdirs() }
                val targetFile = File(modelDir, "custom_sr_v1.tflite")
                val tmpFile = File(modelDir, "custom_sr_v1.tflite.tmp")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tmpFile.outputStream().use { out -> input.copyTo(out) }
                } ?: error("Cannot read selected .tflite model file")
                check(tmpFile.renameTo(targetFile)) { "Failed to stage .tflite model" }

                activeHelper?.close()
                activeHelper = null
                activeInfo = null

                var selectedAccelerator = Accelerator.GPU
                val helper = try {
                    SrModelHelper(targetFile.absolutePath, Accelerator.GPU)
                } catch (_: LiteRtException) {
                    selectedAccelerator = Accelerator.CPU
                    SrModelHelper(targetFile.absolutePath, Accelerator.CPU)
                }

                activeHelper = helper
                val info = LiteRtModelInfo(
                    fileName = displayName,
                    acceleratorLabel = if (selectedAccelerator == Accelerator.GPU) "LiteRT GPU" else "LiteRT CPU",
                    inputWidth = helper.inWidth,
                    inputHeight = helper.inHeight,
                    outputWidth = helper.outWidth,
                    outputHeight = helper.outHeight,
                    isUint8 = helper.isUint8,
                )
                activeInfo = info
                info
            }
        }

    suspend fun upscaleBitmapIfLoaded(source: Bitmap): Bitmap? = withContext(dispatcher) {
        val helper = activeHelper ?: return@withContext null
        runCatching { helper.inferBitmap(source) }.getOrNull()
    }

    suspend fun clearModel() = withContext(dispatcher) {
        activeHelper?.close()
        activeHelper = null
        activeInfo = null
    }

    fun release() {
        val prev = activeHelper
        activeHelper = null
        activeInfo = null
        executor.execute {
            runCatching { prev?.close() }
            scope.cancel()
        }
        executor.shutdown()
    }

    private class SrModelHelper(
        modelPath: String,
        accelerator: Accelerator,
    ) : AutoCloseable {

        private val model = CompiledModel.create(
            modelPath,
            CompiledModel.Options(accelerator),
            sharedEnvironment,
        )
        private val inputs = mutableListOf<TensorBuffer>()
        private val outputs = mutableListOf<TensorBuffer>()

        val isUint8: Boolean
        val inWidth: Int
        val inHeight: Int
        val outWidth: Int
        val outHeight: Int

        private val inFloatScratch: FloatArray?
        private val inByteScratch: ByteArray?

        init {
            try {
                inputs += model.createInputBuffers()
                outputs += model.createOutputBuffers()
                check(inputs.isNotEmpty() && outputs.isNotEmpty()) {
                    "Invalid .tflite super-resolution model: missing input/output tensors"
                }

                val floatAttempt = runCatching { inputs[0].readFloat().size to outputs[0].readFloat().size }
                if (floatAttempt.isSuccess) {
                    isUint8 = false
                    val (inCount, outCount) = floatAttempt.getOrThrow()
                    val inSide = sqrt(inCount / 3.0).roundToInt().coerceAtLeast(16)
                    val outSide = sqrt(outCount / 3.0).roundToInt().coerceAtLeast(16)
                    check(inSide * inSide * 3 == inCount && outSide * outSide * 3 == outCount) {
                        "Unsupported tensor shape (expected square RGB [1,H,W,3])"
                    }
                    inWidth = inSide
                    inHeight = inSide
                    outWidth = outSide
                    outHeight = outSide
                    inFloatScratch = FloatArray(inCount)
                    inByteScratch = null
                    // Warm-up inference inside init per LiteRT mandate
                    inputs[0].writeFloat(inFloatScratch)
                    model.run(inputs, outputs)
                    outputs[0].readFloat()
                } else {
                    isUint8 = true
                    val inCount = inputs[0].readInt8().size
                    val outCount = outputs[0].readInt8().size
                    val inSide = sqrt(inCount / 3.0).roundToInt().coerceAtLeast(16)
                    val outSide = sqrt(outCount / 3.0).roundToInt().coerceAtLeast(16)
                    check(inSide * inSide * 3 == inCount && outSide * outSide * 3 == outCount) {
                        "Unsupported uint8 tensor shape (expected square RGB [1,H,W,3])"
                    }
                    inWidth = inSide
                    inHeight = inSide
                    outWidth = outSide
                    outHeight = outSide
                    inFloatScratch = null
                    inByteScratch = ByteArray(inCount)
                    inputs[0].writeInt8(inByteScratch)
                    model.run(inputs, outputs)
                    outputs[0].readInt8()
                }
            } catch (e: Exception) {
                close()
                throw e
            }
        }

        fun inferBitmap(source: Bitmap): Bitmap {
            val safe = if (source.config == Bitmap.Config.ARGB_8888) {
                source
            } else {
                source.copy(Bitmap.Config.ARGB_8888, false)
            }
            val scaledIn = Bitmap.createScaledBitmap(safe, inWidth, inHeight, true)
            val inPixels = IntArray(inWidth * inHeight)
            scaledIn.getPixels(inPixels, 0, inWidth, 0, 0, inWidth, inHeight)
            if (scaledIn !== safe) scaledIn.recycle()

            val outPixels = IntArray(outWidth * outHeight)
            if (!isUint8 && inFloatScratch != null) {
                for (i in inPixels.indices) {
                    val p = inPixels[i]
                    inFloatScratch[i * 3] = ((p shr 16) and 0xFF) / 255f
                    inFloatScratch[i * 3 + 1] = ((p shr 8) and 0xFF) / 255f
                    inFloatScratch[i * 3 + 2] = (p and 0xFF) / 255f
                }
                inputs[0].writeFloat(inFloatScratch)
                model.run(inputs, outputs)
                val outFloats = outputs[0].readFloat()
                val scale255 = if (outFloats.any { it > 2.0f }) 1f else 255f
                for (i in outPixels.indices) {
                    val r = (outFloats[i * 3] * scale255).roundToInt().coerceIn(0, 255)
                    val g = (outFloats[i * 3 + 1] * scale255).roundToInt().coerceIn(0, 255)
                    val b = (outFloats[i * 3 + 2] * scale255).roundToInt().coerceIn(0, 255)
                    outPixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            } else if (inByteScratch != null) {
                for (i in inPixels.indices) {
                    val p = inPixels[i]
                    inByteScratch[i * 3] = ((p shr 16) and 0xFF).toByte()
                    inByteScratch[i * 3 + 1] = ((p shr 8) and 0xFF).toByte()
                    inByteScratch[i * 3 + 2] = (p and 0xFF).toByte()
                }
                inputs[0].writeInt8(inByteScratch)
                model.run(inputs, outputs)
                val outBytes = outputs[0].readInt8()
                for (i in outPixels.indices) {
                    val r = outBytes[i * 3].toInt() and 0xFF
                    val g = outBytes[i * 3 + 1].toInt() and 0xFF
                    val b = outBytes[i * 3 + 2].toInt() and 0xFF
                    outPixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }

            val modelOut = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
            modelOut.setPixels(outPixels, 0, outWidth, 0, 0, outWidth, outHeight)
            val targetAspectH = ((outWidth * source.height.toFloat()) / source.width.toFloat().coerceAtLeast(1f))
                .roundToInt().coerceAtLeast(outHeight / 2)
            val aspectCorrect = Bitmap.createScaledBitmap(modelOut, outWidth, targetAspectH, true)
            if (aspectCorrect !== modelOut) modelOut.recycle()
            return aspectCorrect
        }

        override fun close() {
            (inputs + outputs).forEach { runCatching { it.close() } }
            runCatching { model.close() }
        }
    }

    companion object {
        private val sharedEnvironment by lazy { Environment.create() }
    }
}
