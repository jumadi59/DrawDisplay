package com.lib.drawdisplay

import android.graphics.*
import androidx.core.graphics.withSave
import com.lib.drawdisplay.core.DrawDisplayManager
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class DrawClock(
    override val displaySize: IntArray = DrawDisplayManager.displayHelper?.displaySize ?: intArrayOf(0, 0)
) : DrawDisplay() {

    // Opsi tampilan
    @Volatile var showMinorTicks: Boolean = true
    @Volatile var showMajorTicks: Boolean = true
    @Volatile var showNumerals: Boolean = true
    @Volatile var smoothSeconds: Boolean = true
    @Volatile var showDigitalOverlay: Boolean = false
    @Volatile var tz: TimeZone = TimeZone.getDefault()

    // Style
    @Volatile var dialColor: Int = Color.BLACK
    @Volatile var tickColor: Int = Color.DKGRAY
    @Volatile var numeralColor: Int = Color.DKGRAY
    @Volatile var hourHandColor: Int = Color.WHITE
    @Volatile var minuteHandColor: Int = Color.WHITE
    @Volatile var secondHandColor: Int = Color.RED
    @Volatile var digitalColor: Int = Color.WHITE
    @Volatile var digitalBgColor: Int = 0x66000000  // semi-transparan

    // Kanvas logis 1000x1000 (origin di kiri-atas)
    private val baseSize = 500f

    init {
        sleepThread = 1000L
        width = baseSize.toInt()
        height = baseSize.toInt()
    } // ~60 FPS


    // Paints
    private val dialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f
        color = dialColor
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = tickColor
    }
    private val numeralPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = numeralColor
        textAlign = Paint.Align.CENTER
        this.textSize = 72f
    }
    private val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 22f
        strokeCap = Paint.Cap.ROUND
        color = hourHandColor
    }
    private val minutePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 16f
        strokeCap = Paint.Cap.ROUND
        color = minuteHandColor
    }
    private val secondPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
        color = secondHandColor
    }
    private val centerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = secondHandColor
    }
    private val digitalBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = digitalBgColor
    }
    private val digitalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = digitalColor
        textAlign = Paint.Align.CENTER
        this.textSize = 64f
    }

    // Terapkan base transform → mapping base 1000x1000 ke viewport
    override fun applyBaseTransform(canvas: Canvas, vw: Float, vh: Float) {
        val bw = baseSize
        val bh = baseSize
        when (scaleMode) {
            ScaleMode.FIT_CENTER -> {
                val s = min(vw / bw, vh / bh)
                val tx = (vw - bw * s) / 2f
                val ty = (vh - bh * s) / 2f
                canvas.translate(tx, ty)
                canvas.scale(s, s)
            }
            ScaleMode.CENTER_CROP -> {
                val s = kotlin.math.max(vw / bw, vh / bh)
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

    override fun draw(canvas: Canvas) {
        // Update warna paint jika diubah saat runtime
        dialPaint.color = dialColor
        tickPaint.color = tickColor
        numeralPaint.color = numeralColor
        hourPaint.color = hourHandColor
        minutePaint.color = minuteHandColor
        secondPaint.color = secondHandColor
        digitalPaint.color = digitalColor
        digitalBgPaint.color = digitalBgColor

        val cx = baseSize / 2f
        val cy = baseSize / 2f
        val radius = baseSize * 0.45f

        // Dial luar
        canvas.drawCircle(cx, cy, radius, dialPaint)

        // Ticks
        if (showMinorTicks || showMajorTicks) {
            for (i in 0 until 60) {
                val isMajor = (i % 5 == 0)
                if ((isMajor && showMajorTicks) || (!isMajor && showMinorTicks)) {
                    val angle = Math.toRadians((i * 6.0) - 90.0)
                    val cosA = cos(angle).toFloat()
                    val sinA = sin(angle).toFloat()
                    val rOuter = radius
                    val rInner = rOuter - if (isMajor) 40f else 20f
                    val x1 = cx + cosA * rInner
                    val y1 = cy + sinA * rInner
                    val x2 = cx + cosA * rOuter
                    val y2 = cy + sinA * rOuter
                    canvas.drawLine(x1, y1, x2, y2, tickPaint)
                }
            }
        }

        // Numerals 1..12
        if (showNumerals) {
            val fm = numeralPaint.fontMetrics
            val textRadius = radius - 90f
            for (h in 1..12) {
                val angle = Math.toRadians((h % 12) * 30.0 - 90.0)
                val x = cx + cos(angle).toFloat() * textRadius
                val y = cy + sin(angle).toFloat() * textRadius - (fm.ascent + fm.descent) / 2f
                canvas.drawText(h.toString(), x, y, numeralPaint)
            }
        }

        // Waktu sekarang
        val cal = Calendar.getInstance(tz)
        val hour = cal.get(Calendar.HOUR)
        val minute = cal.get(Calendar.MINUTE)
        val second = cal.get(Calendar.SECOND)
        val millis = cal.get(Calendar.MILLISECOND)

        val secFrac = if (smoothSeconds) (second + millis / 1000f) else second.toFloat()
        val minFrac = minute + secFrac / 60f
        val hourFrac = (hour % 12) + minFrac / 60f

        // Sudut (derajat 0 di kanan → putar -90 biar jam 12 di atas)
        val hourAngle = (hourFrac / 12f) * 360f - 90f
        val minAngle = (minFrac / 60f) * 360f - 90f
        val secAngle = (secFrac / 60f) * 360f - 90f

        // Panjang jarum
        val hourLen = radius * 0.55f
        val minLen = radius * 0.78f
        val secLen = radius * 0.85f

        // Gambar jarum
        fun drawHand(angleDeg: Float, length: Float, p: Paint) {
            val rad = Math.toRadians(angleDeg.toDouble())
            val x = cx + cos(rad).toFloat() * length
            val y = cy + sin(rad).toFloat() * length
            canvas.drawLine(cx, cy, x, y, p)
        }
        drawHand(hourAngle, hourLen, hourPaint)
        drawHand(minAngle, minLen, minutePaint)
        drawHand(secAngle, secLen, secondPaint)

        // Titik pusat
        canvas.drawCircle(cx, cy, 10f, centerDotPaint)

        // Digital overlay (opsional)
        if (showDigitalOverlay) {
            val h24 = cal.get(Calendar.HOUR_OF_DAY)
            val mm = String.format("%02d", minute)
            val ss = String.format("%02d", second)
            val txt = "$h24:$mm:$ss"
            val padH = 20f
            val padW = 28f
            val fm = digitalPaint.fontMetrics
            val txtW = digitalPaint.measureText(txt)
            val txtH = fm.bottom - fm.top
            val bx = cx
            val by = cy + radius * 0.55f
            val rect = RectF(
                bx - txtW / 2f - padW,
                by + fm.top - padH,
                bx + txtW / 2f + padW,
                by + fm.bottom + padH
            )
            canvas.withSave {
                drawRoundRect(rect, 18f, 18f, digitalBgPaint)
                drawText(txt, bx, by - (fm.ascent + fm.descent) / 2f, digitalPaint)
            }
        }
    }
}