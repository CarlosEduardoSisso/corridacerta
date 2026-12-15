package com.sisso.corridacerta

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

class OverlayManager(private val context: Context) {

    private var windowManager: WindowManager? = null
    private var overlayView: TextView? = null

    fun show(offer: RideOffer, eval: Evaluation) {
        if (!Settings.canDrawOverlays(context)) return

        if (windowManager == null) {
            windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        }

        if (overlayView == null) {
            val view = TextView(context).apply {
                textSize = 14f
                setTextColor(Color.WHITE)
                setPadding(32, 20, 32, 20)
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = 80
            }
            try {
                windowManager?.addView(view, params)
            } catch (_: Exception) {
                return
            }
            overlayView = view
        }

        overlayView?.text = buildText(offer, eval)
        overlayView?.setBackgroundColor(colorFor(eval.verdict))
    }

    fun remove() {
        overlayView?.let {
            try { windowManager?.removeView(it) } catch (_: Exception) {}
        }
        overlayView = null
    }

    private fun colorFor(v: Verdict) = when (v) {
        Verdict.VERDE -> Color.parseColor("#DD2E7D32")
        Verdict.AMARELO -> Color.parseColor("#DDF9A825")
        Verdict.VERMELHO -> Color.parseColor("#DDC62828")
    }

    private fun buildText(o: RideOffer, e: Evaluation): String {
        val tag = if (o.isPreview) "RADAR" else "OFERTA"
        return "%s • líquido R$%.2f • R$%.2f/h • R$%.2f/km".format(tag, e.netProfit, e.netPerHour, e.netPerKm)
    }
}
