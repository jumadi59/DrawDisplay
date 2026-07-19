package com.lib.drawdisplay

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.lib.drawdisplay.core.DrawDisplayManager
import com.lib.drawdisplay.core.KeyCode
import com.lib.drawdisplay.screen.Screen
import com.lib.drawdisplay.screen.ScreenResult
import com.lib.drawdisplay.screen.UiEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

enum class EyeMood { NEUTRAL, HAPPY, SAD, ANGRY, SLEEPY, SURPRISED }

class RobotEyesScreen(override var uiEngine: UiEngine? = null, mood: EyeMood = EyeMood.NEUTRAL) : Screen {

    private var scope = CoroutineScope(Dispatchers.IO)
    private val eyes = RobotEyes(mood)

    fun test() {
        scope.launch {
            while (true) {
                eyes.mood = EyeMood.values().random()
                Thread.sleep(4000)
            }
        }
    }

    override fun onKey(key: KeyCode): ScreenResult {
        when(key) {
            KeyCode.BUTTON_0 -> eyes.mood = EyeMood.NEUTRAL
            KeyCode.BUTTON_1 -> eyes.mood = EyeMood.HAPPY
            KeyCode.BUTTON_2 -> eyes.mood = EyeMood.SAD
            KeyCode.BUTTON_3 -> eyes.mood = EyeMood.ANGRY
            KeyCode.BUTTON_4 -> eyes.mood = EyeMood.SLEEPY
            KeyCode.BUTTON_5 -> eyes.mood = EyeMood.SURPRISED
            else -> {}
        }
        if (key == KeyCode.BUTTON_ESC) return ScreenResult.Exit
        return ScreenResult.Stay(false)
    }

    override fun render(canvas: Canvas) {
        eyes.render(canvas)
    }

    override fun resume() {}

    override fun pause() {
        scope.cancel()
    }
}

class RobotEyesDraw(mood: EyeMood = EyeMood.NEUTRAL, override val displaySize: IntArray = DrawDisplayManager.displayHelper?.displaySize ?: intArrayOf(0, 0)) : DrawDisplay() {

    private var scope = CoroutineScope(Dispatchers.IO)
    private val eyes = RobotEyes(mood)

    init {
        sleepThread = 16L
    }

    fun test() {
        scope.launch {
            while (true) {
                eyes.mood = EyeMood.values().random()
                Thread.sleep(4000)
            }
        }
    }

    override fun draw(canvas: Canvas) {
        eyes.render(canvas)
    }

    override fun dispose() {
        scope.cancel()
        super.dispose()
    }

}

