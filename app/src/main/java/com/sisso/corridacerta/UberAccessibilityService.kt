package com.sisso.corridacerta

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class UberAccessibilityService : AccessibilityService() {

    private var lastRunAt = 0L
    private val minIntervalMs = 600L
    private lateinit var overlay: OverlayManager

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlay = OverlayManager(applicationContext)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.packageName != "com.ubercab.driver") {
            if (::overlay.isInitialized) overlay.remove()
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastRunAt < minIntervalMs) return
        lastRunAt = now

        val texts = mutableListOf<String>()
        val structDump = StringBuilder()

        // Lê TODAS as janelas da Uber (incluindo pop-ups de oferta por cima do mapa)
        val allWindows = windows
        if (!allWindows.isNullOrEmpty()) {
            for (window in allWindows) {
                val root = window.root ?: continue
                if (root.packageName == "com.ubercab.driver") {
                    collect(root, 0, texts, structDump)
                }
                root.recycle()
            }
        } else {
            val root = rootInActiveWindow ?: return
            collect(root, 0, texts, structDump)
            root.recycle()
        }

        val fullText = texts.joinToString("\n")
        val hasOfferKeyword = fullText.contains("Aceitar", ignoreCase = true) ||
                              fullText.contains("Tenho interesse", ignoreCase = true) ||
                              (fullText.contains("R$") && !fullText.contains("Você está offline", ignoreCase = true))

        saveDump(structDump.toString(), isOffer = hasOfferKeyword)

        val offer = OfferParser.parse(fullText)
        if (offer == null) {
            overlay.remove()
            return
        }

        val criteria = CriteriaStore.load(applicationContext)
        val eval = DecisionEngine.evaluate(offer, criteria)
        overlay.show(offer, eval)
    }

    private fun collect(node: AccessibilityNodeInfo, depth: Int, texts: MutableList<String>, structDump: StringBuilder) {
        val indent = "  ".repeat(depth)
        val text = node.text?.toString()?.replace("\n", " ")
        val desc = node.contentDescription?.toString()
        val resId = node.viewIdResourceName
        val cls = node.className

        if (!text.isNullOrBlank()) texts.add(text)
        else if (!desc.isNullOrBlank()) texts.add(desc)

        if (!text.isNullOrBlank() || !desc.isNullOrBlank()) {
            structDump.append("$indent[$cls] id=$resId text=\"$text\" desc=\"$desc\"\n")
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collect(child, depth + 1, texts, structDump)
            child.recycle()
        }
    }

    private fun saveDump(content: String, isOffer: Boolean) {
        try {
            val dir = File(filesDir, "dumps").apply { mkdirs() }
            // Mantém os últimos 15 dumps para não lotar a memória
            dir.listFiles()?.sortedBy { it.lastModified() }?.dropLast(15)?.forEach { it.delete() }

            val prefix = if (isOffer) "OFERTA_dump_" else "dump_"
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            File(dir, "$prefix$stamp.txt").writeText(content)
        } catch (e: Exception) {
            Log.e("CorridaCerta", "Erro ao salvar dump", e)
        }
    }

    override fun onInterrupt() {
        if (::overlay.isInitialized) overlay.remove()
    }
}
