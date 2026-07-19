package com.lib.drawdisplay.screen.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.lib.drawdisplay.core.KeyCode
import com.lib.drawdisplay.screen.Paints
import com.lib.drawdisplay.screen.Screen
import com.lib.drawdisplay.screen.ScreenResult
import com.lib.drawdisplay.screen.UiEngine
import com.lib.drawdisplay.screen.drawTextLeft
import com.lib.drawdisplay.screen.rect

// =========================
// 7) Screen contoh lain (detail)
// =========================
class DetailScreen(
    private val text: String,
    private val paints: Paints = Paints(),
    override var uiEngine: UiEngine? = null
) : Screen {
    override val title: String = "Detail"
    override val backgroundColor: Int = Color.BLACK

    override fun onKey(key: KeyCode): ScreenResult = when (key) {
        KeyCode.BUTTON_ESC -> ScreenResult.Exit
        else -> ScreenResult.Stay(false)
    }

    override fun render(canvas: Canvas) {
        canvas.drawColor(backgroundColor)
        val w = canvas.width
        val headerH = (28 * 1.2f).toInt()
        canvas.rect(0f, 0f, w.toFloat(), headerH.toFloat(), paints.fillAccent)
        canvas.drawTextLeft(paints.title, 12f, (headerH * 0.55f) - 10, title)

        val lines = wrapText(text, paints.text, canvas.width - 24)
        var y = headerH + 16f
        lines.forEach {
            canvas.drawTextLeft(paints.text, 12f, y, it)
            y += paints.text.textSize * 1.3f
        }
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Int): List<String> {
        val result = mutableListOf<String>()
        val words = text.split(' ')
        val sb = StringBuilder()
        for (w in words) {
            val attempt = if (sb.isEmpty()) w else "$sb $w"
            if (paint.measureText(attempt) <= maxWidth) {
                if (sb.isEmpty()) sb.append(w) else sb.append(" ").append(w)
            } else {
                result.add(sb.toString())
                sb.clear()
                sb.append(w)
            }
        }
        if (sb.isNotEmpty()) result.add(sb.toString())
        return result
    }
}