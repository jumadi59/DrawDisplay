package com.lib.drawdisplay.core

import android.os.SystemClock

class MultiTapKeypad(
    private val commitTimeoutMs: Long = 800L,
    private var uppercase: Boolean = false
) {
    private val map: Map<Char, CharArray> = mapOf(
        '1' to charArrayOf('.', ',', '?', '!'),
        '2' to charArrayOf('a', 'b', 'c'),
        '3' to charArrayOf('d', 'e', 'f'),
        '4' to charArrayOf('g', 'h', 'i'),
        '5' to charArrayOf('j', 'k', 'l'),
        '6' to charArrayOf('m', 'n', 'o'),
        '7' to charArrayOf('p', 'q', 'r', 's'),
        '8' to charArrayOf('t', 'u', 'v'),
        '9' to charArrayOf('w', 'x', 'y', 'z'),
        '0' to charArrayOf(' '),
    )

    private var lastKey: Char? = null
    private var lastTapIndex: Int = 0
    private var lastTapTime: Long = 0L
    private var composing: Char? = null

    fun setUppercase(on: Boolean) {
        uppercase = on
    }

    fun onDigitPress(digit: Char, now: Long = SystemClock.uptimeMillis()): Pair<String, String> {
        val letters = map[digit] ?: return "" to ""

        if (composing != null && (now - lastTapTime) > commitTimeoutMs) {
            val committed = composing!!.finalChar().toString()
            reset()
            lastKey = digit
            lastTapIndex = 0
            lastTapTime = now
            composing = letters[0]
            return committed to composing!!.toString()
        }

        if (lastKey == digit && composing != null) {
            lastTapIndex = (lastTapIndex + 1) % letters.size
            composing = letters[lastTapIndex]
            lastTapTime = now
            return "" to composing!!.toString()
        }

        val committed = composing?.finalChar()?.toString().orEmpty()
        lastKey = digit
        lastTapIndex = 0
        lastTapTime = now
        composing = letters[0]
        return committed to composing!!.toString()
    }

    fun tick(now: Long = SystemClock.uptimeMillis()): String {
        if (composing == null) return ""
        if ((now - lastTapTime) > commitTimeoutMs) return flush()
        return ""
    }

    fun flush(): String {
        val committed = composing?.finalChar()?.toString().orEmpty()
        reset()
        return committed
    }

    private fun Char.finalChar(): Char = if (uppercase) uppercaseChar() else this

    private fun reset() {
        lastKey = null
        lastTapIndex = 0
        lastTapTime = 0L
        composing = null
    }
}
