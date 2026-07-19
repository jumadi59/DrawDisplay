package com.lib.drawdisplay.screen.controller

import android.widget.EditText
import com.lib.drawdisplay.core.KeyCode
import com.lib.drawdisplay.core.MultiTapKeypad

enum class InputMode { ABC, NUM }

class KeypadInputController(
    private val keypad: MultiTapKeypad = MultiTapKeypad()
) {
    var mode: InputMode = InputMode.ABC
        private set

    /** state untuk “composing char” yang sudah ditempel ke EditText */
    private var hasComposingInEditText: Boolean = false

    fun toggleMode(editText: android.widget.EditText) {
        // commit composing dulu sebelum ganti mode
        finalizeIfNeeded(editText)
        mode = if (mode == InputMode.ABC) InputMode.NUM else InputMode.ABC
    }

    /** dipanggil per key; return true jika key dikonsumsi */
    fun onKey(editText: EditText, key: KeyCode): Boolean {
        // auto-commit jika timeout (boleh Anda panggil dari update loop juga)
        val autoCommit = keypad.tick()
        if (autoCommit.isNotEmpty()) {
            finalizeComposingMarker()
        }

        return when (key) {
            KeyCode.BUTTON_USER_DEFINED, KeyCode.BUTTON_MODE_TOGGLE -> {
                toggleMode(editText)
                true
            }

            KeyCode.CHAR -> inputKeyChar(editText, key.char!!)
            KeyCode.BUTTON_0 -> inputKeyChar(editText, '0')
            KeyCode.BUTTON_1 -> inputKeyChar(editText, '1')
            KeyCode.BUTTON_2 -> inputKeyChar(editText, '2')
            KeyCode.BUTTON_3 -> inputKeyChar(editText, '3')
            KeyCode.BUTTON_4 -> inputKeyChar(editText, '4')
            KeyCode.BUTTON_5 -> inputKeyChar(editText, '5')
            KeyCode.BUTTON_6 -> inputKeyChar(editText, '6')
            KeyCode.BUTTON_7 -> inputKeyChar(editText, '7')
            KeyCode.BUTTON_8 -> inputKeyChar(editText, '8')
            KeyCode.BUTTON_9 -> inputKeyChar(editText, '9')
            KeyCode.BUTTON_PLUS -> inputKeyChar(editText, '+')
            KeyCode.BUTTON_MINUS -> inputKeyChar(editText, '-')
            KeyCode.BUTTON_DELETE -> {
                finalizeIfNeeded(editText)
                editText.deleteAtCursor()
                true
            }

            KeyCode.BUTTON_SPACE -> {
                finalizeIfNeeded(editText)
                editText.insertAtCursor(" ")
                true
            }

            KeyCode.BUTTON_BACKSPACE -> {
                // jika sedang composing, backspace hapus composing dulu
                if (hasComposingInEditText) {
                    removeComposingAtCursor(editText)
                    keypad.flush()
                    finalizeComposingMarker()
                    true
                } else {
                    editText.backspaceAtCursor()
                    true
                }
            }

            KeyCode.BUTTON_ENTER -> {
                // commit composing lalu (opsional) next focus ditangani layer lain
                finalizeIfNeeded(editText)
                false // biarkan handler fokus memproses ENTER sebagai next, jika Anda mau
            }

            else -> false
        }
    }

    private fun inputKeyChar(editText: EditText, c: Char): Boolean {

        // contoh: pakai '*' atau '#' sebagai toggle jika tidak punya MODE_TOGGLE
        if (c == '*' || c == '#') {
            toggleMode(editText)
            return true
        }

         if (c in '0'..'9') {
            if (mode == InputMode.NUM) {
                // commit composing ABC jika ada, lalu insert digit
                finalizeIfNeeded(editText)
                editText.insertAtCursor(c.toString())
            } else {
                // mode ABC: multi-tap
                val (committed, composing) = keypad.onDigitPress(c)
                if (committed.isNotEmpty()) {
                    // composing sebelumnya sudah ada di EditText; committed berarti “tetap”
                    // lalu mulai composing baru
                    if (!hasComposingInEditText) {
                        // edge case: kalau composing tidak pernah ditempel, tempel committed
                        editText.insertAtCursor(committed)
                    } else {
                        // committed sudah merepresentasikan composing yang terakhir; biarkan.
                    }
                    finalizeComposingMarker() // composing lama jadi final
                }
                updateComposingAtCursor(editText, composing)
            }
            true
        } else {
            // non-digit: commit composing dulu, lalu masukkan char apa adanya
            finalizeIfNeeded(editText)
            editText.insertAtCursor(c.toString())
            true
        }
        return true
    }

    /** commit composing jika ada */
    fun finalizeIfNeeded(editText: EditText) {
        if (hasComposingInEditText) {
            // composing sudah tertanam sebagai 1 char di EditText, jadi cukup “finalize marker”
            keypad.flush()
            finalizeComposingMarker()
        } else {
            // jika composing belum pernah ditempel (jarang), flush lalu insert
            val committed = keypad.flush()
            if (committed.isNotEmpty()) editText.insertAtCursor(committed)
        }
    }

    /** dipanggil ketika fokus pindah */
    fun onFocusChanged(editText: EditText) {
        finalizeIfNeeded(editText)
    }

    private fun finalizeComposingMarker() {
        hasComposingInEditText = false
    }

    /**
     * Strategi sederhana: composing ditempel tepat di posisi cursor sebagai 1 char yang bisa berubah.
     * Untuk itu kita simpan “posisi start composing” lewat tag di EditText.
     */
    private fun updateComposingAtCursor(et: EditText, composing: String) {
        if (composing.isEmpty()) return
        val editable = et.editableText ?: return

        val tagKey = COMPOSING_START_TAG
        val start = (et.getTag(tagKey) as? Int)

        if (start != null && hasComposingInEditText) {
            // replace composing lama
            val end = (start + 1).coerceAtMost(editable.length)
            if (start in 0..editable.length) {
                editable.replace(start, end, composing)
                et.setSelection((start + composing.length).coerceAtMost(editable.length))
                return
            }
        }

        // insert composing baru
        val insertPos = et.selectionStart.coerceAtLeast(0)
        editable.insert(insertPos, composing)
        et.setTag(tagKey, insertPos)
        hasComposingInEditText = true
        et.setSelection((insertPos + composing.length).coerceAtMost(editable.length))
    }

    private fun removeComposingAtCursor(et: android.widget.EditText) {
        val editable = et.editableText ?: return
        val start = (et.getTag(COMPOSING_START_TAG) as? Int) ?: return
        val end = (start + 1).coerceAtMost(editable.length)
        if (start in 0 until end) {
            editable.delete(start, end)
        }
        et.setTag(COMPOSING_START_TAG, null)
        hasComposingInEditText = false
    }

    companion object {
        private const val COMPOSING_START_TAG = 0x7f0a0abc // angka unik; boleh Anda ganti
    }


    private fun EditText.insertAtCursor(text: String) {
        val editable = this.editableText ?: return
        val start = selectionStart.coerceAtLeast(0)
        val end = selectionEnd.coerceAtLeast(0)
        val min = minOf(start, end)
        val max = maxOf(start, end)

        // replace selection or insert
        editable.replace(min, max, text)
        setSelection(min + text.length)
    }

    private fun EditText.backspaceAtCursor() {
        val editable = this.editableText ?: return
        val start = selectionStart
        val end = selectionEnd

        if (start != end) {
            // hapus selection
            editable.delete(minOf(start, end), maxOf(start, end))
            return
        }

        if (start > 0) {
            editable.delete(start - 1, start)
            setSelection(start - 1)
        }
    }

    private fun EditText.deleteAtCursor() {
        val editable = this.editableText ?: return
        val start = selectionStart
        val end = selectionEnd

        if (start != end) {
            editable.delete(minOf(start, end), maxOf(start, end))
            return
        }

        if (start < editable.length) {
            editable.delete(start, start + 1)
            setSelection(start)
        }
    }
}
