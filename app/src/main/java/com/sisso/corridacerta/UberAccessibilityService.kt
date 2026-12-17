package com.sisso.corridacerta

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class UberAccessibilityService : AccessibilityService() {

    private var lastRunAt = 0L
    private val minIntervalMs = 1500L // ~4-5 tentativas de OCR dentro da janela de poucos segundos da oferta
    private lateinit var overlay: OverlayManager
    private lateinit var ocrReader: ScreenOcrReader

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlay = OverlayManager(applicationContext)
        ocrReader = ScreenOcrReader(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString()
        if (pkg != "com.ubercab.driver") {
            if (::overlay.isInitialized) overlay.remove()
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastRunAt < minIntervalMs) return
        lastRunAt = now

        ocrReader.capture { text ->
            if (text.isNullOrBlank()) return@capture

            saveOcrDump(text)

            val offer = OfferParser.parse(text)
            if (offer == null) {
                overlay.remove()
                return@capture
            }

            val criteria = CriteriaStore.load(applicationContext)
            val eval = DecisionEngine.evaluate(offer, criteria)
            overlay.show(offer, eval)
        }
    }

    private fun saveOcrDump(text: String) {
        try {
            val dir = File(filesDir, "dumps").apply { mkdirs() }
            dir.listFiles()?.sortedBy { it.lastModified() }?.dropLast(15)?.forEach { it.delete() }

            val isOffer = text.contains("Aceitar", ignoreCase = true) ||
                          text.contains("Tenho interesse", ignoreCase = true)
            val prefix = if (isOffer) "OFERTA_ocr_" else "ocr_"
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            File(dir, "$prefix$stamp.txt").writeText(text)
        } catch (e: Exception) {
            Log.e("CorridaCerta", "Erro ao salvar dump OCR", e)
        }
    }

    override fun onInterrupt() {
        if (::overlay.isInitialized) overlay.remove()
    }
}
