package com.lib.drawdisplay.screen.ui

import android.graphics.Canvas
import android.graphics.Color
import com.lib.drawdisplay.core.KeyCode
import com.lib.drawdisplay.screen.Paints
import com.lib.drawdisplay.screen.Screen
import com.lib.drawdisplay.screen.ScreenResult
import com.lib.drawdisplay.screen.UiEngine
import com.lib.drawdisplay.screen.drawTextLeft
import com.lib.drawdisplay.screen.hline
import com.lib.drawdisplay.screen.rect

// =========================
// 6) ListScreen: contoh UI menu
// =========================
class ListScreen(
    override val title: String,
    private val items: List<String>,
    private val onEnter: (index: Int) -> ScreenResult,
    private val paints: Paints = Paints(),
    private val padding: Int = 12,
    private val itemHeight: Int = 28, override var uiEngine: UiEngine? = null,
) : Screen {

    private var selected = 0
    private var scrollOffset = 0 // item index paling atas yang terlihat
    override val backgroundColor: Int = Color.BLACK

    override fun onKey(key: KeyCode): ScreenResult {
        return when (key) {
            KeyCode.BUTTON_PAGEUP -> {
                if (items.isEmpty()) {
                    ScreenResult.Stay(false)
                } else {
                    selected = (selected - 1 + items.size) % items.size
                    ScreenResult.Stay(true)
                }
            }
            KeyCode.BUTTON_PAGEDOWN -> {
                if (items.isEmpty()) {
                    ScreenResult.Stay(false)
                } else {
                    selected = (selected + 1) % items.size
                    ScreenResult.Stay(true)
                }
            }
            KeyCode.BUTTON_ENTER -> onEnter(selected)
            KeyCode.BUTTON_ESC -> ScreenResult.Exit
            else -> ScreenResult.Stay(false)
        }
    }

    override fun render(canvas: Canvas) {
        val w = canvas.width
        val h = canvas.height

        // header
        val headerH = (itemHeight * 1.2f).toInt()
        canvas.rect(0f, 0f, w.toFloat(), headerH.toFloat(), paints.fillAccent)
        canvas.drawTextLeft(paints.title, padding.toFloat(), (headerH * 0.55f) - 10, title)

        // hitung visibilitas
        val areaTop = headerH + padding
        val areaHeight = h - areaTop - padding
        val visibleCount = (areaHeight / itemHeight).coerceAtLeast(1)

        // jaga scroll agar selected selalu terlihat
        if (selected < scrollOffset) scrollOffset = selected
        if (selected >= scrollOffset + visibleCount) scrollOffset = selected - visibleCount + 1

        // render item
        for (i in 0 until visibleCount) {
            val itemIndex = i + scrollOffset
            if (itemIndex !in items.indices) break
            val y = areaTop + i * itemHeight
            if (itemIndex == selected) {
                // highlight bar
                canvas.rect(
                    padding.toFloat(),
                    y.toFloat() + 10,
                    (w - padding * 2).toFloat(),
                    itemHeight.toFloat() - 3,
                    paints.stroke
                )
                canvas.drawTextLeft(paints.accent, (padding * 2).toFloat(), (y + itemHeight * 0.55f), "▶ ${items[itemIndex]}")
            } else {
                canvas.drawTextLeft(paints.text, (padding * 2).toFloat(), (y + itemHeight * 0.55f), items[itemIndex])
            }
        }

        // footer garis
        canvas.hline((h - 1).toFloat(), paints.dim)
    }
}