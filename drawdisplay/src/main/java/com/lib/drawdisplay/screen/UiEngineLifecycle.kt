package com.lib.drawdisplay.screen

import android.app.Activity
import android.os.Bundle
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.lib.drawdisplay.core.BaseDisplayHelper
import com.lib.drawdisplay.core.BaseKeyboardHelper
import com.lib.drawdisplay.core.KeyAction
import com.lib.drawdisplay.core.KeyCode
import com.lib.drawdisplay.core.KeyboardListener
import com.lib.drawdisplay.screen.ui.ViewScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Random

class UiEngineLifecycle(
    display: BaseDisplayHelper,
    keyboard: BaseKeyboardHelper,
    displaySize: IntArray = display.displaySize,
    startScreen: () -> Screen,
) : UiEngine(display, keyboard, displaySize, startScreen) {

    val displayId: Int = Random().nextInt()

    // di class UiEngine
    private var hostVisible = false

    fun resumeHost() {
        if (hostVisible) return
        hostVisible = true
        // aktifkan input dan VSYNC loop
        keyboard.listener = object : KeyboardListener {
            private var lastKeyAt = 0L
            private val debounceMs = 60L
            override fun onKey(keyCode: KeyCode, action: KeyAction) {
                if (action != KeyAction.ACTION_DOWN) return
                if (keyCode == KeyCode.BUTTON_FN || keyCode == KeyCode.BUTTON_DOT) return
                val now = android.os.SystemClock.uptimeMillis()
                if (now - lastKeyAt < debounceMs) return
                lastKeyAt = now
                handleKey(keyCode)
            }
        }
        startLoop()
        scope.launch {
            var delayTime = 200L
            for (i in 0 until 3) {
                (currentScreen() as? ViewScreen)?.resume()
                requestDraw()
                delay(delayTime)
                delayTime += 300
            }
        }
    }

    fun pauseHost() {
        if (!hostVisible) return
        hostVisible = false
        (currentScreen() as? ViewScreen)?.pause()
        keyboard.listener = null
        stopLoop()
    }

    fun attachTo(owner: LifecycleOwner, activity: Activity, savedState: Bundle? = null): UiEngine {
        owner.lifecycle.addObserver(object : DefaultLifecycleObserver {

            override fun onCreate(owner: LifecycleOwner) {
                Log.e("UiEngineLifecycle", "onCreate() $displayId")

                currentScreen()?.uiEngine = this@UiEngineLifecycle
                // init screen sekali
                start() // inisialisasi buffer/layar pertama kali
            }

            override fun onResume(owner: LifecycleOwner) {
                Log.e("UiEngineLifecycle", "onResume() $displayId")

                // Masukkan engine ini sebagai yang aktif untuk displayId tsb
                EngineRegistry.push(displayId, this@UiEngineLifecycle)
            }

            override fun onPause(owner: LifecycleOwner) {
                Log.e("UiEngineLifecycle", "onPause() $displayId")

                // Keluarkan engine ini dari top; resume engine sebelumnya (kalau ada)
                EngineRegistry.pop(displayId, this@UiEngineLifecycle)
            }

            override fun onDestroy(owner: LifecycleOwner) {
                Log.e("UiEngineLifecycle", "onDestroy() $displayId")

                // HANYA dispose bila tidak ada engine lain yang aktif untuk display tersebut
                if (!EngineRegistry.hasEngine(displayId)) {
                    dispose()
                } else {
                    // kalau masih ada engine lain di display yang sama, jangan dispose buffer
                    pauseHost()
                }
            }
        })
        return this
    }
}
