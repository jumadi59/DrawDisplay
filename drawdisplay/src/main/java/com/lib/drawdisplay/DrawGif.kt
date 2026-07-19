package com.lib.drawdisplay

import android.graphics.Canvas
import android.graphics.Movie
import com.lib.drawdisplay.core.DrawDisplayManager
import java.io.InputStream

open class DrawGif(
    gifInputStream: InputStream,
    protected val loop: Boolean = true,
    override val displaySize: IntArray =
        DrawDisplayManager.displayHelper?.displaySize ?: intArrayOf(0, 0)
) : DrawDisplay() {

    /** Expose biar child bisa akses langsung kalau perlu */
    protected val movie: Movie = Movie.decodeStream(gifInputStream)

    /** Timing */
    @Volatile protected var startTime: Long = 0
    @Volatile protected var durationMs: Int = (movie.duration().takeIf { it > 0 } ?: 1000)

    init {
        sleepThread = 16L
        width = movie.width()
        height = movie.height()

    } // ~60fps


    /** Set waktu frame; hentikan kalau non-loop dan sudah selesai */
    protected open fun resolveFrameTime(nowMs: Long): Int {
        if (startTime == 0L) startTime = nowMs
        val elapsed = nowMs - startTime
        val t = if (loop) (elapsed % durationMs).toInt()
        else elapsed.coerceAtMost(durationMs.toLong()).toInt()
        if (!loop && elapsed >= durationMs) running = false
        return t
    }

    /** Gambar isi (frame) pada origin setelah semua transform */
    override fun draw(canvas: Canvas) {
        val t = resolveFrameTime(System.currentTimeMillis())
        movie.setTime(t)
        movie.draw(canvas, 0f, 0f)
    }

}
