package com.lib.drawdisplay.screen

import android.graphics.Canvas
import com.lib.drawdisplay.core.KeyCode

// =========================
// 3) Kontrak Screen
// =========================
interface Screen {

    open var uiEngine: UiEngine?

    open fun pause() {}

    open fun resume() {}

    /** dipanggil jika ada input keyboard */
    fun onKey(key: KeyCode): ScreenResult

    fun update(dtSec: Float) {}

    /** render layar ke Canvas */
    fun render(canvas: Canvas)

    /** opsional: judul untuk debug/log */
    val title: String get() = this::class.simpleName ?: "Screen"
    val backgroundColor: Int get() = 0xFFF

    open fun notifyChanged() {
        uiEngine?.notifyChanged()
    }
}