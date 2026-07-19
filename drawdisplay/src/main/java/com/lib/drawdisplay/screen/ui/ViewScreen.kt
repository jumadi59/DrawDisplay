package com.lib.drawdisplay.screen.ui

import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import com.lib.drawdisplay.core.KeyCode
import com.lib.drawdisplay.screen.Screen
import com.lib.drawdisplay.screen.ScreenResult
import com.lib.drawdisplay.screen.UiEngine
import com.lib.drawdisplay.screen.controller.KeypadInputController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import androidx.core.view.isVisible

abstract class ViewScreen : Screen {

    private var view: View? = null
    override var uiEngine: UiEngine? = null
    private var width = 0
    private var height = 0

    protected val screenScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val keypadController = KeypadInputController()


    /** Cache input focusable (EditText / TextInputEditText) */
    private var focusables: List<View> = emptyList()

    /** Index fokus saat ini */
    private var focusIndex: Int = -1

    /** Panggil ini setelah root view terbuat */
    protected fun attachRoot(root: View) {
        view = root

        // Auto cursor to end untuk semua EditText
        root.walkEditTexts {
            it.moveCursorToEndOnFocus()
        }

        refreshFocusables()
    }

    private fun EditText.moveCursorToEndOnFocus() {
        setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                val len = text?.length ?: 0
                setSelection(len)
            }
        }
    }


    private fun View.walkEditTexts(block: (EditText) -> Unit) {
        when (this) {
            is EditText -> block(this)
            is ViewGroup -> {
                for (i in 0 until childCount) {
                    getChildAt(i).walkEditTexts(block)
                }
            }
        }
    }


    override fun onKey(key: KeyCode): ScreenResult {
        if (focusables.isEmpty()) refreshFocusables()

        val focused = currentFocusedView() // jangan andalkan findFocus()

        if (key == KeyCode.BUTTON_ESC) return ScreenResult.Exit

        // 1) Jika EditText -> keypad logic
        val et = focused as? EditText
        if (et != null) {
            if (keypadController.onKey(et, key)) return ScreenResult.Stay(true)

            if (key == KeyCode.BUTTON_ENTER) {
                keypadController.finalizeIfNeeded(et)
                // ENTER di EditText: next focus
                return if (moveFocus(+1)) ScreenResult.Stay(true) else ScreenResult.Stay(false)
            }
        }

        // 2) Jika bukan EditText: ENTER harus click dulu

        if (key == KeyCode.BUTTON_ENTER) {
            logFocusState()

            if (clickByFocusIndex()) return ScreenResult.Stay(true)
            // kalau memang tidak ada click target, fallback next
            return if (moveFocus(+1)) ScreenResult.Stay(true) else ScreenResult.Stay(false)
        }

        // 3) Navigasi
        return if (handleExternalKeyForFocus(key))
            ScreenResult.Stay(true)
        else ScreenResult.Stay(false)
    }

    override fun pause() {
        screenScope.coroutineContext.cancelChildren()
        super.pause()
    }

    abstract fun createView(): View
    abstract fun update()

    // -- dipanggil HANYA di UI thread --
    private fun ensureViewMeasuredAndLaidOutLocked(canvas: Canvas) {
        val v = view ?: createView().also { view = it;attachRoot(it) }

        val w = canvas.width
        val h = canvas.height
        if (width != w || height != h || v.isLayoutRequested) {
            width = w; height = h
            val widthSpec  = View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY)
            val heightSpec = View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
            v.measure(widthSpec, heightSpec)
            v.layout(0, 0, w, h)

            // setelah layout, posisi top/left valid, dan fokus bisa di-set
            refreshFocusables()
            if (focusables.isNotEmpty() && focusables.none { it.hasFocus() }) {
                focusIndex = 0
                focusables[0].requestFocus()
            }
        }
    }

    override fun update(dtSec: Float) {
        update()
    }

    override fun render(canvas: Canvas) {
        val ok = runOnUiThreadSoft {
            ensureViewMeasuredAndLaidOutLocked(canvas)
            view?.draw(canvas)      // drawing View ke offscreen canvas
        }
        if (ok == null) {
            // UI thread terlalu sibuk (<- timeout). Jangan paksa.
            // Biarkan frame ini kosong; engine akan coba lagi 16 ms berikutnya.
            // Optional: log ringan jika sering terjadi.
            // Log.d("ViewScreen", "UI skipped frame")
        }
    }

    private fun clickByFocusIndex(): Boolean {
        val focused = currentFocusedView() ?: return false

        // 1) naik ke ancestor clickable
        val up = focused.findClickableTargetUpToRoot()
        if (up != null) return up.fireClick()

        // 2) kadang listener ada di child (mis. MaterialButton internal / custom)
        val down = (focused as? ViewGroup)?.findClickableInSubtree()
        if (down != null) return down.fireClick()

        return false
    }

    private fun View.fireClick(): Boolean {
        if (!isEnabled) return false
        // Jangan cek isShown karena view tidak attached ke window pada kasus Anda
        // performClick biasanya cukup; kalau custom view tidak memanggil super.performClick(), pakai callOnClick
        val ok = runCatching { performClick() }.getOrDefault(false)
        if (ok) return true
        runCatching { callOnClick() }
        // callOnClick tidak selalu return status; anggap true jika punya listener/clickable
        return isClickable || hasOnClickListeners()
    }


    /** Re-scan child root (mis. setelah view berubah/dynamic) */
    protected fun refreshFocusables() {
        val root = view ?: return
        focusables = root.collectFocusableViews()
        if (focusables.isNotEmpty() && focusIndex !in focusables.indices) focusIndex = 0
    }

    /** Navigasi fokus */
    protected fun moveFocus(delta: Int): Boolean {
        if (focusables.isEmpty()) return false

        val nextIndex = (focusIndex + delta).coerceIn(0, focusables.lastIndex)
        if (nextIndex == focusIndex) return false

        focusIndex = nextIndex
        val target = focusables[focusIndex]

        // paksa bisa fokus di touch mode (untuk button/container)
        if (target !is EditText) target.isFocusableInTouchMode = true

        return target.requestFocus()
    }

    /** Default handler untuk external keyboard */
    protected fun handleExternalKeyForFocus(key: KeyCode): Boolean {
        // Pastikan cache up to date (aman; ringan)
        if (focusables.isEmpty()) refreshFocusables()

        return when (key) {
            KeyCode.BUTTON_PAGEUP, KeyCode.BUTTON_UP -> moveFocus(-1)
            KeyCode.BUTTON_PAGEDOWN, KeyCode.BUTTON_DOWN -> moveFocus(+1)

            // Jika Anda ingin LEFT/RIGHT juga maju/mundur urutan:
            KeyCode.BUTTON_PAGELEFT, KeyCode.BUTTON_LEFT -> moveFocus(-1)
            KeyCode.BUTTON_PAGERIGHT, KeyCode.BUTTON_RIGHT -> moveFocus(+1)
            else -> false
        }
    }

    private fun ViewGroup.findClickableInSubtree(maxNodes: Int = 200): View? {
        var visited = 0
        fun bfs(root: ViewGroup): View? {
            val q = ArrayDeque<View>()
            q.add(root)
            while (q.isNotEmpty() && visited < maxNodes) {
                val v = q.removeFirst()
                visited++

                if (v.isEnabled && v.isVisible &&
                    (v.hasOnClickListeners() || v.isClickable)
                ) return v

                if (v is ViewGroup) {
                    for (i in 0 until v.childCount) q.add(v.getChildAt(i))
                }
            }
            return null
        }
        return bfs(this)
    }

    private fun View.findClickableTargetUpToRoot(maxHops: Int = 12): View? {
        var v: View? = this
        var hops = 0
        while (v != null && hops < maxHops) {
            if (v.isEnabled && v.isVisible &&
                (v.hasOnClickListeners() || v.isClickable)
            ) return v
            v = (v.parent as? View)
            hops++
        }
        return null
    }

    private fun currentFocusedView(): View? {
        return focusables.getOrNull(focusIndex)
    }

    // --- helper: ambil semua input dari root sesuai urutan traversal ---
    private fun View.collectFocusableViews(): List<View> {
        val out = ArrayList<View>(32)

        fun dfs(v: View) {
            if (v.visibility != View.VISIBLE || !v.isEnabled) return

            val isInput = v is EditText
            val isAction = v.isClickable || v.hasOnClickListeners()

            // Fokuskan hanya input & action (button-ish)
            if (v.isFocusable && (isInput || isAction)) {
                if (!isInput) v.isFocusableInTouchMode = true
                out.add(v)
            }

            if (v is ViewGroup) {
                for (i in 0 until v.childCount) dfs(v.getChildAt(i))
            }
        }

        dfs(this)

        // after layout: urutan natural
        return out//.sortedWith(compareBy({ it.top }, { it.left }))
    }


    private inline fun <T> runOnUiThreadSoft(
        timeoutMs: Long = 8,                // ~setengah frame 60Hz
        crossinline block: () -> T
    ): T? {
        return if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            val latch = java.util.concurrent.CountDownLatch(1)
            var result: T? = null
            var ex: Throwable? = null
            Handler(Looper.getMainLooper()).post {
                try { result = block() } catch (e: Throwable) { ex = e } finally { latch.countDown() }
            }
            val ok = latch.await(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
            if (!ok) return null            // UI sibuk → skip frame
            ex?.let { throw it }
            result
        }
    }

    private fun logFocusState(tag: String = "ViewScreen") {
        val f = currentFocusedView()
        val idName = runCatching { f?.resources?.getResourceEntryName(f.id) }.getOrNull()
        Log.d(tag, "focusIndex=$focusIndex focused=${f?.javaClass?.simpleName} id=$idName " +
                "clickable=${f?.isClickable} hasListener=${f?.hasOnClickListeners()} enabled=${f?.isEnabled}")
    }

}