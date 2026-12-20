package com.sitepix.hse

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import org.tensorflow.lite.Interpreter

object OnDeviceAiEnhancer {
    private const val MODEL_URL = "https://huggingface.co/qualcomm/QuickSRNetSmall/resolve/977fb3092a065d512cd587c210cc1341b28b7161/QuickSRNetSmall.tflite"
    private const val MODEL_SHA256 = "d8554dfc74649813be773c17b3da6cbf43c62953bda0dc30571252d1f7623696"
    private const val TILE_SIZE = 128
    private const val MAX_INPUT_EDGE = 1024

    fun enhance(context: Context, source: File, output: File): Boolean {
        val model = obtainModel(context) ?: return false
        val options = Interpreter.Options().apply { setNumThreads(2) }
        val interpreter = try { Interpreter(model, options) } catch (_: Exception) { return false }
        var inputBitmap: Bitmap? = null
        var result: Bitmap? = null
        return try {
            interpreter.allocateTensors()
            val inputTensor = interpreter.getInputTensor(0)
            val outputTensor = interpreter.getOutputTensor(0)
            val inShape = inputTensor.shape()
            val outShape = outputTensor.shape()
            require(inShape.size == 4 && outShape.size == 4)
            val tileH = inShape[1]
            val tileW = inShape[2]
            val channels = inShape[3]
            require(tileH > 0 && tileW > 0 && channels == 3)
            val outH = outShape[1]
            val outW = outShape[2]
            require(outH > 0 && outW > 0 && outShape[3] == 3)
            val scaleX = outW / tileW
            val scaleY = outH / tileH
            require(scaleX > 0 && scaleY > 0)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(source.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
            val ratio = minOf(1f, MAX_INPUT_EDGE.toFloat() / maxOf(bounds.outWidth, bounds.outHeight))
            var targetW = (bounds.outWidth * ratio).toInt().coerceAtLeast(tileW)
            var targetH = (bounds.outHeight * ratio).toInt().coerceAtLeast(tileH)
            targetW = ((targetW + tileW - 1) / tileW) * tileW
            targetH = ((targetH + tileH - 1) / tileH) * tileH
            var sample = 1
            while (bounds.outWidth / sample > MAX_INPUT_EDGE * 2 || bounds.outHeight / sample > MAX_INPUT_EDGE * 2) sample *= 2
            val decoded = BitmapFactory.decodeFile(
                source.absolutePath,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
            ) ?: return false
            inputBitmap = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            if (decoded !== inputBitmap) decoded.recycle()
            result = Bitmap.createBitmap(targetW * scaleX, targetH * scaleY, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(tileW * tileH)
            val outPixels = IntArray(outW * outH)
            val inputType = inputTensor.dataType()
            val outputType = outputTensor.dataType()
            val inBytes = if (inputType == org.tensorflow.lite.DataType.FLOAT32) 4 else 1
            val outBytes = if (outputType == org.tensorflow.lite.DataType.FLOAT32) 4 else 1
            require(inputType == org.tensorflow.lite.DataType.FLOAT32 || inputType == org.tensorflow.lite.DataType.UINT8)
            require(outputType == org.tensorflow.lite.DataType.FLOAT32 || outputType == org.tensorflow.lite.DataType.UINT8)
            val inBuffer = ByteBuffer.allocateDirect(tileW * tileH * 3 * inBytes).order(ByteOrder.nativeOrder())
            val outBuffer = ByteBuffer.allocateDirect(outW * outH * 3 * outBytes).order(ByteOrder.nativeOrder())
            val inQ = inputTensor.quantizationParams()
            val outQ = outputTensor.quantizationParams()
            val inputScale = if (inputType == org.tensorflow.lite.DataType.UINT8 && inQ.scale > 0f) inQ.scale else 1f / 255f
            val inputZero = inQ.zeroPoint
            val outputScale = if (outQ.scale > 0f) outQ.scale else 1f / 255f
            val outputZero = outQ.zeroPoint
            for (top in 0 until targetH step tileH) {
                for (left in 0 until targetW step tileW) {
                    inputBitmap!!.getPixels(pixels, 0, tileW, left, top, tileW, tileH)
                    inBuffer.rewind()
                    for (color in pixels) {
                        val values = intArrayOf((color shr 16) and 255, (color shr 8) and 255, color and 255)
                        for (v in values) {
                            if (inputType == org.tensorflow.lite.DataType.FLOAT32) inBuffer.putFloat(v / 255f)
                            else inBuffer.put(((((v / 255f) / inputScale) + inputZero).toInt().coerceIn(0, 255)).toByte())
                        }
                    }
                    outBuffer.rewind()
                    interpreter.run(inBuffer, outBuffer)
                    outBuffer.rewind()
                    for (i in outPixels.indices) {
                        val r: Int
                        val g: Int
                        val b: Int
                        if (outputType == org.tensorflow.lite.DataType.FLOAT32) {
                            r = (outBuffer.float * 255f).toInt().coerceIn(0, 255)
                            g = (outBuffer.float * 255f).toInt().coerceIn(0, 255)
                            b = (outBuffer.float * 255f).toInt().coerceIn(0, 255)
                        } else {
                            r = (((outBuffer.get().toInt() and 255) - outputZero) * outputScale * 255f).toInt().coerceIn(0, 255)
                            g = (((outBuffer.get().toInt() and 255) - outputZero) * outputScale * 255f).toInt().coerceIn(0, 255)
                            b = (((outBuffer.get().toInt() and 255) - outputZero) * outputScale * 255f).toInt().coerceIn(0, 255)
                        }
                        outPixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    result!!.setPixels(outPixels, 0, outW, left * scaleX, top * scaleY, outW, outH)
                }
            }
            output.parentFile?.mkdirs()
            output.outputStream().use { result!!.compress(Bitmap.CompressFormat.JPEG, 94, it) }
            true
        } catch (_: Throwable) {
            output.delete()
            false
        } finally {
            inputBitmap?.recycle()
            result?.recycle()
            interpreter.close()
        }
    }

    private fun obtainModel(context: Context): File? {
        val file = File(context.filesDir, "quicksrnet-small.tflite")
        if (file.exists() && sha256(file) == MODEL_SHA256) return file
        file.delete()
        val temp = File(context.cacheDir, "quicksrnet-small.download")
        return try {
            val connection = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 30000
                instanceFollowRedirects = true
            }
            connection.connect()
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            connection.inputStream.use { input -> temp.outputStream().use { input.copyTo(it) } }
            connection.disconnect()
            if (sha256(temp) != MODEL_SHA256) {
                temp.delete()
                return null
            }
            if (!temp.renameTo(file)) {
                temp.copyTo(file, overwrite = true)
                temp.delete()
            }
            file
        } catch (_: Exception) {
            temp.delete()
            null
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count <= 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
