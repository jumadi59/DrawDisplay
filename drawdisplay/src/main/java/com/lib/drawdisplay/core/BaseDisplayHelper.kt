package com.lib.drawdisplay.core

import android.content.Context
import android.graphics.Bitmap
import android.util.DisplayMetrics

interface BaseDisplayHelper {
    var displaySize: IntArray
    var isSupport: Boolean
    var metrics: DisplayMetrics

    fun init(context: Context): BaseDisplayHelper

    fun show(bitmap: Bitmap)

    fun show(byteArray: ByteArray)

    fun showText(text: String) {}

    fun close()

    fun setBootLogo(bitmap: Bitmap): Int = -1
}
