package com.sisso.corridacerta

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.util.Log
import android.view.Display
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * Tira um print da tela (via função nativa do próprio Serviço de
 * Acessibilidade, Android 11+) e converte em texto usando OCR no
 * próprio aparelho (ML Kit). Recorta só a metade de baixo da tela
 * antes do OCR, pra ganhar velocidade e evitar ruído do mapa.
 */
class ScreenOcrReader(private val service: AccessibilityService) {

    private val executor: Executor = Executors.newSingleThreadExecutor()
    private val recognizer: TextRecognizer =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    fun capture(onResult: (String?) -> Unit) {
        service.takeScreenshot(
            Display.DEFAULT_DISPLAY,
            executor,
            object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                    try {
                        val hwBitmap = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                        result.hardwareBuffer.close()
                        if (hwBitmap == null) {
                            onResult(null)
                            return
                        }
                        val fullBitmap = hwBitmap.copy(Bitmap.Config.ARGB_8888, false)
                        hwBitmap.recycle()

                        val cropTop = (fullBitmap.height * 0.45).toInt()
                        val cropped = Bitmap.createBitmap(
                            fullBitmap, 0, cropTop, fullBitmap.width, fullBitmap.height - cropTop
                        )
                        fullBitmap.recycle()

                        runOcr(cropped, onResult)
                    } catch (e: Exception) {
                        Log.e("CorridaCerta", "Erro no screenshot", e)
                        onResult(null)
                    }
                }

                override fun onFailure(errorCode: Int) {
                    Log.w("CorridaCerta", "takeScreenshot falhou: codigo $errorCode")
                    onResult(null)
                }
            }
        )
    }

    private fun runOcr(bitmap: Bitmap, onResult: (String?) -> Unit) {
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                bitmap.recycle()
                onResult(visionText.text)
            }
            .addOnFailureListener { e ->
                Log.e("CorridaCerta", "Erro no OCR", e)
                bitmap.recycle()
                onResult(null)
            }
    }
}
