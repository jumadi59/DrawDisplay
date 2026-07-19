package com.lib.drawdisplay

import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.text.LineBreaker
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withSave
import com.lib.drawdisplay.core.DrawDisplayManager
import com.lib.drawdisplay.core.BaseDisplayHelper
import kotlin.math.max
import kotlin.math.min

open class DrawText(
    text: CharSequence,
    override val displaySize: IntArray =
        DrawDisplayManager.displayHelper?.displaySize ?: intArrayOf(0, 0),
    /** Margin ke tepi viewport dalam px */
    @Volatile var marginPx: Int = 12,
) : DrawDisplay() {

    @Volatile var hAlign: HAlign = HAlign.CENTER
    @Volatile var vAlign: VAlign = VAlign.CENTER

    // Text props
    @Volatile var text: CharSequence = text; private set
    @Volatile var textColor: Int = Color.BLACK
    @Volatile var textSize: Float = 20f
    @Volatile var textFont: Typeface? = null
    @Volatile var letterSpacing: Float = 0f
    @Volatile var lineSpacingMult: Float = 1.0f
    @Volatile var lineSpacingExtraPx: Float = 0f
    @Volatile var textAlign: Layout.Alignment = Layout.Alignment.ALIGN_CENTER
    @Volatile var maxWidthPx: Int = 0              // 0 = gunakan lebar area available
    @Volatile var maxLines: Int = Integer.MAX_VALUE
    @Volatile var ellipsize: TextUtils.TruncateAt? = null

    // Optional shadow
    @Volatile var shadowColor: Int? = null
    @Volatile var shadowRadius: Float = 0f
    @Volatile var shadowDx: Float = 0f
    @Volatile var shadowDy: Float = 0f

    private val metrics = DrawDisplayManager.displayHelper?.metrics
        ?: Resources.getSystem().displayMetrics

    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        this.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
            this@DrawText.textSize, metrics)
        isDither = true
        isFilterBitmap = true
    }

    private var layout: StaticLayout? = null
    private var contentW = 0f
    private var contentH = 0f
    private var lastAvailW = -1f
    private var lastAvailH = -1f

    init { backgroundColor = Color.WHITE }

    fun setText(newText: CharSequence) {
        text = newText
        layout = null
    }

    fun setTextSizeSp(sp: Float) {
        textSize = sp
        paint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, metrics)
        layout = null
    }

    fun setTypeface(tf: Typeface?) {
        textFont = tf
        paint.typeface = tf
        layout = null
    }

    fun setShadow(color: Int?, radius: Float = 0f, dx: Float = 0f, dy: Float = 0f) {
        shadowColor = color
        shadowRadius = radius
        shadowDx = dx
        shadowDy = dy
        if (color != null && radius > 0f) paint.setShadowLayer(radius, dx, dy, color)
        else paint.clearShadowLayer()
        layout = null
    }

    /** Bangun StaticLayout sesuai lebar available (atau maxWidthPx bila diset) */
    private fun ensureLayout(availW: Float) {
        val targetW = max(1, (if (maxWidthPx > 0) min(maxWidthPx.toFloat(), availW) else availW).toInt())
        paint.apply {
            color = textColor
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                letterSpacing = this@DrawText.letterSpacing
            }
            typeface = this@DrawText.textFont
        }

        layout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, paint, targetW)
                .setAlignment(textAlign)
                .setLineSpacing(lineSpacingExtraPx, lineSpacingMult)
                .setIncludePad(true)
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NORMAL)
                .also {
                    if (Build.VERSION.SDK_INT > Build.VERSION_CODES.Q) {
                        it.setBreakStrategy(LineBreaker.BREAK_STRATEGY_BALANCED)
                    }
                }
                .setMaxLines(maxLines)
                .setEllipsize(ellipsize)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(
                text, paint, targetW, textAlign,
                lineSpacingMult, lineSpacingExtraPx, true
            )
        }

        // Ukuran konten logis
        layout?.let {
            contentW = it.width.toFloat()
            contentH = it.height.toFloat()
        } ?: run {
            contentW = 0f; contentH = 0f
        }
    }

    /** Base transform: terapkan margin, hitung layout & skala, lalu align */
    override fun applyBaseTransform(canvas: Canvas, vw: Float, vh: Float) {
        val m = marginPx.coerceAtLeast(0).toFloat()
        val availW = (vw - 2f * m).coerceAtLeast(0f)
        val availH = (vh - 2f * m).coerceAtLeast(0f)

        if (layout == null || availW != lastAvailW || availH != lastAvailH) {
            ensureLayout(availW)
            lastAvailW = availW
            lastAvailH = availH
        }
        if (contentW <= 0f || contentH <= 0f) return

        val (sx, sy) = when (scaleMode) {
            ScaleMode.FIT_CENTER -> {
                val s = min(availW / contentW, availH / contentH)
                s to s
            }
            ScaleMode.CENTER_CROP -> {
                val s = max(availW / contentW, availH / contentH)
                s to s
            }
            ScaleMode.STRETCH -> {
                (availW / contentW) to (availH / contentH)
            }
            ScaleMode.NONE -> {
                1f to 1f
            }
        }

        val scaledW = contentW * sx
        val scaledH = contentH * sy

        val left = when (hAlign) {
            HAlign.LEFT -> 0f
            HAlign.CENTER -> (availW - scaledW) / 2f
            HAlign.RIGHT -> (availW - scaledW)
        }
        val top = when (vAlign) {
            VAlign.TOP -> 0f
            VAlign.CENTER -> (availH - scaledH) / 2f
            VAlign.BOTTOM -> (availH - scaledH)
        }

        // margin → align dalam area → scale
        canvas.translate(m + left, m + top)
        canvas.scale(sx, sy)
    }

    /** Gambar isi (layout) pada origin setelah semua transform */
    override fun draw(canvas: Canvas) {
        val sl = layout ?: return
        canvas.withSave {
            sl.draw(this)
        }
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