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
 * próprio aparelho (ML Kit). O reconhecedor só é criado na primeira
 * vez que for realmente usado (lazy), não na hora em que o serviço liga —
 * assim, se o ML Kit tiver algum problema de inicialização, ele falha
 * só naquela tentativa específica, sem derrubar o app inteiro.
 */
class ScreenOcrReader(private val service: AccessibilityService) {

    private val executor: Executor = Executors.newSingleThreadExecutor()
    private val recognizer: TextRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    fun capture(onResult: (String?) -> Unit) {
        try {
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
        } catch (e: Exception) {
            Log.e("CorridaCerta", "Erro ao chamar takeScreenshot", e)
            onResult(null)
        }
    }

    private fun runOcr(bitmap: Bitmap, onResult: (String?) -> Unit) {
        try {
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
        } catch (e: Exception) {
            Log.e("CorridaCerta", "Erro ao iniciar o OCR", e)
            bitmap.recycle()
            onResult(null)
        }
    }
}
