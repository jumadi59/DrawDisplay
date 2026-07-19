package com.lib.drawdisplay

import android.graphics.Canvas
import android.graphics.Color
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withSave
import com.lib.drawdisplay.core.BaseDisplayHelper
import kotlin.math.max
import kotlin.math.min

abstract class DrawDisplay {
    abstract val displaySize: IntArray
    var backgroundColor: Int = Color.TRANSPARENT
    var sleepThread = 1000L
    protected var running = false
    protected var drawThread: Thread? = null

    enum class HAlign { LEFT, CENTER, RIGHT }
    enum class VAlign { TOP, CENTER, BOTTOM }
    enum class ScaleMode { FIT_CENTER, CENTER_CROP, STRETCH, NONE }
    @Volatile var scaleMode: ScaleMode = ScaleMode.FIT_CENTER

    /** Transform tambahan dari luar (parent/child) */

    @Volatile var width = 0
    @Volatile var height = 0
    @Volatile var translateX = 0f
    @Volatile var translateY = 0f
    @Volatile var scaleX = 1f
    @Volatile var scaleY = 1f
    @Volatile var rotationDeg = 0f
    @Volatile var pivotX = 0f
    @Volatile var pivotY = 0f
    @Volatile var clipToBounds = true

    /**
     * Gambar isi sebenarnya—child implement di sini.
     * Koordinat (0,0) adalah origin setelah semua transform diterapkan.
     */
    abstract fun draw(canvas: Canvas)

    /**
     * OPTIONAL: Child bisa override untuk menerapkan transform "dasar"
     * (mis. fit-center / center-crop berdasarkan ukuran konten).
     * Default: no-op (tidak ada transform dasar).
     *
     * @param canvas kanvas yang akan digambar
     * @param vw lebar viewport (canvas.width)
     * @param vh tinggi viewport (canvas.height)
     */
    open fun applyBaseTransform(canvas: Canvas, vw: Float, vh: Float) {
        val bw = width.toFloat()
        val bh = height.toFloat()
        if (bw <= 0f || bh <= 0f) return

        when (scaleMode) {
            ScaleMode.FIT_CENTER -> {
                val s = min(vw / bw, vh / bh)
                val tx = (vw - bw * s) / 2f
                val ty = (vh - bh * s) / 2f
                canvas.translate(tx, ty)
                canvas.scale(s, s)
            }
            ScaleMode.CENTER_CROP -> {
                val s = max(vw / bw, vh / bh)
                val tx = (vw - bw * s) / 2f
                val ty = (vh - bh * s) / 2f
                canvas.translate(tx, ty)
                canvas.scale(s, s)
            }
            ScaleMode.STRETCH -> {
                val sx = vw / bw
                val sy = vh / bh
                canvas.scale(sx, sy)
            }
            ScaleMode.NONE -> {
                val tx = (vw - bw) / 2f
                val ty = (vh - bh) / 2f
                canvas.translate(tx, ty)
            }
        }
    }

    /**
     * Pipeline render:
     * - clear bg
     * - clip (opsional)
     * - base transform (bisa dioverride child)
     * - user transform (translate → rotate → scale)
     * - draw(content)
     */
    open fun render(canvas: Canvas) {
        val vw = canvas.width.toFloat()
        val vh = canvas.height.toFloat()

        canvas.drawColor(backgroundColor)

        canvas.withSave {
            if (clipToBounds) clipRect(0f, 0f, vw, vh)

            // Base placement dari child (mis. center-crop)
            applyBaseTransform(this, vw, vh)

            // User transform (bisa diset dari luar/parent)
            translate(translateX, translateY)
            if (rotationDeg != 0f) {
                rotate(rotationDeg, pivotX, pivotY)
            }
            scale(scaleX, scaleY)

            // Gambar konten spesifik
            draw(this)
        }
    }

    open fun draw(displayHelper: BaseDisplayHelper) {
        width = displaySize[0]
        height = displaySize[1]
        if (width > 1 && height < 1) return

        if (running) return
        running = true
        drawThread = Thread {
            val bitmap = createBitmap(displaySize[0], displaySize[1])
            var canvas: Canvas? = null
            while (running) {
                try {
                    canvas = Canvas(bitmap)
                    // render dengan pipeline di atas
                    render(canvas)
                    try { Thread.sleep(sleepThread) } catch (_: InterruptedException) {}
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    canvas?.let { if (running) displayHelper.show(bitmap) }
                }
            }
        }
        drawThread?.start()
    }

    open fun dispose() {
        running = false
        drawThread?.join()
        drawThread = null
    }


    /** Helper mutator: aman dipanggil lintas thread untuk set transform */
    open fun setUserTransform(
        width: Int = this@DrawDisplay.width,
        height: Int = this@DrawDisplay.height,
        translateX: Float = this@DrawDisplay.translateX,
        translateY: Float = this@DrawDisplay.translateY,
        scaleX: Float = this@DrawDisplay.scaleX,
        scaleY: Float = this@DrawDisplay.scaleY,
        rotationDeg: Float = this@DrawDisplay.rotationDeg,
        pivotX: Float = this@DrawDisplay.pivotX,
        pivotY: Float = this@DrawDisplay.pivotY
    ) {
        this@DrawDisplay.width = width
        this@DrawDisplay.height = height
        this@DrawDisplay.translateX = translateX
        this@DrawDisplay.translateY = translateY
        this@DrawDisplay.scaleX = scaleX
        this@DrawDisplay.scaleY = scaleY
        this@DrawDisplay.rotationDeg = rotationDeg
        this@DrawDisplay.pivotX = pivotX
        this@DrawDisplay.pivotY = pivotY
    }
}
