package com.lib.drawdisplay.screen

class Tween(
    private val durationMs: Long,
    private val ease: (Float) -> Float,
    private val repeat: Boolean = false,
    private val onUpdate: (Float) -> Unit,
    private val onEnd: (() -> Unit)? = null
) {
    private var elapsedMs = 0f
    var done = false; private set

    fun tick(dtSec: Float) {
        if (done) return
        elapsedMs += dtSec * 1000f
        var t = (elapsedMs / durationMs).coerceIn(0f, 1f)
        val v = ease(t)
        onUpdate(v)
        if (t >= 1f) {
            if (repeat) elapsedMs = 0f else { done = true; onEnd?.invoke() }
        }
    }
}
