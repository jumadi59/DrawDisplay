package com.lib.drawdisplay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import com.lib.drawdisplay.core.DrawDisplayManager
import com.lib.drawdisplay.core.BaseDisplayHelper
import kotlin.math.max
import kotlin.math.min
import androidx.core.graphics.scale

open class DrawBitmap(
    protected var bitmap: Bitmap,
    @Volatile protected var margin: Int = 12
) : DrawDisplay() {

    override val displaySize: IntArray =
        DrawDisplayManager.displayHelper?.displaySize ?: intArrayOf(0, 0)

    @Volatile var hAlign: HAlign = HAlign.CENTER
    @Volatile var vAlign: VAlign = VAlign.CENTER

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = true
        isDither = true
    }

    init {
        backgroundColor = Color.WHITE
        width = bitmap.width
        height = bitmap.height
    }

    /** Base transform: terapkan margin + penempatan & skala konten */
    override fun applyBaseTransform(canvas: Canvas, vw: Float, vh: Float) {
        val bw = width.toFloat()
        val bh = height.toFloat()
        if (bw <= 0f || bh <= 0f) return

        val m = margin.toFloat().coerceAtLeast(0f)
        val availW = (vw - 2f * m).coerceAtLeast(0f)
        val availH = (vh - 2f * m).coerceAtLeast(0f)

        val sx: Float
        val sy: Float
        when (scaleMode) {
            ScaleMode.FIT_CENTER -> {
                val s = min(availW / bw, availH / bh).coerceAtMost(1e6f)
                sx = s; sy = s
            }
            ScaleMode.CENTER_CROP -> {
                val s = max(availW / bw, availH / bh).coerceAtMost(1e6f)
                sx = s; sy = s
            }
            ScaleMode.STRETCH -> {
                sx = (availW / bw).coerceAtMost(1e6f)
                sy = (availH / bh).coerceAtMost(1e6f)
            }
            ScaleMode.NONE -> {
                sx = 1f; sy = 1f
            }
        }

        val scaledW = bw * sx
        val scaledH = bh * sy

        // posisi dalam area yang sudah dipangkas margin
        val baseLeft = when (hAlign) {
            HAlign.LEFT   -> 0f
            HAlign.CENTER -> (availW - scaledW) / 2f
            HAlign.RIGHT  -> (availW - scaledW)
        }
        val baseTop = when (vAlign) {
            VAlign.TOP    -> 0f
            VAlign.CENTER -> (availH - scaledH) / 2f
            VAlign.BOTTOM -> (availH - scaledH)
        }

        canvas.translate(m + baseLeft, m + baseTop)
        canvas.scale(sx, sy)
    }

    override fun draw(canvas: Canvas) {
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
    }

    override fun setUserTransform(
        width: Int,
        height: Int,
        translateX: Float,
        translateY: Float,
        scaleX: Float,
        scaleY: Float,
        rotationDeg: Float,
        pivotX: Float,
        pivotY: Float
    ) {
        val lastW = this@DrawBitmap.width
        val lastH = this@DrawBitmap.height

        super.setUserTransform(
            width,
            height,
            translateX,
            translateY,
            scaleX,
            scaleY,
            rotationDeg,
            pivotX,
            pivotY
        )
        if (width != lastW || height != lastH) bitmap = bitmap.scale(width, height)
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