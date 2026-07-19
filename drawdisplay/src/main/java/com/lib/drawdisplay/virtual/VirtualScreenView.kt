package com.lib.drawdisplay.virtual

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.os.Looper
import android.util.AttributeSet
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.View
import com.lib.drawdisplay.core.BaseDisplayHelper
import androidx.core.graphics.createBitmap

class VirtualScreenView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs), BaseDisplayHelper {

    private var bufferBitmap: Bitmap? = null
    override var displaySize: IntArray = intArrayOf(0, 0)
    override var isSupport: Boolean = true
    override var metrics: DisplayMetrics = context.resources.displayMetrics

    var clearColor: Int = Color.BLACK
    private val dstRect = Rect() // reuse objek menghindari alloc

    override fun init(context: Context): BaseDisplayHelper = this

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        displaySize = intArrayOf(measuredWidth, measuredHeight)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        displaySize = intArrayOf(w, h)
        // Tidak memaksa recreate bitmap di sini; kita render apa pun yang terakhir di-show().
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bmp = bufferBitmap
        if (bmp == null || bmp.isRecycled) {
            canvas.drawColor(clearColor)
            return
        }

        // Jika ukuran bitmap != view, skalakan ke kanvas view
        dstRect.set(0, 0, width, height)
        canvas.drawBitmap(bmp, null, dstRect, null)
    }

    /** Aman dipanggil dari thread mana pun */
    override fun show(bitmap: Bitmap) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            bufferBitmap = bitmap
            invalidate()
        } else {
            post {
                bufferBitmap = bitmap
                invalidate()
            }
        }
    }

    override fun show(byteArray: ByteArray) {
        // kalau butuh: decode to BitmapFactory.decodeByteArray(...), lalu panggil show()
         val bmp = BitmapFactory.decodeByteArray(byteArray, 0, byteArray.size)
         show(bmp)
    }

    override fun showText(text: String) {
        val w = if (displaySize[0] > 0) displaySize[0] else width
        val h = if (displaySize[1] > 0) displaySize[1] else height
        if (w <= 0 || h <= 0) return

        val bmp = drawBitmapWithCenteredText(
            targetWidth = w,
            targetHeight = h,
            text = text,
            backgroundColor = Color.WHITE,
            textColor = Color.BLACK,
            textSizeSp = 16f
        )
        show(bmp)
    }

    /** Bersihkan layar (tanpa mengubah bufferBitmap) */
    fun clear() {
        bufferBitmap = null
        invalidate()
    }

    override fun close() {
        // Jangan recycle bitmap yang mungkin bukan milik kita;
        // cukup lepas referensi biar GC yang urus.
        bufferBitmap = null
        invalidate()
    }

    private fun drawBitmapWithCenteredText(
        targetWidth: Int,
        targetHeight: Int,
        text: String,
        backgroundColor: Int = Color.WHITE,
        textColor: Int = Color.BLACK,
        textSizeSp: Float = 16f
    ): Bitmap {
        val result = createBitmap(targetWidth, targetHeight)
        val canvas = Canvas(result)
        canvas.drawColor(backgroundColor)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, textSizeSp, metrics)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }

        // center via baseline yang benar
        val fm = paint.fontMetrics
        val cx = targetWidth / 2f
        val cy = targetHeight / 2f
        val baseline = cy - (fm.ascent + fm.descent) / 2f

        canvas.drawText(text, cx, baseline, paint)
        return result
    }
}
