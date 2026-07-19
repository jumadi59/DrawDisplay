package com.lib.drawdisplay.screen

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface

class Paints(
    var textSize: Float = 20f,
    val accentColor: Int = Color.argb(255, 90, 200, 90),
    val dimColor: Int = Color.argb(255, 80, 80, 80),
    val white: Int = Color.WHITE
) {
    var text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = white
        this.textSize = textSize
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
    }
    var title = Paint(text).apply { textSize = text.textSize * 1.1f }
    var accent = Paint(text).apply { color = accentColor }
    var dim = Paint(text).apply { color = dimColor }
    var stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = accentColor
    }
    var fillAccent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(40, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
    }
    var fillDim: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(
            25,
            Color.red(dimColor),
            Color.green(dimColor),
            Color.blue(dimColor)
        )
    }
}


fun Canvas.drawTextLeft(p: Paint, x: Float, y: Float, text: String) {
    drawText(text, x, y - p.fontMetrics.ascent, p)
}

// Garis & kotak util
fun Canvas.hline(y: Float, p: Paint) = drawLine(0f, y, width.toFloat(), y, p)
fun Canvas.rect(x: Float, y: Float, w: Float, h: Float, p: Paint) =
    drawRect(x, y, x + w, y + h, p)
