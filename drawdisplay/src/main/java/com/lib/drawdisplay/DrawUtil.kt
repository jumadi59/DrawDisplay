package com.lib.drawdisplay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import androidx.core.graphics.createBitmap

object DrawUtil {
    fun canterBitmap(bitmap: Bitmap, targetWidth: Int, targetHeight: Int, backgroundColor: Int = Color.WHITE): Bitmap {
        val result = createBitmap(targetWidth, targetHeight)
        val canvas = Canvas(result)
        canvas.drawColor(backgroundColor)

        val scale = minOf(
            targetWidth.toFloat() / bitmap.width,
            targetHeight.toFloat() / bitmap.height
        )

        val scaledWidth = (bitmap.width * scale).toInt()
        val scaledHeight = (bitmap.height * scale).toInt()

        val left = (targetWidth - scaledWidth) / 2
        val top = (targetHeight - scaledHeight) / 2

        val destRect = Rect(left, top, left + scaledWidth, top + scaledHeight)

        canvas.drawBitmap(bitmap, null, destRect, null)

        return result
    }

    fun drawBitmapCenteredWithMargin(
        canvas: Canvas,
        bitmap: Bitmap,
        margin: Int
    ) {
        val canvasWidth = canvas.width
        val canvasHeight = canvas.height

        // Area tersedia setelah margin semua sisi
        val contentWidth = canvasWidth - margin * 2
        val contentHeight = canvasHeight - margin * 2

        // Hitung skala agar bitmap tetap proporsional dan fit dalam area margin
        val scale = minOf(
            contentWidth.toFloat() / bitmap.width,
            contentHeight.toFloat() / bitmap.height
        )

        val scaledWidth = bitmap.width * scale
        val scaledHeight = bitmap.height * scale

        // Posisi tengah dalam area margin
        val left = margin + (contentWidth - scaledWidth) / 2f
        val top = margin + (contentHeight - scaledHeight) / 2f

        val matrix = Matrix().apply {
            postScale(scale, scale)
            postTranslate(left, top)
        }

        canvas.drawBitmap(bitmap, matrix, null)
    }
}