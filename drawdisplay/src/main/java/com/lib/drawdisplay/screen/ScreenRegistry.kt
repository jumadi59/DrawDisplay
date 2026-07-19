package com.lib.drawdisplay.screen

object ScreenRegistry {
    private data class Entry(val key: Int, val ref: java.lang.ref.WeakReference<Screen>)
    private val stack = ArrayDeque<Entry>()

    fun push(key: Int, screen: Screen) {
        // pause yang sedang aktif di displayId yang sama
        top(key)?.get()?.pause()
        stack.addLast(Entry(key, java.lang.ref.WeakReference(screen)))
        screen.resume()
    }

    fun pop(key: Int, screen: Screen) {
        // buang entry milik engine ini
        val it = stack.iterator()
        while (it.hasNext()) {
            val e = it.next()
            val en = e.ref.get()
            if (en == null || en === screen) it.remove()
        }
        // resume yang sekarang paling atas (kalau ada)
        top(key)?.get()?.resume()
    }

    fun top(key: Int): java.lang.ref.WeakReference<Screen>? {
        for (i in stack.size - 1 downTo 0) {
            val e = stack.elementAt(i)
            val en = e.ref.get()
            if (en != null && e.key == key) return e.ref
        }
        return null
    }

    fun has(displayId: Int): Boolean = stack.any { it.key == displayId && it.ref.get() != null }
}
