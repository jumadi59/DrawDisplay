package com.lib.drawdisplay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.core.graphics.createBitmap
import com.lib.drawdisplay.core.DrawDisplayManager
import com.lib.drawdisplay.core.BaseDisplayHelper
import androidx.core.graphics.scale
import androidx.core.graphics.get

import android.graphics.*
import androidx.core.graphics.withSave
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

open class DrawPixel(
    private var bitmap: Bitmap,
    private val displayPixel: IntArray = intArrayOf(32, 32),
    override val displaySize: IntArray =
        DrawDisplayManager.displayHelper?.displaySize ?: intArrayOf(0, 0)
) : DrawDisplay() {

    @Volatile var drawGridLines: Boolean = true

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = false  // pixel-art: jangan blur
        isDither = false
        style = Paint.Style.FILL
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(60, 0, 0, 0)
        strokeWidth = 1f
        style = Paint.Style.STROKE
    }

    init {
        width = displayPixel[0]
        height = displayPixel[1]
    }

    // cache matrix warna agar cepat saat render
    @Volatile private var colorMatrix: Array<IntArray> =
        bitmapToPixelMatrix(bitmap, displayPixel[0], displayPixel[1])

    fun setBitmap(newBitmap: Bitmap) {
        bitmap = newBitmap
        colorMatrix = bitmapToPixelMatrix(bitmap, displayPixel[0], displayPixel[1])
        width = displayPixel[0]
        height = displayPixel[1]
    }

    /** Gambar isi: grid warna di ruang konten (0..gw, 0..gh) */
    override fun draw(canvas: Canvas) {
        val gw = displayPixel[0]
        val gh = displayPixel[1]
        val data = colorMatrix

        // gambar sel: setiap kotak 1×1 (kanvas sudah di-scale oleh applyBaseTransform)
        for (y in 0 until gh) {
            val row = data[y]
            var x = 0
            while (x < gw) {
                paint.color = row[x]
                val left = x.toFloat()
                val top = y.toFloat()
                val right = left + 1f
                val bottom = top + 1f
                canvas.drawRect(left, top, right, bottom, paint)
                x++
            }
        }

        // (opsional) garis grid tipis
        if (drawGridLines) {
            // gambar garis vertikal
            for (x in 0..gw) {
                val px = x.toFloat()
                canvas.drawLine(px, 0f, px, gh.toFloat(), gridPaint)
            }
            // gambar garis horizontal
            for (y in 0..gh) {
                val py = y.toFloat()
                canvas.drawLine(0f, py, gw.toFloat(), py, gridPaint)
            }
        }
    }

    /** Ubah bitmap ke matriks warna sesuai ukuran grid target */
    private fun bitmapToPixelMatrix(bitmap: Bitmap, targetWidth: Int, targetHeight: Int): Array<IntArray> {
        val scaled = bitmap.scale(targetWidth, targetHeight, false)
        val result = Array(targetHeight) { IntArray(targetWidth) }
        val tmp = IntArray(targetWidth)
        for (y in 0 until targetHeight) {
            scaled.getPixels(tmp, 0, targetWidth, 0, y, targetWidth, 1)
            // copy row
            for (x in 0 until targetWidth) result[y][x] = tmp[x]
        }
        return result
    }

    /** Static: render sekali tanpa loop/thread */
    override fun draw(displayHelper: BaseDisplayHelper) {
        val out = createBitmap(displaySize[0], displaySize[1])
        val c = Canvas(out)
        c.drawColor(backgroundColor)
        render(c)
        displayHelper.show(out)
    }
}