class RobotEyes(
    var mood: EyeMood = EyeMood.NEUTRAL,
    var backgroundColor: Int = Color.BLACK,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {

    var width: Int = 0
    var height: Int = 0

    // Public controls
    var lookX: Float = 0f      // -1..+1
    var lookY: Float = 0f      // -1..+1
    var enableAutoBlink: Boolean = true
    var enableAutoLook: Boolean = true

    // Blink state
    private var blinkProgress = 0f          // 0..1
    private var blinking = false
    private var nextBlinkAt = clock() + randBlinkDelay()

    // Auto look state
    private var targetLookX = 0f
    private var targetLookY = 0f
    private var nextLookAt = clock() + randLookDelay()

    // Paints
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.BLACK
        alpha = 210
    }
    private val eyeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(15, 18, 22)
    }
    private val eyeGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(0, 255, 200)
        alpha = 55
    }
    private val irisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(0, 255, 200)
    }
    private val pupilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.BLACK
        alpha = 200
    }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
        alpha = 180
    }
    private val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.rgb(0, 255, 200)
        alpha = 160
    }


     fun render(canvas: Canvas) {
        val now = clock()
        updateBlink(now)
        updateAutoLook(now)

        // Background
        canvas.drawColor(backgroundColor)

        // Canvas size (Android Canvas tidak expose width/height langsung; biasanya dari View)
        // Workaround: gunakan clip bounds
        val b = canvas.clipBounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()

        // Layout
        val cx = b.left + w / 2f
        val cy = b.top + h / 2f

        val panelW = w * 0.78f
        val panelH = h * 0.38f
        val panelR = min(panelW, panelH) * 0.18f

        val panelRect = RectF(
            cx - panelW / 2f,
            cy - panelH / 2f,
            cx + panelW / 2f,
            cy + panelH / 2f
        )

        // Draw frame/panel
        canvas.drawRoundRect(panelRect, panelR, panelR, framePaint)

        // Eyes area inside panel
        val eyeAreaPaddingX = panelW * 0.08f
        val eyeAreaPaddingY = panelH * 0.18f
        val eyeArea = RectF(
            panelRect.left + eyeAreaPaddingX,
            panelRect.top + eyeAreaPaddingY,
            panelRect.right - eyeAreaPaddingX,
            panelRect.bottom - eyeAreaPaddingY
        )

        // Eye metrics
        val gap = eyeArea.width() * 0.08f
        val eyeW = (eyeArea.width() - gap) / 2f
        val eyeH = eyeArea.height()

        val leftEye = RectF(eyeArea.left, eyeArea.top, eyeArea.left + eyeW, eyeArea.bottom)
        val rightEye = RectF(eyeArea.right - eyeW, eyeArea.top, eyeArea.right, eyeArea.bottom)

        drawEye(canvas, leftEye, isLeft = true, nowMs = now)
        drawEye(canvas, rightEye, isLeft = false, nowMs = now)

        // Optional: small “mouth” / status line under panel (cute)
        drawMouth(canvas, panelRect)
    }

    private fun drawEye(canvas: Canvas, rect: RectF, isLeft: Boolean, nowMs: Long) {
        val r = min(rect.width(), rect.height()) * 0.22f

        // Eye background
        canvas.drawRoundRect(rect, r, r, eyeBgPaint)

        // Glow overlay
        canvas.drawRoundRect(rect, r, r, eyeGlowPaint)

        // Blink: clamp opening height
        val open = 1f - blinkEase(blinkProgress)
        val centerY = rect.centerY()
        val halfOpen = rect.height() * 0.5f * open
        val clipRect = RectF(rect.left, centerY - halfOpen, rect.right, centerY + halfOpen)

        canvas.save()
        canvas.clipRect(clipRect)

        // Look offset (scaled)
        val lx = lookX.coerceIn(-1f, 1f)
        val ly = lookY.coerceIn(-1f, 1f)

        val irisRadius = min(rect.width(), rect.height()) * 0.22f
        val pupilRadius = irisRadius * 0.45f

        val maxOffsetX = rect.width() * 0.12f
        val maxOffsetY = rect.height() * 0.10f

        var offsetX = lx * maxOffsetX
        var offsetY = ly * maxOffsetY

        // Slight divergence for left/right eye to feel “robot”
        val diverge = rect.width() * 0.02f
        offsetX += if (isLeft) -diverge else diverge

        // Mood affects iris/pupil/eyelid shapes
        val moodParams = moodParams(mood)

        val irisCx = rect.centerX() + offsetX
        val irisCy = rect.centerY() + offsetY

        // Iris
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.FILL
        paint.color = moodParams.irisColor
        paint.alpha = moodParams.irisAlpha
        canvas.drawCircle(irisCx, irisCy, irisRadius * moodParams.irisScale, paint)

        // Pupil
        pupilPaint.alpha = moodParams.pupilAlpha
        canvas.drawCircle(irisCx, irisCy, pupilRadius * moodParams.pupilScale, pupilPaint)

        // Highlight
        val hlR = pupilRadius * 0.55f
        canvas.drawCircle(
            irisCx - hlR * 0.9f,
            irisCy - hlR * 0.9f,
            hlR,
            highlightPaint
        )

        // Expression “eyelids / brows” as overlays (still inside clip)
        drawEyelidExpression(canvas, rect, isLeft, moodParams)

        canvas.restore()

        // Optional scanline
        val scanY = rect.top + (rect.height() * (0.25f + 0.15f * sin(nowMs / 300.0).toFloat()))
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = rect.height() * 0.04f
        paint.color = moodParams.irisColor
        paint.alpha = 18
        canvas.drawLine(rect.left + r * 0.4f, scanY, rect.right - r * 0.4f, scanY, paint)
    }

    private fun drawEyelidExpression(canvas: Canvas, rect: RectF, isLeft: Boolean, p: MoodParams) {
        // Draw a soft “lid” shape at top/bottom to express emotion
        val path = Path()
        val top = rect.top
        val left = rect.left
        val right = rect.right
        val bottom = rect.bottom

        // Brow slope (negative = angry, positive = sad)
        val slope = p.browSlope * rect.height()
        val lift = p.browLift * rect.height()

        val y0 = top + lift
        val yLeft = y0 + if (isLeft) -slope else slope
        val yRight = y0 + if (isLeft) slope else -slope

        // Top lid
        path.moveTo(left, top)
        path.lineTo(left, yLeft)
        path.quadTo(rect.centerX(), y0 - rect.height() * 0.10f, right, yRight)
        path.lineTo(right, top)
        path.close()

        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        paint.alpha = (p.lidAlphaTop * 255).roundToInt().coerceIn(0, 255)
        canvas.drawPath(path, paint)

        // Bottom lid (sleepy/sad)
        if (p.lidAlphaBottom > 0f) {
            val pathB = Path()
            val by0 = bottom - (p.bottomLift * rect.height())
            pathB.moveTo(left, bottom)
            pathB.lineTo(left, by0)
            pathB.quadTo(rect.centerX(), by0 + rect.height() * 0.10f, right, by0)
            pathB.lineTo(right, bottom)
            pathB.close()

            paint.alpha = (p.lidAlphaBottom * 255).roundToInt().coerceIn(0, 255)
            canvas.drawPath(pathB, paint)
        }
    }

    private fun drawMouth(canvas: Canvas, panelRect: RectF) {
        val w = panelRect.width()
        val h = panelRect.height()
        val cx = panelRect.centerX()
        val y = panelRect.bottom + h * 0.18f

        mouthPaint.strokeWidth = h * 0.10f

        val mouthW = w * 0.22f
        val mouthH = h * 0.10f

        val path = Path()
        when (mood) {
            EyeMood.HAPPY -> {
                path.moveTo(cx - mouthW / 2f, y)
                path.quadTo(cx, y + mouthH, cx + mouthW / 2f, y)
            }
            EyeMood.SAD -> {
                path.moveTo(cx - mouthW / 2f, y + mouthH)
                path.quadTo(cx, y, cx + mouthW / 2f, y + mouthH)
            }
            EyeMood.ANGRY -> {
                path.moveTo(cx - mouthW / 2f, y + mouthH * 0.6f)
                path.lineTo(cx + mouthW / 2f, y + mouthH * 0.6f)
            }
            EyeMood.SLEEPY -> {
                path.moveTo(cx - mouthW / 2f, y + mouthH * 0.8f)
                path.quadTo(cx, y + mouthH * 0.7f, cx + mouthW / 2f, y + mouthH * 0.8f)
            }
            EyeMood.SURPRISED -> {
                paint.reset()
                paint.isAntiAlias = true
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = mouthPaint.strokeWidth
                paint.color = mouthPaint.color
                paint.alpha = mouthPaint.alpha
                canvas.drawCircle(cx, y + mouthH * 0.5f, mouthH * 0.55f, paint)
                return
            }
            else -> {
                path.moveTo(cx - mouthW / 2f, y)
                path.lineTo(cx + mouthW / 2f, y)
            }
        }
        canvas.drawPath(path, mouthPaint)
    }

    private fun updateBlink(now: Long) {
        if (!enableAutoBlink) return

        if (!blinking && now >= nextBlinkAt) {
            blinking = true
            blinkProgress = 0f
        }

        if (blinking) {
            // Blink duration ~ 140ms
            val dt = 1f / 9f
            blinkProgress += dt
            if (blinkProgress >= 1f) {
                blinkProgress = 0f
                blinking = false
                nextBlinkAt = now + randBlinkDelay()
            }
        }
    }

    private fun updateAutoLook(now: Long) {
        if (!enableAutoLook) return

        if (now >= nextLookAt) {
            targetLookX = Random.nextFloat() * 2f - 1f
            targetLookY = (Random.nextFloat() * 2f - 1f) * 0.6f
            nextLookAt = now + randLookDelay()
        }

        // Smooth approach
        lookX += (targetLookX - lookX) * 0.05f
        lookY += (targetLookY - lookY) * 0.05f
    }

    private fun randBlinkDelay(): Long = (1800L..5200L).random()
    private fun randLookDelay(): Long = (900L..2200L).random()

    private fun blinkEase(t: Float): Float {
        // 0..1 -> close and open quickly (like a bell curve)
        val x = t.coerceIn(0f, 1f)
        val s = sin(x * Math.PI).toFloat()
        return s * s // 0..1..0
    }

    private data class MoodParams(
        val irisColor: Int,
        val irisAlpha: Int,
        val irisScale: Float,
        val pupilAlpha: Int,
        val pupilScale: Float,
        val browSlope: Float,      // -1..+1
        val browLift: Float,       // 0..0.4
        val lidAlphaTop: Float,    // 0..1
        val lidAlphaBottom: Float, // 0..1
        val bottomLift: Float      // 0..0.5
    )

    private fun moodParams(m: EyeMood): MoodParams {
        return when (m) {
            EyeMood.HAPPY -> MoodParams(
                irisColor = Color.rgb(0, 255, 200),
                irisAlpha = 220,
                irisScale = 1.05f,
                pupilAlpha = 180,
                pupilScale = 0.85f,
                browSlope = 0.0f,
                browLift = 0.05f,
                lidAlphaTop = 0.15f,
                lidAlphaBottom = 0.0f,
                bottomLift = 0f
            )
            EyeMood.ANGRY -> MoodParams(
                irisColor = Color.rgb(255, 60, 60),
                irisAlpha = 235,
                irisScale = 1.0f,
                pupilAlpha = 220,
                pupilScale = 0.95f,
                browSlope = -0.35f,
                browLift = 0.02f,
                lidAlphaTop = 0.35f,
                lidAlphaBottom = 0.0f,
                bottomLift = 0f
            )
            EyeMood.SAD -> MoodParams(
                irisColor = Color.rgb(0, 200, 255),
                irisAlpha = 210,
                irisScale = 0.98f,
                pupilAlpha = 200,
                pupilScale = 0.9f,
                browSlope = 0.28f,
                browLift = 0.10f,
                lidAlphaTop = 0.22f,
                lidAlphaBottom = 0.10f,
                bottomLift = 0.10f
            )
            EyeMood.SLEEPY -> MoodParams(
                irisColor = Color.rgb(0, 255, 200),
                irisAlpha = 180,
                irisScale = 0.95f,
                pupilAlpha = 160,
                pupilScale = 0.8f,
                browSlope = 0.0f,
                browLift = 0.18f,
                lidAlphaTop = 0.30f,
                lidAlphaBottom = 0.35f,
                bottomLift = 0.22f
            )
            EyeMood.SURPRISED -> MoodParams(
                irisColor = Color.rgb(255, 240, 90),
                irisAlpha = 235,
                irisScale = 1.10f,
                pupilAlpha = 230,
                pupilScale = 1.15f,
                browSlope = 0.0f,
                browLift = 0.0f,
                lidAlphaTop = 0.05f,
                lidAlphaBottom = 0.0f,
                bottomLift = 0f
            )
            else -> MoodParams(
                irisColor = Color.rgb(0, 255, 200),
                irisAlpha = 210,
                irisScale = 1.0f,
                pupilAlpha = 200,
                pupilScale = 0.9f,
                browSlope = 0.0f,
                browLift = 0.06f,
                lidAlphaTop = 0.18f,
                lidAlphaBottom = 0.0f,
                bottomLift = 0f
            )
        }
    }

}
