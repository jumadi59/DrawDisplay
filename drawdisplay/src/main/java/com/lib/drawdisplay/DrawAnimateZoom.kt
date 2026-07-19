package com.lib.drawdisplay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import androidx.core.graphics.withSave
import com.lib.drawdisplay.core.DrawDisplayManager
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class DrawAnimateZoom(
    private var bitmap: Bitmap,
    private val durationMs: Long = 2000L,
    override val displaySize: IntArray =
        DrawDisplayManager.displayHelper?.displaySize ?: intArrayOf(0, 0)
) : DrawDisplay() {

    /** skala animasi dari -> ke (di ruang konten, sebelum user transform) */
    @Volatile var fromScale: Float = 0.1f
    @Volatile var toScale: Float = 1.0f

    /** jika false, loop berhenti saat selesai; jika true, tahan frame akhir */
    @Volatile var holdFinalFrame: Boolean = true

    /** easing (bisa diganti sesuai selera) */
    var easing: (Float) -> Float = { t -> 1f - (1f - t) * (1f - t) } // easeOutQuad

    private var startTime = 0L
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = true
        isDither = true
    }

    init {
        sleepThread = 16L
        width = bitmap.width
        height = bitmap.height
    } // ~60 FPS

    fun setBitmap(newBitmap: Bitmap) {
        bitmap = newBitmap
        width = bitmap.width
        height = bitmap.height
    }


    // --- Gambar isi: animasi zoom di ruang konten (origin 0,0)
    override fun draw(canvas: Canvas) {
        val now = System.currentTimeMillis()
        if (startTime == 0L) startTime = now
        val elapsed = now - startTime

        val raw = (elapsed.coerceAtMost(durationMs)).toFloat() / durationMs
        val progress = easing(raw)

        val animScale = fromScale + progress * (toScale - fromScale)

        // Zoom terhadap pusat konten (bukan viewport)
        val cx = width / 2f
        val cy = height / 2f

        canvas.withSave {
            // scale di ruang konten; setelah ini (0,0) tetap pojok kiri-atas konten
            scale(animScale, animScale, cx, cy)
            canvas.drawBitmap(bitmap, 0f, 0f, paint)
        }

        if (!holdFinalFrame && elapsed >= durationMs) {
            // hentikan loop; frame terakhir tidak ditahan
            running = false
        }
    }
}