package com.lib.drawdisplay.screen

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.Choreographer
import androidx.core.graphics.createBitmap
import com.lib.drawdisplay.core.BaseDisplayHelper
import com.lib.drawdisplay.core.BaseKeyboardHelper
import com.lib.drawdisplay.core.KeyAction
import com.lib.drawdisplay.core.KeyCode
import com.lib.drawdisplay.core.KeyboardListener
import com.lib.drawdisplay.DrawDisplay
import com.lib.drawdisplay.screen.ui.ViewScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren

open class UiEngine(
    private val display: BaseDisplayHelper,
    protected var keyboard: BaseKeyboardHelper,
    override val displaySize: IntArray = display.displaySize,
    startScreen: () -> Screen,
) : DrawDisplay() {

    private var history = mutableListOf<Screen>()
    private var current: Screen = startScreen.invoke()
    private var lastKeyAt = 0L
    private val debounceMs = 60L
    private var isResume = false

    // === VSYNC loop & invalidation ===
    private var dirty = true                       // perlu redraw?
    private var presenting = false                 // sedang present ke display?
    private var frameCb: Choreographer.FrameCallback? = null

    // === double buffer ===
    private var backA: Bitmap? = null
    private var backB: Bitmap? = null
    private var useA = true

    // === optional coroutine (masih dipakai logic kamu) ===
    protected val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // NEW: paksa redraw tiap frame (atau tiap N vsync)
    var continuous: Boolean = true   // true = render tiap vsync
    var cadence: Int = 1             // 1=~60fps; 2=~30fps; 3=~20fps
    private var vsyncCount = 0

    var tickWhenIdle: Boolean = true   // update tetap jalan walau continuous=false
    var tickCadence: Int = 1           // 1=tiap vsync, 2=tiap 2 vsync, dst
    private var tickCount = 0


    // OPTIONAL: kalau butuh delta time per frame
    private var lastFrameNs: Long = 0L
    var onFrame: ((dtSec: Float) -> Unit)? = null  // callback opsional

    private val tweens = mutableListOf<Tween>()

    fun addTween(t: Tween) { tweens += t; dirty = true }

    init {
        // -1 = gunakan Choreographer, >0 = fallback loop bawaan (super.draw)
        sleepThread = -1
        width = displaySize[0]
        height = displaySize[1]

    }

    fun currentScreen(): Screen? = current

    fun stop() {
        isResume = false
        keyboard.listener = null
        scope.coroutineContext.cancelChildren()
        current.pause()
        stopLoop()
        // present sekali state terbaru (opsional)
        requestDraw()
    }

    fun onSwitchScreen(screen: Screen, isReplace: Boolean = true) {
        if (!isReplace) {
            current.pause()
            history.add(current)
        }
        current.pause()
        current = screen
        current.uiEngine = this@UiEngine
        current.resume()
        requestDraw()
    }
    /** Return screen yang sedang aktif (top of stack) */
    fun top(): Screen = current

    /**
     * Push overlay/new screen di atas current.
     * default: current akan di-pause dan masuk stack, screen baru di-resume.
     */
    fun push(screen: Screen) {
        // simpan current ke stack
        current.pause()
        history.add(current)

        // aktifkan screen baru
        current = screen
        current.uiEngine = this@UiEngine
        current.resume()

        requestDraw()
    }

    /**
     * Pop current screen dan kembali ke screen sebelumnya.
     * @return true jika berhasil pop, false jika stack kosong
     */
    fun pop(): Boolean {
        if (history.isEmpty()) return false

        current.pause()
        current = history.removeAt(history.lastIndex)
        current.uiEngine = this@UiEngine
        current.resume()

        requestDraw()
        return true
    }

    /** Pop semua sampai root (screen paling bawah). */
    fun popToRoot(): Boolean {
        if (history.isEmpty()) return false

        current.pause()
        current = history.first()
        history.clear()
        current.uiEngine = this@UiEngine
        current.resume()

        requestDraw()
        return true
    }


    fun onBackScreen() {
        if (history.isNotEmpty()) {
            current.pause()
            current = history.removeAt(history.lastIndex)
            current.uiEngine = this@UiEngine
            current.resume()
        }
        requestDraw()
    }

    fun start()  {
        isResume = true
        current.uiEngine = this@UiEngine
        current.resume()

        keyboard.listener = object : KeyboardListener {
            override fun onKey(keyCode: KeyCode, action: KeyAction) {
                if (action != KeyAction.ACTION_DOWN) return
                if (keyCode == KeyCode.BUTTON_FN || keyCode == KeyCode.BUTTON_DOT) return

                val now = SystemClock.uptimeMillis()
                if (now - lastKeyAt < debounceMs) return
                lastKeyAt = now
                handleKey(keyCode)
            }
        }

        ensureBuffers()
        startLoop()
        requestDraw()
    }

    protected fun handleKey(key: KeyCode) {
        when (val result = current.onKey(key)) {
            is ScreenResult.Stay -> if (result.dirty) requestDraw()
            is ScreenResult.Switch -> onSwitchScreen(result.next, result.isReplace)
            is ScreenResult.Exit -> {
                if (!pop()) {
                    // stack kosong: tidak ada yang dipop
                    // bisa no-op atau stop engine sesuai kebutuhan Anda
                    requestDraw()
                }
            }
        }
    }

    // =========================================================
    //              VSYNC loop + double buffering
    // =========================================================

    protected fun startLoop() {
        if (running || sleepThread > 0) return // kalau pakai loop bawaan, biarkan super.draw
        running = true
        isResume = true
        frameCb = Choreographer.FrameCallback { doFrame() }
        Choreographer.getInstance().postFrameCallback(frameCb)
    }

    protected fun stopLoop() {
        isResume = false
        running = false
        frameCb?.let { Choreographer.getInstance().removeFrameCallback(it) }
        frameCb = null
    }

    private fun doFrame() {
        if (!running) return

        val now = System.nanoTime()
        val dtSec = if (lastFrameNs == 0L) 0f else (now - lastFrameNs) / 1_000_000_000f
        lastFrameNs = now

        // 1) tick tween (logic)
        if (tweens.isNotEmpty()) {
            tweens.forEach { it.tick(dtSec) }
            tweens.removeAll { it.done }
            dirty = true
        }

        // 2) tick screen update walau tidak render
        if (tickWhenIdle) {
            tickCount++
            if (tickCount % tickCadence == 0) {
                current.update(dtSec)
                // NOTE: jangan paksa dirty di sini kecuali screen memang butuh redraw
                // Screen boleh panggil uiEngine?.notifyChanged() jika ada perubahan visual.
            }
        }

        // 3) callback opsional
        onFrame?.invoke(dtSec)

        // 4) continuous rendering hanya mengatur dirty
        if (continuous) {
            vsyncCount++
            if (vsyncCount % cadence == 0) dirty = true
        }

        // 5) Render hanya saat dirty
        try {
            if (dirty && !presenting) {
                val bmp = acquireBackBuffer() ?: ensureBuffers()
                val canvas = Canvas(bmp ?: return)

                // PENTING: render() memanggil ViewScreen.render() → di dalamnya ada update()
                render(canvas)

                presenting = true
                display.show(bmp)
                presenting = false

                flip()
                dirty = false
            }
        } catch (t: Throwable) {
            presenting = false
        } finally {
            Choreographer.getInstance().postFrameCallback(frameCb)
        }
    }

    private fun ensureBuffers(): Bitmap? {
        val w = displaySize[0].coerceAtLeast(1)
        val h = displaySize[1].coerceAtLeast(1)
        fun newBmp() = createBitmap(w, h)
        if (backA?.width != w || backA?.height != h || backA?.isRecycled == true) {
            backA?.recycle()
            backA = newBmp()
        }
        if (backB?.width != w || backB?.height != h || backB?.isRecycled == true) {
            backB?.recycle()
            backB = newBmp()
        }
        return if (useA) backA else backB
    }

    private fun acquireBackBuffer(): Bitmap? {
        val bmp = if (useA) backA else backB
        return if (bmp != null && !bmp.isRecycled) bmp else ensureBuffers()
    }

    private fun flip() { useA = !useA }

    /** Tandai butuh redraw (dipanggil dari screen/worker) */
    fun notifyChanged() = requestDraw()

    protected fun requestDraw() {
        dirty = true
        if (sleepThread > 0) {
            // mode lama: render sinkron sekali (hindari loop blocking)
            draw(display)
        }
        // mode VSYNC: doFrame akan ambil saat next vsync
    }

    // =========================================================
    //                DrawDisplay override
    // =========================================================

    override fun draw(displayHelper: BaseDisplayHelper) {
        // mode sleepThread > 0 → pakai mekanisme bawaan (super.draw = threaded)
        if (sleepThread > 0) {
            super.draw(displayHelper)
        } else {
            // mode VSYNC → present sekali jika dirty & tidak presenting
            if (dirty && !presenting) {
                val bmp = acquireBackBuffer() ?: return
                val canvas = Canvas(bmp)
                render(canvas)
                presenting = true
                displayHelper.show(bmp)
                presenting = false
                flip()
                dirty = false
            }
        }
    }

    override fun render(canvas: Canvas) {
        backgroundColor = current.backgroundColor
        super.render(canvas) // panggil pipeline DrawDisplay → akan memanggil draw(canvas) di bawah
    }

    override fun draw(canvas: Canvas) {
        if (isResume) {
            history.lastOrNull()?.render(canvas)
            current.render(canvas)
        }
    }

    // =========================================================
    //               LIFECYCLE / UTIL
    // =========================================================

    override fun dispose() {
        stopLoop()
        backA?.recycle(); backA = null
        backB?.recycle(); backB = null
    }
}
