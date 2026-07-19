package com.lib.drawdisplay.screen

object EngineRegistry {
    private data class Entry(val displayId: Int, val ref: java.lang.ref.WeakReference<UiEngineLifecycle>)
    private val stack = ArrayDeque<Entry>()

    fun push(displayId: Int, engine: UiEngineLifecycle) {
        // pause yang sedang aktif di displayId yang sama
        top(displayId)?.get()?.pauseHost()
        stack.addLast(Entry(displayId, java.lang.ref.WeakReference(engine)))
        engine.resumeHost()
    }

    fun pop(displayId: Int, engine: UiEngineLifecycle) {
        // buang entry milik engine ini
        val it = stack.iterator()
        while (it.hasNext()) {
            val e = it.next()
            val en = e.ref.get()
            if (en == null || en === engine) it.remove()
        }
        // resume yang sekarang paling atas (kalau ada)
        top(displayId)?.get()?.resumeHost()
    }

    fun top(displayId: Int): java.lang.ref.WeakReference<UiEngineLifecycle>? {
        for (i in stack.size - 1 downTo 0) {
            val e = stack.elementAt(i)
            val en = e.ref.get()
            if (en != null && e.displayId == displayId) return e.ref
        }
        return null
    }

    fun hasEngine(displayId: Int): Boolean = stack.any { it.displayId == displayId && it.ref.get() != null }
}
