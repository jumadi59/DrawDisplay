package com.lib.drawdisplay.virtual

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.lib.drawdisplay.core.BaseKeyboardHelper
import com.lib.drawdisplay.core.KeyAction
import com.lib.drawdisplay.core.KeyCode
import com.lib.drawdisplay.core.KeyboardListener
import kotlin.math.min

class VirtualKeyboardView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs), BaseKeyboardHelper {

    // --- public options ---
    var keyRepeatEnabled: Boolean = true
    var keyRepeatInitialDelayMs: Long = 300
    var keyRepeatIntervalMs: Long = 80
    var cols = 5

    // gaya
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(18, 0, 0, 0) }
    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val keyStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2f; color = Color.rgb(180,180,180)
    }
    private val keyPressedFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(230, 245, 235)
    }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK; textSize = 18f; textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    // layout tombol (7 tombol)
    private data class KeyDef(val code: KeyCode, val label: String, var rect: RectF = RectF())

    private val keys: MutableList<KeyDef> = mutableListOf(
        KeyDef(KeyCode.BUTTON_UP,       "↑"),
        KeyDef(KeyCode.BUTTON_DOWN,     "↓"),
        KeyDef(KeyCode.BUTTON_LEFT,     "←"),
        KeyDef(KeyCode.BUTTON_RIGHT,    "→"),
        KeyDef(KeyCode.BUTTON_ESC,    "ESC"),

        KeyDef(KeyCode.BUTTON_1,       "1"),
        KeyDef(KeyCode.BUTTON_2,       "2"),
        KeyDef(KeyCode.BUTTON_3,       "3"),
        KeyDef(KeyCode.BUTTON_4,       "4"),
        KeyDef(KeyCode.BUTTON_DELETE,       "DEL"),

        KeyDef(KeyCode.BUTTON_5,       "5"),
        KeyDef(KeyCode.BUTTON_6,       "6"),
        KeyDef(KeyCode.BUTTON_7,       "7"),
        KeyDef(KeyCode.BUTTON_8,       "8"),
        KeyDef(KeyCode.BUTTON_SPACE,       "SPC"),

        KeyDef(KeyCode.BUTTON_9,       "9"),
        KeyDef(KeyCode.BUTTON_0,       "0"),
        KeyDef(KeyCode.BUTTON_MODE_TOGGLE, "*"),
        KeyDef(KeyCode.BUTTON_USER_DEFINED, "#"),
        KeyDef(KeyCode.BUTTON_PLUS,       "+"),


        KeyDef(KeyCode.BUTTON_ENTER,    "⏎"),
        KeyDef(KeyCode.BUTTON_PAGEUP,   "Pg↑"),
        KeyDef(KeyCode.BUTTON_PAGEDOWN, "Pg↓"),
        KeyDef(KeyCode.BUTTON_BACKSPACE,"⌫"),
        KeyDef(KeyCode.BUTTON_MINUS,     "-"),
    )

    private var pressedIndex: Int = -1

    private val handler = Handler(Looper.getMainLooper())
    private val repeatRunnable = object : Runnable {
        override fun run() {
            if (pressedIndex in keys.indices) {
                listener?.onKey(keys[pressedIndex].code, KeyAction.ACTION_UP)
                handler.postDelayed(this, keyRepeatIntervalMs)
            }
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        handler.removeCallbacksAndMessages(null)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutKeys(w, h)
        // skala font biar proporsional
        val s = min(w, h)
        label.textSize = (s * 0.13f).coerceAtLeast(14f)
    }

    private fun layoutKeys(w: Int, h: Int) {
        // Grid 2 baris:
        // R1: ↑  ↓  ←  →
        // R2: ⏎ Pg↑ Pg↓ ⌫
        val cols = this.cols
        val rows = keys.size / cols
        val pad = 8f
        val cellW = (w - pad * (cols + 1)) / cols
        val cellH = (h - pad * (rows + 1)) / rows
        var idx = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (idx >= keys.size) break
                val left = pad + c * (cellW + pad)
                val top  = pad + r * (cellH + pad)
                keys[idx].rect.set(left, top, left + cellW, top + cellH)
                idx++
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        keys.forEachIndexed { i, k ->
            val r = k.rect
            val rx = 12f
            val ry = 12f

            // fill
            canvas.drawRoundRect(r, rx, ry, if (i == pressedIndex) keyPressedFill else keyPaint)
            // stroke
            canvas.drawRoundRect(r, rx, ry, keyStroke)

            // label center
            val y = r.centerY() - (label.fontMetrics.ascent + label.fontMetrics.descent)/2
            canvas.drawText(k.label, r.centerX(), y, label)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                val idx = hitTest(event.x, event.y)
                if (idx != pressedIndex) {
                    // ganti tombol
                    stopRepeat()
                    pressedIndex = idx
                    invalidate()
                    if (idx != -1) {
                        // kirim sekali
                        listener?.onKey(keys[idx].code, KeyAction.ACTION_DOWN)
                        // start repeat
                        if (keyRepeatEnabled) {
                            handler.postDelayed({
                                if (pressedIndex == idx) {
                                    handler.post(repeatRunnable)
                                }
                            }, keyRepeatInitialDelayMs)
                        }
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL -> {
                stopRepeat()
                pressedIndex = -1
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun stopRepeat() {
        handler.removeCallbacks(repeatRunnable)
    }

    private fun hitTest(x: Float, y: Float): Int {
        for (i in keys.indices) if (keys[i].rect.contains(x, y)) return i
        return -1
    }

    override var listener: KeyboardListener? = null

    override fun open(): Boolean = true

    override fun close() {

    }
}