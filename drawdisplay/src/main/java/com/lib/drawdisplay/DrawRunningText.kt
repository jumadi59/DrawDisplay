package com.lib.drawdisplay

import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.TypedValue
import com.lib.drawdisplay.core.DrawDisplayManager
import android.graphics.*

class DrawRunningText(
    text: String,
    private val textColor: Int = Color.BLACK,
    private val textSizeSp: Float = 20f,
    /** Kecepatan piksel per frame (≈ per 16 ms pada 60 FPS) */
    @Volatile var speedPxPerFrame: Float = 5f,
    override val displaySize: IntArray =
        DrawDisplayManager.displayHelper?.displaySize ?: intArrayOf(0, 0)
) : DrawDisplay() {

    enum class Direction { LEFT, RIGHT }
    enum class VAlign { TOP, CENTER, BOTTOM, BASELINE }

    /** Arah scroll */
    @Volatile var direction: Direction = Direction.LEFT

    /** Area marquee di layar; default: seluruh layar */
    @Volatile var area: RectF = RectF(
        0f, 0f,
        displaySize[0].toFloat(),
        displaySize[1].toFloat()
    )

    /** Jarak antar pengulangan teks */
    @Volatile var gapPx: Float = 32f

    /** Perataan vertikal */
    @Volatile var vAlign: VAlign = VAlign.CENTER

    /** Warna outline opsional biar lebih terbaca */
    @Volatile var outlineColor: Int? = null
    @Volatile var outlineWidthPx: Float = 0f

    @Volatile private var _text: String = text
    private var textWidth: Float = 0f
    private var textX: Float = 0f
    private var baselineYInArea: Float = 0f

    private val metrics = DrawDisplayManager.displayHelper?.metrics
        ?: Resources.getSystem().displayMetrics

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        this.textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, textSizeSp, metrics
        )
        style = Paint.Style.FILL
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeMiter = 10f
        isDither = true
        isFilterBitmap = true
    }

    init {
        sleepThread = 16L
        width = displaySize[0]
        height = displaySize[1]
    } // ~60 FPS

    fun setText(newText: String) {
        if (newText == _text) return
        _text = newText
        textWidth = 0f // force re-measure
    }

    fun setTextSizeSp(sp: Float) {
        fillPaint.textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, sp, metrics
        )
        textWidth = 0f
    }

    /** Base transform: batasi & pindah ke area marquee + hitung baseline vertikal */
    override fun applyBaseTransform(canvas: Canvas, vw: Float, vh: Float) {
        // Jika area belum di-set benar, fallback full viewport
        if (area.width() <= 0f || area.height() <= 0f) {
            area = RectF(0f, 0f, vw, vh)
        }
        // Clip ke area, lalu translate origin ke kiri-atas area
        canvas.clipRect(area)
        canvas.translate(area.left, area.top)

        // Hitung baseline Y dalam area sesuai vAlign (sekali saja saat pertama draw / saat ukuran berubah)
        val fm = fillPaint.fontMetrics
        val contentH = area.height()
        baselineYInArea = when (vAlign) {
            VAlign.TOP      -> -fm.top                  // top padding ke baseline
            VAlign.CENTER   -> (contentH - (fm.bottom - fm.top)) / 2f - fm.top
            VAlign.BOTTOM   -> contentH - fm.bottom
            VAlign.BASELINE -> (contentH / 2f)          // jika mau atur baseline manual di luar
        }
    }

    override fun draw(canvas: Canvas) {
        // Ukur teks & inisialisasi posisi awal
        if (textWidth == 0f) {
            textWidth = fillPaint.measureText(_text).coerceAtLeast(1f)
            textX = when (direction) {
                Direction.LEFT  -> area.width()          // mulai dari luar kanan
                Direction.RIGHT -> -textWidth            // mulai dari luar kiri
            }
        }

        // Outline (opsional)
        outlineColor?.let { c ->
            strokePaint.color = c
            strokePaint.strokeWidth = outlineWidthPx.coerceAtLeast(0f)
            if (strokePaint.strokeWidth > 0f)
                canvas.drawText(_text, textX, baselineYInArea, strokePaint)
        }

        // Isi
        canvas.drawText(_text, textX, baselineYInArea, fillPaint)

        // Gambar duplikat untuk seamless loop
        val totalSpan = textWidth + gapPx
        when (direction) {
            Direction.LEFT -> {
                // salinan di kanan
                var x2 = textX + totalSpan
                while (x2 < area.width()) {
                    outlineColor?.let { if (strokePaint.strokeWidth > 0f)
                        canvas.drawText(_text, x2, baselineYInArea, strokePaint) }
                    canvas.drawText(_text, x2, baselineYInArea, fillPaint)
                    x2 += totalSpan
                }
                // update posisi utama
                textX -= speedPxPerFrame
                if (textX + textWidth < 0f) textX += totalSpan
            }
            Direction.RIGHT -> {
                // salinan di kiri
                var x2 = textX - totalSpan
                while (x2 + textWidth > 0f) {
                    outlineColor?.let { if (strokePaint.strokeWidth > 0f)
                        canvas.drawText(_text, x2, baselineYInArea, strokePaint) }
                    canvas.drawText(_text, x2, baselineYInArea, fillPaint)
                    x2 -= totalSpan
                }
                // update posisi utama
                textX += speedPxPerFrame
                if (textX > area.width()) textX -= totalSpan
            }
        }
    }
}